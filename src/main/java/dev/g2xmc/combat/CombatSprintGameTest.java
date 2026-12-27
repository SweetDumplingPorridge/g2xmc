package dev.g2xmc.combat;

import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class CombatSprintGameTest {
	private static ServerPlayer combatPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
		Profiles.get(player).active = "mmj";
		WeaponSlots.setCombat(player, true);
		CombatResources.refill(player, true);
		return player;
	}

	private static void cleanup(ServerPlayer player) {
		CombatResources.clear(player.getUUID());
		WeaponSlots.setCombat(player, false);
		player.discard();
	}

	@GameTest(maxTicks = 60)
	public void combatSprintDrainsStaminaOnlyWhileMoving(GameTestHelper helper) {
		ServerPlayer player = combatPlayer(helper);
		try {
			player.setSprinting(true);
			player.setDeltaMovement(Vec3.ZERO);
			double stillBefore = CombatResources.stamina(player);
			CombatResources.tick(player);
			helper.assertTrue(Math.abs(CombatResources.stamina(player) - stillBefore) < 1.0E-9,
					"sprinting in place must not drain stamina");
			helper.assertTrue(player.isSprinting(), "sprinting in place must not stop sprint");

			player.setDeltaMovement(0.2, 0.0, 0.0);
			double movingBefore = CombatResources.stamina(player);
			CombatResources.tick(player);
			double after = CombatResources.stamina(player);
			helper.assertTrue(after < movingBefore,
					"sprinting while moving must drain stamina: " + movingBefore + " -> " + after);
			helper.assertTrue(player.isSprinting(), "sprint must stay active while stamina remains");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void emptyStaminaStopsSprintAndBlocksRestart(GameTestHelper helper) {
		ServerPlayer player = combatPlayer(helper);
		try {
			player.setSprinting(true);
			player.setDeltaMovement(0.2, 0.0, 0.0);
			CombatResources.spendStamina(player, CombatResources.stamina(player));
			helper.assertTrue(CombatResources.stamina(player) <= 0.0,
					"precondition: stamina must be empty");
			CombatResources.tick(player);
			helper.assertFalse(player.isSprinting(), "empty stamina must stop sprinting");
			helper.assertTrue(CombatResources.sprintExhausted(player),
					"empty stamina must lock sprinting");

			player.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(
					player, ServerboundPlayerCommandPacket.Action.START_SPRINTING));
			helper.assertFalse(player.isSprinting(),
					"holding sprint or double-tapping W must not bypass exhaustion");

			player.setSprinting(true);
			CombatResources.tick(player);
			helper.assertFalse(player.isSprinting(),
					"the tick must keep stopping sprint while exhausted");

			CombatResources.restoreStamina(player,
					CombatResources.staminaMax(player) * CombatResources.SPRINT_RECOVERY_FRACTION * 2.0);
			CombatResources.tick(player);
			helper.assertFalse(CombatResources.sprintExhausted(player),
					"enough recovered stamina must clear the lockout");
			player.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(
					player, ServerboundPlayerCommandPacket.Action.START_SPRINTING));
			helper.assertTrue(player.isSprinting(),
					"sprint must be allowed again after recovery");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void outOfCombatSprintIsUntouched(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
			Profiles.get(player).active = "mmj";
			player.setSprinting(true);
			player.setDeltaMovement(0.2, 0.0, 0.0);
			double before = CombatResources.stamina(player);
			CombatResources.tick(player);
			helper.assertTrue(player.isSprinting(), "out-of-combat sprint must not be stopped");
			helper.assertTrue(Math.abs(CombatResources.stamina(player) - before) < 1.0E-9,
					"out-of-combat sprint must not drain stamina");
			player.connection.handlePlayerCommand(new ServerboundPlayerCommandPacket(
					player, ServerboundPlayerCommandPacket.Action.START_SPRINTING));
			helper.assertTrue(player.isSprinting(),
					"out-of-combat sprint packets must be allowed");
		} finally {
			CombatResources.clear(player.getUUID());
			player.discard();
		}
		helper.succeed();
	}
}
