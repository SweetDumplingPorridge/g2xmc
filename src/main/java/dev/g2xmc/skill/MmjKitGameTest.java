package dev.g2xmc.skill;

import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Real server GameTests for {@link MmjKit}: guard conversion and burst, the
 * charged ultimate union, transient cleanup, and the passive darkness removal.
 *
 * <p>The tests call the kit directly so they do not depend on the eventual
 * character-action wiring. They still run real Minecraft damage through
 * {@code KitTools}, so damage events and invulnerability handling are exercised.
 */
public final class MmjKitGameTest {
	private static Vec3 feet(GameTestHelper helper, int x, int y, int z) {
		BlockPos pos = helper.absolutePos(new BlockPos(x, y + 15, z));
		return new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
	}

	private static void place(ServerPlayer player, Vec3 position) {
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket().handle(player.connection);
		player.teleportTo(position.x, position.y, position.z);
		player.setYRot(0.0F);
		player.setYHeadRot(0.0F);
		player.setXRot(0.0F);
	}

	private static void prepare(ServerPlayer player) {
		Profiles.get(player).active = "mmj";
	}

	private static void reset(ServerPlayer player) {
		MmjKit.clear(player);
		dev.g2xmc.combat.CombatState.clear(player.getUUID());
		CombatResources.clear(player.getUUID());
		Profiles.set(player, new PlayerProfile());
		player.discard();
	}

	private static Mob stillCow(GameTestHelper helper, int x, int y, int z) {
		Mob cow = helper.spawn(EntityTypes.COW, x, y + 15, z);
		cow.setNoAi(true);
		cow.setNoGravity(true);
		return cow;
	}

