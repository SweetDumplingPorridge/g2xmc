package dev.g2xmc.combat;

import dev.g2xmc.event.G2Events;
import dev.g2xmc.gametest.MockConnection;
import dev.g2xmc.net.CombatActionPayload;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;

/**
 * Riding and combat mode are mutually exclusive.
 */
public final class CombatRidingGameTest {
	private static ServerPlayer survivalPlayer(GameTestHelper helper, String name) {
		ServerPlayer player = MockConnection.named(helper, name);
		player.getInventory().clearContent();
		BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
		player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		return player;
	}

	private static void leave(ServerPlayer player, Entity... vehicles) {
		try {
			if (player != null) {
				var list = player.level().getServer().getPlayerList();
				try {
					player.stopRiding();
					CombatLifecycle.exit(player, CombatLifecycle.Reason.DISCONNECT);
					player.closeContainer();
					player.disconnect();
				} finally {
					list.remove(player);
				}
			}
		} finally {
			for (Entity vehicle : vehicles) {
				if (vehicle != null) {
					vehicle.discard();
				}
			}
		}
	}

	private static int run(ServerPlayer player, String command) {
		var source = player.createCommandSourceStack();
		try {
			return source.getServer().getCommands().getDispatcher().execute(command, source);
		} catch (Exception e) {
			throw new AssertionError("command failed: " + command, e);
		}
	}

