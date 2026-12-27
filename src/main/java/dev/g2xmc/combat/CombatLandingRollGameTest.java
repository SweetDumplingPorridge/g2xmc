package dev.g2xmc.combat;

import java.util.UUID;

import com.mojang.authlib.GameProfile;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.AyaKit;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

public final class CombatLandingRollGameTest {
	private static final double EPS = 1.0E-3;

	@GameTest(maxTicks = 60)
	public void mediumFallLandingRollsFreeInInputDirectionAndReducesDamage(GameTestHelper helper) {
		ServerPlayer player = combatPlayer(helper, "land-medium", "nue");
		ServerPlayer probe = combatPlayer(helper, "land-probe", "nue");
		try {
			double baseDamage = hitFall(helper, probe, 2.0f);
			double landing = GameplayData.skillSetting("roll.land_damage_multiplier", 0.5);
			player.setLastClientInput(new Input(true, false, false, true, false, false, false));
			trackFall(player, 5.0);
			double stamina = CombatResources.stamina(player);
			double damage = hitFall(helper, player, 2.0f);
			assertNear(helper, baseDamage * landing, damage,
					"medium landing must scale fall damage");
			helper.assertTrue(Math.abs(CombatResources.stamina(player) - stamina) < 1.0E-9,
					"landing roll must be free");
			helper.assertTrue(SlideState.busy(player), "landing must start a roll");
			helper.assertTrue(CombatRoll.isProtected(player), "landing roll must grant protection");
			helper.assertTrue(CombatRoll.protectionRemaining(player) > 0,
					"landing roll protection must have time left");
			helper.assertTrue(CombatRoll.remaining(player.getUUID(), player.level().getGameTime()) > 0,
					"landing roll must enter cooldown");
			Vec3 motion = player.getDeltaMovement();
			double speed = Math.hypot(motion.x, motion.z);
			double expected = ServerConfig.current().combat().roll().speed();
			helper.assertTrue(speed > 0.0 && Math.abs(speed - expected) < 1.0E-6,
					"landing roll must use the roll speed, got " + speed);
			double diag = 1.0 / Math.sqrt(2.0);
			helper.assertTrue(Math.abs(motion.x / speed + diag) < 1.0E-6
					&& Math.abs(motion.z / speed - diag) < 1.0E-6,
					"landing roll must follow forward+right input, got " + motion);
		} finally {
			dropPlayer(probe);
			dropPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void tooHighOrTooLowFallDoesNotTriggerLandingRoll(GameTestHelper helper) {
		ServerPlayer probe = combatPlayer(helper, "land-band-probe", "nue");
		ServerPlayer low = combatPlayer(helper, "land-band-low", "nue");
		ServerPlayer high = combatPlayer(helper, "land-band-high", "nue");
		try {
			double baseDamage = hitFall(helper, probe, 2.0f);
			trackFall(low, 2.0);
			double lowDamage = hitFall(helper, low, 2.0f);
			assertNear(helper, baseDamage, lowDamage, "a short fall must not reduce damage");
			assertNoLandingRoll(helper, low, "a short fall");

			trackFall(high, 12.0);
			double highDamage = hitFall(helper, high, 2.0f);
			assertNear(helper, baseDamage, highDamage, "a high fall must not reduce damage");
			assertNoLandingRoll(helper, high, "a high fall");
		} finally {
			dropPlayer(probe);
			dropPlayer(low);
			dropPlayer(high);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void ayaPassiveFallReductionStacksSeparatelyFromLandingRoll(GameTestHelper helper) {
		ServerPlayer baseline = combatPlayer(helper, "land-aya-base", "nue");
		ServerPlayer ayaMedium = combatPlayer(helper, "land-aya-medium", "aya");
		ServerPlayer ayaHigh = combatPlayer(helper, "land-aya-high", "aya");
		try {
			double baseDamage = hitFall(helper, baseline, 2.0f);
			double passive = 1.0 - GameplayData.skillSetting("aya.fall_reduction", 0.4);
			double landing = GameplayData.skillSetting("roll.land_damage_multiplier", 0.5);
			trackFall(ayaMedium, 5.0);
			double mediumDamage = hitFall(helper, ayaMedium, 2.0f);
			assertNear(helper, baseDamage * passive * landing, mediumDamage,
					"Aya passive and landing roll must both reduce fall damage separately");
			helper.assertTrue(SlideState.busy(ayaMedium), "Aya medium landing must roll");

			trackFall(ayaHigh, 12.0);
			double highDamage = hitFall(helper, ayaHigh, 2.0f);
			assertNear(helper, baseDamage * passive, highDamage,
					"a high fall keeps Aya's passive reduction without landing roll");
			assertNoLandingRoll(helper, ayaHigh, "a high Aya fall");
		} finally {
			dropPlayer(baseline);
			dropPlayer(ayaMedium);
			dropPlayer(ayaHigh);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void forcedForwardLandingRollUsesViewDirectionWithoutFallOrStamina(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.setOnGround(true);
		player.getInventory().clearContent();
		Profiles.get(player).active = "aya";
		Profiles.get(player).loadout = WeaponLoadout.empty();
		WeaponSlots.setCombat(player, true);
		CombatResources.clear(player.getUUID());
		try {
			player.setYRot(0.0f);
			player.setXRot(0.0f);
			player.setLastClientInput(new Input(false, false, false, true, false, false, false));
			player.setDeltaMovement(Vec3.ZERO);
			helper.assertFalse(CombatRoll.land(player, false),
					"a non-forced landing without a tracked fall must be refused");
			double stamina = CombatResources.stamina(player);
			helper.assertTrue(CombatRoll.land(player, true),
					"Aya's air-action landing must roll forward");
			helper.assertTrue(Math.abs(CombatResources.stamina(player) - stamina) < 1.0E-9,
					"forced landing roll must be free");
			helper.assertTrue(SlideState.busy(player), "forced landing must start a roll");
			helper.assertTrue(CombatRoll.isProtected(player), "forced landing must grant protection");
			Vec3 motion = player.getDeltaMovement();
			double speed = Math.hypot(motion.x, motion.z);
			double expected = ServerConfig.current().combat().roll().speed();
			helper.assertTrue(Math.abs(speed - expected) < 1.0E-6,
					"forced landing must use Aya's roll speed, got " + speed);
			helper.assertTrue(Math.abs(motion.z / speed - 1.0) < 1.0E-6
					&& Math.abs(motion.x / speed) < 1.0E-6,
					"forced landing must ignore side input and roll forward, got " + motion);
		} finally {
			QuickMelee.clear(player.getUUID());
			CombatRoll.clear(player.getUUID());
			WeaponSlots.setCombat(player, false);
			CombatResources.clear(player.getUUID());
			AyaKit.clear(player);
			Profiles.set(player, new PlayerProfile());
			player.discard();
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void airborneSkillWinsOverSidewaysFallBuffer(GameTestHelper helper) {
		ServerPlayer player = combatPlayer(helper, "land-air-q", "aya");
		var clock = (net.minecraft.world.level.storage.ServerLevelData) helper.getLevel().getLevelData();
		long start = clock.getGameTime();
		try {
			CombatResources.refillFresh(player);
			double ground = player.getY();
			player.setPos(player.getX(), ground + 5, player.getZ());
			player.setOnGround(false);
			CombatRoll.tick(player);
			helper.assertTrue(AyaKit.cast(player, false), "must start Q in mid-air");
			double stamina = CombatResources.stamina(player);
			clock.setGameTime(start + 25);
			player.setPos(player.getX(), ground, player.getZ());
			player.setOnGround(true);
			player.setLastClientInput(new Input(false, false, true, false, false, false, false));
			hitFall(helper, player, 4);
			Vec3 velocity = player.getDeltaMovement();
			helper.assertTrue(velocity.z > .1 && Math.abs(velocity.x) < EPS,
					"air Q must roll forward even if the fall hook arrives first: " + velocity);
			helper.assertFalse(AyaKit.finishAirLanding(player), "the landing must be consumed once");
			assertNear(helper, stamina, CombatResources.stamina(player), "air Q landing costs no extra stamina");
		} finally {
			clock.setGameTime(start);
			dropPlayer(player);
		}
		helper.succeed();
	}

	private static void assertNoLandingRoll(GameTestHelper helper, ServerPlayer player, String label) {
		helper.assertFalse(SlideState.busy(player), label + " must not roll");
		helper.assertFalse(CombatRoll.isProtected(player), label + " must not grant protection");
		helper.assertTrue(Math.hypot(player.getDeltaMovement().x, player.getDeltaMovement().z) < 1.0E-9,
				label + " must keep horizontal motion untouched");
	}

	private static ServerPlayer combatPlayer(GameTestHelper helper, String name, String id) {
		ServerPlayer player = survivalPlayer(helper, name);
		player.getInventory().clearContent();
		Profiles.get(player).active = id;
		Profiles.get(player).loadout = WeaponLoadout.empty();
		CombatState.set(player.getUUID(), true);
		CombatResources.clear(player.getUUID());
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);
		player.setHealth(player.getMaxHealth());
		player.invulnerableTime = 0;
		player.setOnGround(true);
		player.setDeltaMovement(Vec3.ZERO);
		return player;
	}

	private static ServerPlayer survivalPlayer(GameTestHelper helper, String name) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
				cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		new ServerboundPlayerLoadedPacket().handle(player.connection);
		helper.assertTrue(player.connection.hasClientLoaded(), "the fixture must finish loading");
		return player;
	}

	private static void trackFall(ServerPlayer player, double drop) {
		double groundY = player.getY();
		player.setOnGround(true);
		player.setDeltaMovement(Vec3.ZERO);
		CombatRoll.tick(player);
		player.setPos(player.getX(), groundY + drop, player.getZ());
		player.setOnGround(false);
		CombatRoll.tick(player);
		player.setPos(player.getX(), groundY, player.getZ());
		player.setOnGround(true);
		player.setDeltaMovement(Vec3.ZERO);
	}

	private static double hitFall(GameTestHelper helper, ServerPlayer player, float amount) {
		ServerLevel level = (ServerLevel) player.level();
		player.invulnerableTime = 0;
		player.setHealth(player.getMaxHealth());
		float before = player.getHealth();
		boolean hurt = player.hurtServer(level, level.damageSources().fall(), amount);
		helper.assertTrue(hurt, "fall damage must be accepted");
		double delta = before - player.getHealth();
		helper.assertTrue(delta > 0.0, "fall hit must lower health");
		return delta;
	}

	private static void dropPlayer(ServerPlayer player) {
		if (player == null) {
			return;
		}
		CombatRoll.clear(player.getUUID());
		CombatState.clear(player.getUUID());
		CombatResources.clear(player.getUUID());
		AyaKit.clear(player);
		Profiles.set(player, new PlayerProfile());
		player.disconnect();
		player.level().getServer().getPlayerList().remove(player);
	}

	private static void assertNear(GameTestHelper helper, double expected, double actual, String message) {
		helper.assertTrue(Math.abs(expected - actual) <= EPS,
				message + " (expected " + expected + ", was " + actual + ")");
	}
}
