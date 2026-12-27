package dev.g2xmc.combat;

import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.equipment.GearSlots;
import dev.g2xmc.gametest.MockConnection;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;

/** Exercise the same hit path as a hostile mob, not the vanilla hurt countdown. */
public final class DodgeWindowGameTest {
	@GameTest(maxTicks = 80)
	public void rollProtectsUnshieldedPlayer(GameTestHelper helper) {
		hit(helper, false, false);
	}

	@GameTest(maxTicks = 80)
	public void slideProtectsUnshieldedPlayer(GameTestHelper helper) {
		hit(helper, true, false);
	}

	@GameTest(maxTicks = 80)
	public void aFrontalHitStillSpendsShieldDuringRoll(GameTestHelper helper) {
		hit(helper, false, true);
	}

	private static void hit(GameTestHelper helper, boolean slide, boolean shield) {
		var level = helper.getLevel();
		var attacker = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 3);
		attacker.setNoAi(true);
		var player = MockConnection.named(helper, shield ? "G2Shield" : slide ? "G2Slide" : "G2Roll");
		try {
			Profiles.get(player).active = "mmj";
			player.setInvulnerable(false);
			player.getAbilities().invulnerable = false;
			player.invulnerableTime = 0;
			player.setHealth(player.getMaxHealth());
			player.setYRot(0);
			player.setXRot(0);
			player.setPos(attacker.getX(), attacker.getY(), attacker.getZ() - 1.5);
			player.setOnGround(true);
			if (shield) {
				helper.assertTrue(GearSlots.replace(player, GearSlots.GENERATOR,
						GearFactory.create(296, 0x5EED_0296L)), "equip real generator");
			}
			CombatState.set(player.getUUID(), true);
			CombatResources.refillFresh(player);
			player.setSprinting(slide);
			float before = player.getHealth();
			double charge = CombatResources.shield(player);
			helper.assertTrue(CombatRoll.act(player, slide), "grounded action must start");
			player.hurtServer(level, level.damageSources().mobAttack(attacker), 6.0F);
			helper.assertTrue(before == player.getHealth(), "hit on first tick removed health");
			helper.assertTrue(CombatResources.pain(player) == 0, "avoided hit added pain");
			if (shield) {
				helper.assertTrue(CombatResources.shield(player) < charge, "shield must resolve before roll");
			} else {
				var clock = (net.minecraft.world.level.storage.ServerLevelData) level.getLevelData();
				long now = clock.getGameTime();
				int ticks = slide ? 6 : 8;
				try {
					clock.setGameTime(now + ticks - 1);
					player.hurtServer(level, level.damageSources().mobAttack(attacker), 6.0F);
					helper.assertTrue(before == player.getHealth() && CombatResources.pain(player) == 0,
							"last protected tick should prevent both health damage and pain");
					clock.setGameTime(now + ticks);
					player.hurtServer(level, level.damageSources().mobAttack(attacker), 6.0F);
					helper.assertTrue(player.getHealth() < before && CombatResources.pain(player) > 0,
							"first expired tick must allow real damage and pain");
				} finally {
					clock.setGameTime(now);
				}
			}
		} finally {
			CombatRoll.clear(player.getUUID());
			CombatResources.clear(player.getUUID());
			CombatState.clear(player.getUUID());
			player.disconnect();
			level.getServer().getPlayerList().remove(player);
		}
		helper.succeed();
	}
}