	@GameTest(maxTicks = 60)
	public void guardConvertsDamageToPainAndReleasesTheShieldBurst(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			prepare(player);
			place(player, feet(helper, 4, 2, 8));
			LivingEntity enemy = stillCow(helper, 4, 2, 9);
			float before = enemy.getHealth();

			helper.assertTrue(MmjKit.cast(player, false), "Q must raise the shield");
			helper.assertTrue(MmjKit.guarding(player), "Q must report guarding");
			player.connection.handlePlayerCommand(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(
					player, net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_SPRINTING));
			helper.assertFalse(player.isSprinting(), "sprint packets must not bypass an active guard");
			helper.assertFalse(MmjKit.cast(player, true), "G must wait until the shield drops");

			dev.g2xmc.combat.CombatState.set(player.getUUID(), true);
			float hp = player.getHealth();
			player.hurtServer(helper.getLevel(), player.damageSources().mobAttack(enemy), 3);
			var update = dev.g2xmc.net.CombatResourcesPayload.of(player);
			helper.assertTrue(update.guarding() && update.painPercent() > 0 && player.getHealth() == hp,
					"a real monster hit must build visible pain instead of hurting the guard");
			double held = CombatResources.pain(player);
			CombatResources.tick(player);
			helper.assertTrue(player.getHealth() == hp && CombatResources.pain(player) == held,
					"guard must hold pain without reducing health");
			for (int i = 0; i < 10; i++) CombatResources.tick(player);
			MmjKit.guardDamage(player, 1);
			double refreshed = CombatResources.pain(player);
			for (int i = 0; i < 20; i++) CombatResources.tick(player);
			helper.assertTrue(refreshed > held && CombatResources.pain(player) == refreshed,
					"each guarded hit restarts the full quiet interval");
			CombatResources.tick(player);
			helper.assertTrue(MmjKit.guarding(player) && CombatResources.pain(player) < refreshed && player.getHealth() == hp,
					"pain must drain without releasing the shield or charging health");
			for (int i = 0; i < 8 && MmjKit.guarding(player); i++) {
				MmjKit.guardDamage(player,
						CombatResources.painCapacity(player) * 1000.0);
			}

			helper.assertFalse(MmjKit.guarding(player),
					"pain overflow must release the shield");
			helper.assertTrue(CombatResources.painOverflowing(player),
					"overflow must fill the pain bar");
			for (int i = 0; i < 20; i++) CombatResources.tick(player);
			helper.assertTrue(CombatResources.painOverflowing(player), "overflow also observes the impact delay");
			CombatResources.tick(player);
			helper.assertTrue(player.getHealth() == hp && !CombatResources.painOverflowing(player),
					"after the shield drops, pain recovery must never deduct health");
			helper.assertTrue(CombatResources.isStunned(player),
					"overflow must stagger the player");
			helper.assertTrue(enemy.getHealth() < before,
					"the release burst must hit a target within 2 m");
		} finally {
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void secondCastReleasesTheGuardEarly(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			prepare(player);
			place(player, feet(helper, 4, 2, 8));
			LivingEntity enemy = stillCow(helper, 4, 2, 9);
			float before = enemy.getHealth();

			helper.assertTrue(MmjKit.cast(player, false), "Q must raise the shield");
			helper.assertTrue(MmjKit.cast(player, false), "a second Q must release it");
			helper.assertFalse(MmjKit.guarding(player), "the shield must be down");
			helper.assertTrue(enemy.getHealth() < before,
					"the early release must still burst within 2 m");
		} finally {
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void ultimateChargesInvulnerableAndHitsTheFrontAndNearUnion(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		prepare(player);
		place(player, feet(helper, 4, 2, 8));
		LivingEntity front = stillCow(helper, 4, 2, 13);
		LivingEntity near = stillCow(helper, 4, 2, 7);
		LivingEntity behind = stillCow(helper, 4, 2, 3);
		float frontBefore = front.getHealth();
		float nearBefore = near.getHealth();
		float behindBefore = behind.getHealth();

		helper.assertTrue(MmjKit.cast(player, true), "G must start charging");
		helper.assertTrue(MmjKit.invulnerable(player), "G windup must be invulnerable");
		helper.assertFalse(MmjKit.guarding(player), "G must not raise Q");

		helper.runAfterDelay(55, () -> {
			MmjKit.tick(player);
			helper.assertTrue(front.getHealth() < frontBefore,
					"G must hit the 15 m front target");
			helper.assertTrue(near.getHealth() < nearBefore,
					"G must hit a target inside the 3 m union");
			helper.assertTrue(behind.getHealth() == behindBefore,
					"G must not hit a target outside the front cone and 3 m union");
			helper.runAfterDelay(10, () -> {
				helper.assertFalse(MmjKit.invulnerable(player),
						"G invulnerability must end after the strike");
				reset(player);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 100)
	public void clearCancelsAChargeWithoutStriking(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		prepare(player);
		place(player, feet(helper, 4, 2, 8));
		LivingEntity enemy = stillCow(helper, 4, 2, 13);
		float before = enemy.getHealth();

		helper.assertTrue(MmjKit.cast(player, true), "G must start charging");
		helper.assertTrue(MmjKit.invulnerable(player), "G windup must be invulnerable");
		MmjKit.clear(player);
		helper.assertFalse(MmjKit.invulnerable(player), "clear must drop invulnerability");
		helper.assertFalse(MmjKit.guarding(player), "clear must drop the guard flag");

		helper.runAfterDelay(60, () -> {
			MmjKit.tick(player);
			helper.assertTrue(enemy.getHealth() == before,
					"a cleared charge must not strike");
			reset(player);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 20)
	public void mmjRemovesVanillaDarknessOnTick(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			prepare(player);
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
			helper.assertTrue(player.getEffect(MobEffects.DARKNESS) != null,
					"precondition: darkness must be present");
			MmjKit.tick(player);
			helper.assertTrue(player.getEffect(MobEffects.DARKNESS) == null,
					"mmj tick must remove darkness");
		} finally {
			reset(player);
		}
		helper.succeed();
	}
}
