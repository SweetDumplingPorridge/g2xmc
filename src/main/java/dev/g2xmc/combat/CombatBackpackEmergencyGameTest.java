package dev.g2xmc.combat;

import dev.g2xmc.player.EmergencySlot;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** D188: the combat backpack's emergency cell mirrors the real stack and guards swaps. */
public final class CombatBackpackEmergencyGameTest {
	private static Item bandage() {
		return G2Items.catalogueItem(EmergencySlot.BANDAGE_GLOBAL_ID);
	}

	private static ServerPlayer prepare(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		WeaponSlots.setCombat(player, true);
		return player;
	}

	@GameTest(maxTicks = 40)
	public void emergencyCellMirrorsTheRealStackAndRefusesReplays(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		try {
			Item item = bandage();
			helper.assertTrue(item != null, "the catalogue bandage must exist");
			ItemStack source = new ItemStack(item, 2);
			helper.assertTrue(EmergencySlot.eligible(source), "the bandage must be eligible");
			helper.assertTrue(CombatBackpackMenu.openFor(player), "the menu must open");
			var menu = (CombatBackpackMenu) player.containerMenu;
			player.getInventory().setItem(9, source.copy());
			menu.broadcastChanges();
			helper.assertTrue(menu.emergencyStack().isEmpty(), "the cell starts empty");
			long version = menu.emergencyVersion();

			var request = menu.emergencyRequest(9);
			helper.assertTrue(menu.acceptEmergency(player, request), "loading the cell must succeed");
			helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), source),
					"the attachment must hold the whole stack");
			helper.assertTrue(ItemStack.matches(menu.emergencyStack(), source),
					"menu slot 36 must mirror the attachment");
			helper.assertTrue(player.getInventory().getItem(9).isEmpty(),
					"the partner slot must be emptied");
			helper.assertTrue(menu.emergencyVersion() > version, "a write must advance the version");
			helper.assertFalse(menu.acceptEmergency(player, request), "a replayed request must be refused");
		} finally {
			player.containerMenu = player.inventoryMenu;
			WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void staleAndIneligibleSwapsAreRefused(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		try {
			helper.assertTrue(CombatBackpackMenu.openFor(player), "the menu must open");
			var menu = (CombatBackpackMenu) player.containerMenu;

			player.getInventory().setItem(10, new ItemStack(Items.STONE, 3));
			menu.broadcastChanges();
			var stone = menu.emergencyRequest(10);
			helper.assertFalse(menu.acceptEmergency(player, stone), "stone must not enter the cell");
			helper.assertTrue(menu.emergencyResponseCode()
							== CombatBackpackMenu.EmergencySwap.NOT_ELIGIBLE.ordinal() + 1,
					"the refusal must be NOT_ELIGIBLE");

			player.getInventory().setItem(11, new ItemStack(bandage(), 1));
			var load = menu.emergencyRequest(11);
			helper.assertTrue(menu.acceptEmergency(player, load), "the bandage must load");
			// Advance the version behind the menu's back; the next request carries the old one.
			helper.assertTrue(EmergencySlot.swap(player, 11), "external unload");
			var stale = menu.emergencyRequest(11);
			helper.assertFalse(menu.acceptEmergency(player, stale),
					"a request built before the external write must be refused");
			helper.assertTrue(menu.emergencyResponseCode()
							== CombatBackpackMenu.EmergencySwap.STALE.ordinal() + 1,
					"the refusal must be STALE");
			helper.assertTrue(ItemStack.matches(player.getInventory().getItem(11), new ItemStack(bandage(), 1)),
					"a stale request must not move the stack again");
		} finally {
			player.containerMenu = player.inventoryMenu;
			WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}
}