	@GameTest(maxTicks = 60)
	public void mountedPlayerCannotEnterCombatUntilDismounted(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper, "riding-toggle");
		Entity horse = null;
		try {
			horse = helper.spawn(EntityTypes.HORSE, 3, 2, 3);
			helper.assertFalse(CombatInteractionLock.refusesRiding(player),
					"outside combat riding is not restricted");
			helper.assertTrue(player.startRiding(horse, true, true),
					"vanilla mounting must still work outside combat");
			helper.assertTrue(player.isPassenger(), "precondition: mounted");
			helper.assertFalse(WeaponSlots.toggleCombat(player),
					"mounted toggle must be refused");
			helper.assertFalse(CombatState.isActive(player.getUUID()),
					"refused toggle must leave combat off");
			CombatNetwork.handle(player, new CombatActionPayload(CombatActionPayload.TOGGLE, 0));
			helper.assertFalse(CombatState.isActive(player.getUUID()),
					"the packet toggle path must share the riding refusal");

			player.stopRiding();
			helper.assertFalse(player.isPassenger(), "dismount must remain available");
			helper.assertTrue(WeaponSlots.toggleCombat(player),
					"the toggle must succeed after dismounting");
			helper.assertTrue(CombatState.isActive(player.getUUID()),
					"accepted toggle must enter combat");
		} finally {
			leave(player, horse);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void combatRefusesMountingVanillaVehiclesInBothStancesAndKeepsRescue(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper, "combat-mount");
		ServerPlayer downed = null;
		Entity horse = null;
		Entity boat = null;
		Entity minecart = null;
		try {
			helper.assertTrue(WeaponSlots.assign(player, 0, new ItemStack(G2Items.LIGHT_PISTOL)),
					"assign fixture");
			helper.assertTrue(WeaponSlots.setCombat(player, true), "enter combat fixture");
			helper.assertTrue(CombatInteractionLock.stanceOf(player)
					== CombatHandPolicy.Stance.COMBAT_DRAWN,
					"precondition: drawn combat stance");

			horse = helper.spawn(EntityTypes.HORSE, 3, 2, 3);
			boat = helper.spawn(EntityTypes.OAK_BOAT, 4, 2, 4);
			minecart = helper.spawn(EntityTypes.MINECART, 5, 2, 5);
			Entity[] vehicles = {horse, boat, minecart};
			String[] labels = {"horse", "boat", "minecart"};
			for (int i = 0; i < vehicles.length; i++) {
				helper.assertFalse(player.startRiding(vehicles[i], true, true),
						"drawn combat must refuse mounting the " + labels[i]);
				helper.assertFalse(player.isPassenger(),
						"refused mount must leave the " + labels[i] + " without a passenger");
				helper.assertTrue(CombatInteractionLock.onUseEntity(player, helper.getLevel(),
						InteractionHand.MAIN_HAND, vehicles[i], null) == InteractionResult.FAIL,
						"right-clicking the " + labels[i] + " must also be refused");
			}

			helper.assertTrue(WeaponSlots.holster(player), "holster fixture");
			helper.assertTrue(CombatInteractionLock.stanceOf(player)
					== CombatHandPolicy.Stance.COMBAT_HOLSTERED,
					"precondition: sheathed combat stance");
			for (int i = 0; i < vehicles.length; i++) {
				helper.assertFalse(player.startRiding(vehicles[i], true, true),
						"sheathed combat must still refuse mounting the " + labels[i]);
				helper.assertFalse(player.isPassenger(),
						"refused sheathed mount must leave the " + labels[i] + " empty");
			}

			downed = survivalPlayer(helper, "combat-rescue-target");
			helper.assertTrue(Downed.enter(downed), "downed fixture");
			helper.assertTrue(CombatInteractionLock.isReviving(player, downed),
					"a combat player right-clicking a downed ally is the revive path");
			helper.assertTrue(CombatInteractionLock.onUseEntity(player, helper.getLevel(),
					InteractionHand.MAIN_HAND, downed, null) == InteractionResult.PASS,
					"E rescue must stay allowed in combat");
		} finally {
			leave(downed);
			leave(player, horse, boat, minecart);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void abnormalMountedCombatRefusesManualExitWithoutResettingState(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper, "riding-abnormal");
		Entity horse = null;
		try {
			horse = helper.spawn(EntityTypes.HORSE, 3, 2, 3);
			helper.assertTrue(player.startRiding(horse, true, true), "mount fixture");
			CombatState.set(player.getUUID(), true);
			CombatSession.enter(player);
			CombatResources.refill(player, true);
			helper.assertTrue(WeaponSlots.assign(player, 0, new ItemStack(G2Items.LIGHT_PISTOL)),
					"weapon fixture");
			helper.assertTrue(CombatResources.spendStamina(player, 1.0),
					"stamina spend fixture");

			double staminaBefore = CombatResources.stamina(player);
			long readyBefore = CombatResources.staminaReadyAt(player);
			ItemStack weaponBefore = WeaponSlots.loadout(player).get(0);
			int weaponCount = weaponBefore.getCount();
			helper.assertTrue(CombatState.isActive(player.getUUID()), "precondition: active");
			helper.assertTrue(CombatSession.inSession(player), "precondition: session");

			helper.assertFalse(WeaponSlots.setCombat(player, false),
					"mounted combat must refuse manual exit");
			helper.assertTrue(CombatState.isActive(player.getUUID()),
					"refused exit must leave combat active");
			helper.assertTrue(CombatSession.inSession(player),
					"refused exit must leave the session in place");
			helper.assertTrue(CombatResources.stamina(player) == staminaBefore,
					"refused exit must not reset stamina");
			helper.assertTrue(CombatResources.staminaReadyAt(player) == readyBefore,
					"refused exit must not reset the stamina recovery timer");
			helper.assertTrue(WeaponSlots.loadout(player).get(0).getItem() == weaponBefore.getItem()
					&& WeaponSlots.loadout(player).get(0).getCount() == weaponCount,
					"refused exit must not reset or replace the weapon slot");

			player.stopRiding();
			helper.assertFalse(player.isPassenger(),
					"dismount must still work in the abnormal mounted combat state");
			helper.assertTrue(WeaponSlots.setCombat(player, false),
					"manual exit must succeed after dismounting");
			helper.assertFalse(CombatState.isActive(player.getUUID()),
					"accepted exit must clear combat");
		} finally {
			leave(player, horse);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void disconnectAndRespawnStillClearMountedCombat(GameTestHelper helper) {
		ServerPlayer disconnected = survivalPlayer(helper, "riding-disconnect");
		ServerPlayer respawned = survivalPlayer(helper, "riding-respawn");
		Entity horseA = null;
		Entity horseB = null;
		try {
			horseA = helper.spawn(EntityTypes.HORSE, 3, 2, 3);
			helper.assertTrue(disconnected.startRiding(horseA, true, true), "disconnect mount fixture");
			CombatState.set(disconnected.getUUID(), true);
			CombatSession.enter(disconnected);
			CombatLifecycle.exit(disconnected, CombatLifecycle.Reason.DISCONNECT);
			helper.assertFalse(CombatState.isActive(disconnected.getUUID()),
					"disconnect must clear combat even while mounted");
			helper.assertFalse(CombatSession.inSession(disconnected),
					"disconnect must drop the combat session while mounted");
			helper.assertTrue(disconnected.isPassenger(),
					"disconnect cleanup must not force a dismount");
			disconnected.stopRiding();
			helper.assertFalse(disconnected.isPassenger(), "dismount after disconnect cleanup");

			horseB = helper.spawn(EntityTypes.HORSE, 4, 2, 4);
			helper.assertTrue(respawned.startRiding(horseB, true, true), "respawn mount fixture");
			CombatState.set(respawned.getUUID(), true);
			CombatSession.enter(respawned);
			G2Events.afterRespawn(respawned, respawned, false);
			helper.assertFalse(CombatState.isActive(respawned.getUUID()),
					"respawn must clear combat even while mounted");
			helper.assertFalse(CombatSession.inSession(respawned),
					"respawn must drop the combat session while mounted");
			helper.assertTrue(respawned.isPassenger(),
					"respawn cleanup must not force a dismount");
			respawned.stopRiding();
			helper.assertTrue(WeaponSlots.setCombat(respawned, true),
					"combat can be entered again after respawn cleanup and dismount");
		} finally {
			leave(disconnected, horseA);
			leave(respawned, horseB);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void commandFeedbackReflectsRidingRefusal(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper, "riding-command");
		ServerPlayer anomaly = survivalPlayer(helper, "riding-command-anomaly");
		Entity horse = null;
		Entity horse2 = null;
		try {
			horse = helper.spawn(EntityTypes.HORSE, 3, 2, 3);
			helper.assertTrue(player.startRiding(horse, true, true), "mount fixture");
			helper.assertTrue(run(player, "g2 combat") == 0,
					"mounted toggle command must report failure");
			helper.assertFalse(CombatState.isActive(player.getUUID()),
					"refused command toggle must leave combat off");
			helper.assertTrue(run(player, "g2 combat on") == 0,
					"mounted on command must report failure");
			helper.assertFalse(CombatState.isActive(player.getUUID()),
					"refused on command must leave combat off");

			player.stopRiding();
			helper.assertTrue(run(player, "g2 combat on") == 1,
					"dismounted on command must report success");
			helper.assertTrue(CombatState.isActive(player.getUUID()),
					"accepted on command must enter combat");

			horse2 = helper.spawn(EntityTypes.HORSE, 4, 2, 4);
			helper.assertTrue(anomaly.startRiding(horse2, true, true), "anomaly mount fixture");
			CombatState.set(anomaly.getUUID(), true);
			CombatSession.enter(anomaly);
			helper.assertTrue(run(anomaly, "g2 combat off") == 0,
					"mounted off command must report failure");
			helper.assertTrue(CombatState.isActive(anomaly.getUUID()),
					"refused off command must leave combat active");
			helper.assertTrue(run(anomaly, "g2 combat") == 0,
					"mounted toggle-off command must report failure");
			helper.assertTrue(CombatState.isActive(anomaly.getUUID()),
					"refused toggle-off command must leave combat active");
		} finally {
			leave(player, horse);
			leave(anomaly, horse2);
		}
		helper.succeed();
	}
}
