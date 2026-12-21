package dev.g2xmc.combat;

import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.equipment.GearSlots;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * End-to-end EnvironmentDamageMixin acceptance on real survival players:
 * combat-off hazards stay vanilla, combat-on hazards use raw channel 29 once,
 * invulnerability-bypassing damage stays unscaled, and entity damage goes
 * through CombatDamage instead of the environmental multiplier.
 */
public final class EnvironmentDamageGameTest {
	private static final float AMOUNT = 2.0F;
	private static final double EPS = 1.0E-3;

	private record EnvironmentGear(int id, long seed, int slot, double raw29) {
	}

	@GameTest(maxTicks = 40)
	public void nonCombatDrownKeepsVanillaHealth(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper, "env-noncombat");
		try {
			player.getInventory().clearContent();
			EnvironmentGear gear = equipEnvironmentGear(helper, player);
			helper.assertTrue(gear.raw29() != 0.0,
					"the fixture must wear a real non-zero channel 29 item");

			ServerLevel level = helper.getLevel();
			CombatState.clear(player.getUUID());
			player.invulnerableTime = 0;
			player.setHealth(player.getMaxHealth());
			float before = player.getHealth();

			boolean hurt = player.hurtServer(level, level.damageSources().drown(), AMOUNT);
			helper.assertTrue(hurt, "the vanilla drowning hit must be accepted");
			assertNear(helper, AMOUNT, before - player.getHealth(),
					"combat-off drowning must apply the unscaled vanilla amount");
			helper.assertTrue(player.isAlive(), "the vanilla fixture hit must not kill the player");
			helper.succeed();
		} finally {
			dropPlayer(player);
		}
	}

	@GameTest(maxTicks = 40)
	public void combatDrownUsesRaw29AndMatchesFinalHealth(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper, "env-combat");
		try {
			player.getInventory().clearContent();
			EnvironmentGear gear = equipEnvironmentGear(helper, player);

			double expectedMultiplier = Math.max(0.0, 1.0 + gear.raw29());
			helper.assertTrue(expectedMultiplier > 0.0 && Math.abs(expectedMultiplier - 1.0) > 1.0E-6,
					"the fixture must distinguish channel 29 from the vanilla multiplier");
			assertNear(helper, expectedMultiplier, G2Armor.environmentalMultiplier(player),
					"the live multiplier must come from the worn raw channel 29 value");

			ServerLevel level = helper.getLevel();
			CombatState.set(player.getUUID(), true);
			player.invulnerableTime = 0;
			player.setHealth(player.getMaxHealth());
			float before = player.getHealth();
			double expectedHealthDamage = AMOUNT * expectedMultiplier;

			boolean hurt = player.hurtServer(level, level.damageSources().drown(), AMOUNT);
			helper.assertTrue(hurt, "the combat drowning hit must be accepted");

			double actualHealthDamage = before - player.getHealth();
			assertNear(helper, expectedHealthDamage, actualHealthDamage,
					"the real final health must match raw channel 29 applied once");
			helper.assertTrue(player.isAlive(), "the fixture hit must not kill the player");
			helper.succeed();
		} finally {
			dropPlayer(player);
		}
	}

	@GameTest(maxTicks = 40)
	public void invulnerabilityBypassStaysUnscaled(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper, "env-bypass");
		try {
			player.getInventory().clearContent();
			equipEnvironmentGear(helper, player);

			ServerLevel level = helper.getLevel();
			DamageSource source = level.damageSources().genericKill();
			helper.assertTrue(source.is(DamageTypeTags.BYPASSES_INVULNERABILITY),
					"the fixture source must really bypass invulnerability");
			helper.assertTrue(source.getEntity() == null && source.getDirectEntity() == null,
					"the bypass fixture must also be an ownerless environmental source");

			CombatState.set(player.getUUID(), true);
			player.invulnerableTime = 0;
			player.setHealth(player.getMaxHealth());
			float before = player.getHealth();

			boolean hurt = player.hurtServer(level, source, AMOUNT);
			helper.assertTrue(hurt, "the bypass-invulnerability hit must be accepted");
			assertNear(helper, AMOUNT, before - player.getHealth(),
					"damage bypassing invulnerability must not receive channel 29 scaling");
			helper.assertTrue(player.isAlive(), "the small bypass fixture hit must not kill the player");
			helper.succeed();
		} finally {
			dropPlayer(player);
		}
	}

	@GameTest(maxTicks = 80)
	public void entityDamageUsesCombatPipelineInsteadOfEnvironmentScaling(GameTestHelper helper) {
		ServerPlayer victim = survivalPlayer(helper, "env-victim");
		ServerPlayer attacker = survivalPlayer(helper, "env-attacker");
		ServerPlayer probe = survivalPlayer(helper, "env-probe");
		try {
			victim.getInventory().clearContent();
			probe.getInventory().clearContent();
			attacker.getInventory().clearContent();

			EnvironmentGear gear = equipEnvironmentGear(helper, victim);
			equipSameGear(helper, probe, gear);

			ServerLevel level = helper.getLevel();
			double x = victim.getX();
			double y = victim.getY();
			double z = victim.getZ();
			attacker.setPos(x, y, z);
			probe.setPos(x, y, z);

			DamageSource source = level.damageSources().playerAttack(attacker);
			DamageKind kind = DamageKind.of(source);
			boolean bypassArmour = source.is(DamageTypeTags.BYPASSES_ARMOR);
			Vec3 sourcePosition = source.getSourcePosition();
			if (sourcePosition == null) {
				sourcePosition = attacker.position();
			}

			double expectedHealthDamage = DamagePipeline.resolve(
					probe, kind, AMOUNT, 1.0, sourcePosition, bypassArmour).healthDamage();
			helper.assertTrue(expectedHealthDamage > 1.0E-6,
					"the entity fixture must produce a measurable combat health result");

			CombatState.set(victim.getUUID(), true);
			victim.invulnerableTime = 0;
			victim.setHealth(victim.getMaxHealth());
			float before = victim.getHealth();
			helper.assertTrue(expectedHealthDamage < before,
					"the entity fixture must leave the victim alive");

			boolean hurt = victim.hurtServer(level, source, AMOUNT);
			helper.assertFalse(hurt, "CombatDamage must cancel the outer vanilla hit after reapplying HP loss");
			double actualHealthDamage = before - victim.getHealth();
			assertNear(helper, expectedHealthDamage, actualHealthDamage,
					"entity damage must use the combat pipeline without raw channel 29 pre-scaling");
			helper.assertTrue(victim.isAlive(), "the entity fixture hit must not kill the victim");
			helper.succeed();
		} finally {
			dropPlayer(victim);
			dropPlayer(attacker);
			dropPlayer(probe);
		}
	}

	private static EnvironmentGear equipEnvironmentGear(GameTestHelper helper, ServerPlayer player) {
		for (int id = 1; id <= 600; id++) {
			for (long seed = 1; seed <= 64; seed++) {
				ItemStack stack;
				try {
					stack = GearFactory.create(id, seed);
				} catch (IllegalArgumentException notEquipment) {
					break;
				}
				Map<Integer, Double> raw = GearFactory.raw(stack);
				double raw29 = raw.getOrDefault(DamagePipeline.CHANNEL_ENVIRONMENT_TAKEN, 0.0);
				double multiplier = Math.max(0.0, 1.0 + raw29);
				if (raw29 == 0.0 || multiplier <= 0.0 || multiplier > 4.0
						|| Math.abs(multiplier - 1.0) < 1.0E-6) {
					continue;
				}
				for (int slot = 0; slot < GearSlots.SIZE; slot++) {
					if (slot == GearSlots.GENERATOR
							|| !GearSlots.get(player).stack(slot).isEmpty()
							|| !GearSlots.accepts(slot, stack)) {
						continue;
					}
					if (!GearSlots.replace(player, slot, stack)) {
						continue;
					}
					double worn = GearBonus.value(player,
							DamagePipeline.CHANNEL_ENVIRONMENT_TAKEN);
					helper.assertTrue(Math.abs(worn - raw29) <= 1.0E-9,
							"the worn item must expose its raw channel 29 value");
					return new EnvironmentGear(id, seed, slot, raw29);
				}
			}
		}
		throw new AssertionError("no wear-able catalogue gear with a safe non-zero raw channel 29 was found");
	}

	private static void equipSameGear(GameTestHelper helper, ServerPlayer player, EnvironmentGear gear) {
		boolean replaced = GearSlots.replace(player, gear.slot(),
				GearFactory.create(gear.id(), gear.seed()));
		helper.assertTrue(replaced,
				"the probe player must wear the same real channel 29 item in the same slot");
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
		new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket().handle(player.connection);
		helper.assertTrue(player.connection.hasClientLoaded(), "the fixture must finish loading");
		return player;
	}

	private static void dropPlayer(ServerPlayer player) {
		CombatState.clear(player.getUUID());
		player.disconnect();
		player.level().getServer().getPlayerList().remove(player);
	}

	private static void assertNear(GameTestHelper helper, double expected, double actual, String message) {
		helper.assertTrue(Math.abs(expected - actual) <= EPS,
				message + " (expected " + expected + ", was " + actual + ")");
	}
}
