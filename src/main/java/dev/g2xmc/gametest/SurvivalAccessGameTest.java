package dev.g2xmc.gametest;

import dev.g2xmc.combat.CombatBackpack;
import dev.g2xmc.combat.CombatBackpackMenu;
import dev.g2xmc.combat.CombatBackpackNetwork;
import dev.g2xmc.combat.CombatLifecycle;
import dev.g2xmc.combat.CombatManualPickup;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.command.G2Permissions;
import dev.g2xmc.equipment.GearBackpackMenu;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.equipment.GearMenu;
import dev.g2xmc.equipment.GearSlots;
import dev.g2xmc.player.BackpackStorage;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Ordinary survival access to the equipment, expansion and combat backpack paths. */
public final class SurvivalAccessGameTest {
	private static void clearVanilla(ServerPlayer player) {
		player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
	}

	private static int findBackpackSlot(GearMenu menu, int inventoryIndex) {
		for (int slot = GearMenu.PLAYER_START; slot < GearMenu.PLAYER_END; slot++) {
			if (menu.getSlot(slot).getContainerSlot() == inventoryIndex) {
				return slot;
			}
		}
		return -1;
	}

	private static void placeFromInventory(GameTestHelper helper, GearMenu menu, ServerPlayer player,
			int inventoryIndex, int gearSlot, ItemStack stack, Item expected) {
		player.getInventory().setItem(inventoryIndex, stack);
		int source = findBackpackSlot(menu, inventoryIndex);
		helper.assertTrue(source >= GearMenu.PLAYER_START,
				"missing equipment menu slot for inventory index " + inventoryIndex);
		menu.clicked(source, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(menu.getCarried().is(expected) && menu.getCarried().getCount() == 1,
				"clicking backpack source must pick up exactly one " + expected);
		menu.clicked(gearSlot, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(menu.getCarried().isEmpty(),
				"placing " + expected + " into gear slot " + gearSlot + " must empty the cursor");
		helper.assertTrue(menu.getSlot(gearSlot).getItem().is(expected)
						&& menu.getSlot(gearSlot).getItem().getCount() == 1,
				"gear slot " + gearSlot + " must display " + expected);
		helper.assertTrue(player.getInventory().getItem(inventoryIndex).isEmpty(),
				"source backpack slot must be empty after placing " + expected);
	}

	private static ItemEntity drop(ServerPlayer player, ItemStack stack) {
		ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack);
		item.setNoPickUpDelay();
		item.setTarget(null);
		player.level().addFreshEntity(item);
		return item;
	}

	private static int count(ServerPlayer player, Item item) {
		int total = 0;
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static void leave(GameTestHelper helper, ServerPlayer player) {
		CombatBackpack.close(player);
		if (CombatState.isActive(player.getUUID())) {
			CombatLifecycle.exit(player, CombatLifecycle.Reason.DISCONNECT);
		}
		CombatState.clear(player.getUUID());
		player.closeContainer();
		player.getInventory().clearContent();
		clearVanilla(player);
		player.setAttached(GearSlots.ATTACHMENT, GearSlots.empty());
		player.setAttached(BackpackStorage.ATTACHMENT, BackpackStorage.empty());
		player.disconnect();
		helper.getLevel().getServer().getPlayerList().remove(player);
	}

	@GameTest(maxTicks = 200)
	public void ordinarySurvivalUsesGearExpansionAndCombatBackpackThenCombatLocksRewear(GameTestHelper helper) {
		ServerPlayer player = MockConnection.named(helper, "survival-access");
		player.getInventory().clearContent();
		clearVanilla(player);
		player.setAttached(GearSlots.ATTACHMENT, GearSlots.empty());
		player.setAttached(BackpackStorage.ATTACHMENT, BackpackStorage.empty());
		ItemEntity drop = null;
		try {
			helper.assertFalse(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"fixture must be an ordinary survival player");
			helper.assertFalse(player.isCreative() || player.isSpectator(),
					"fixture must be a survival player");
			var source = player.createCommandSourceStack();
			helper.assertFalse(G2Permissions.admin(source),
					"ordinary player must not pass the admin gate");
			helper.assertFalse(G2Permissions.debug(source),
					"ordinary player must not pass the debug gate");

			Item gloves = G2Items.catalogueItem(1);
			helper.assertTrue(gloves != null, "gloves catalogue item must be registered");

			helper.assertTrue(GearMenu.openFor(player),
					"ordinary survival must open the equipment menu");
			helper.assertTrue(player.containerMenu instanceof GearMenu,
					"equipment open must install GearMenu");
			GearMenu gear = (GearMenu) player.containerMenu;
			helper.assertTrue(gear.stillValid(player),
					"ordinary equipment menu must stay valid");

			placeFromInventory(helper, gear, player, 0, 0, new ItemStack(gloves), gloves);
			helper.assertTrue(GearSlots.get(player).stack(GearSlots.GLOVES).is(gloves),
					"ordinary placement must persist gloves in GearSlots");

			ItemStack beltStack = GearFactory.create(60, 1L);
			ItemStack expectedBelt = beltStack.copy();
			placeFromInventory(helper, gear, player, 1, 1, beltStack, expectedBelt.getItem());
			helper.assertTrue(ItemStack.matches(GearSlots.get(player).stack(GearSlots.BELT), expectedBelt),
					"ordinary placement must persist the capacity belt");
			helper.assertTrue(BackpackStorage.capacity(player) >= 1,
					"equipped capacity belt must grant expansion capacity");

			helper.assertTrue(gear.clickMenuButton(player, GearMenu.OPEN_STORAGE),
					"ordinary player must open expansion from the equipment page");
			helper.assertTrue(player.containerMenu instanceof GearBackpackMenu,
					"open-storage button must install GearBackpackMenu");
			GearBackpackMenu expansion = (GearBackpackMenu) player.containerMenu;
			helper.assertTrue(expansion.stillValid(player) && expansion.capacity() >= 1,
					"ordinary expansion page must be valid with capacity");

			ItemStack emerald = new ItemStack(Items.EMERALD, 37);
			ItemStack expectedEmerald = emerald.copy();
			player.getInventory().setItem(0, emerald);
			helper.assertTrue(expansion.clickMenuButton(player, GearBackpackMenu.MAIN_END),
					"ordinary player must store into expansion");
			helper.assertTrue(player.getInventory().getItem(0).isEmpty()
							&& ItemStack.matches(BackpackStorage.of(player).stack(0), expectedEmerald),
					"stored expansion stack must be the exact original");
			helper.assertTrue(expansion.clickMenuButton(player, 0),
					"ordinary player must withdraw from expansion");
			helper.assertTrue(ItemStack.matches(player.getInventory().getItem(0), expectedEmerald)
							&& BackpackStorage.of(player).isEmpty(),
					"withdrawn expansion stack must return unchanged");
			player.getInventory().setItem(0, ItemStack.EMPTY);
			player.closeContainer();
			helper.assertTrue(player.containerMenu == player.inventoryMenu,
					"closing expansion must restore the inventory menu");

			helper.assertTrue(GearMenu.openFor(player),
					"ordinary player must reopen equipment after expansion");
			gear = (GearMenu) player.containerMenu;
			gear.clicked(0, 0, ContainerInput.PICKUP, player);
			helper.assertTrue(gear.getCarried().is(gloves),
					"taking gloves out must put them on the cursor");
			int gloveDeposit = findBackpackSlot(gear, 2);
			helper.assertTrue(gloveDeposit >= GearMenu.PLAYER_START,
					"missing backpack menu slot for gloves");
			gear.clicked(gloveDeposit, 0, ContainerInput.PICKUP, player);
			helper.assertTrue(gear.getCarried().isEmpty() && player.getInventory().getItem(2).is(gloves),
					"gloves must return to the backpack before combat");
			helper.assertTrue(GearSlots.get(player).stack(GearSlots.GLOVES).isEmpty(),
					"gloves must be off before the combat re-wear check");
			helper.assertTrue(gear.stillValid(player),
					"equipment menu must stay valid before combat");

			helper.assertTrue(WeaponSlots.setCombat(player, true),
					"ordinary survival must enter combat");
			helper.assertTrue(CombatState.isActive(player.getUUID()),
					"combat entry must activate combat state");
			helper.assertFalse(gear.stillValid(player),
					"entering combat must invalidate the gear menu");
			helper.assertFalse(GearMenu.openFor(player),
					"combat must refuse reopening equipment");
			helper.assertFalse(GearBackpackMenu.openFor(player),
					"combat must refuse reopening expansion");
			int lockedSource = findBackpackSlot(gear, 2);
			gear.clicked(lockedSource, 0, ContainerInput.PICKUP, player);
			gear.clicked(0, 0, ContainerInput.PICKUP, player);
			helper.assertTrue(gear.getCarried().isEmpty()
							&& GearSlots.get(player).stack(GearSlots.GLOVES).isEmpty()
							&& player.getInventory().getItem(2).is(gloves),
					"gloves must not be re-equipped while in combat");
			player.closeContainer();
			helper.assertTrue(player.containerMenu == player.inventoryMenu,
					"combat entry must not leave a gear menu open");

			helper.assertTrue(CombatBackpack.clientEntryAllowed(player),
					"ordinary survival I entry must be allowed");
			helper.assertTrue(CombatBackpackNetwork.requestOpen(player),
					"ordinary survival must open the combat backpack with I");
			helper.assertTrue(player.containerMenu instanceof CombatBackpackMenu,
					"I request must install CombatBackpackMenu");
			helper.assertTrue(CombatManualPickup.manualPathOpen(player),
					"open combat backpack must be the manual pickup path");
			CombatBackpackMenu backpack = (CombatBackpackMenu) player.containerMenu;
			drop = drop(player, new ItemStack(Items.DIAMOND, 1));
			var request = backpack.pickupRequest(drop.getUUID());
			helper.assertTrue(request != null && request.valid(),
					"combat backpack menu must build a valid pickup request");
			helper.assertTrue(CombatBackpackNetwork.requestPickup(player, request),
					"ordinary server pickup intent must move the nearby drop");
			helper.assertTrue(drop.isRemoved() && count(player, Items.DIAMOND) == 1,
					"manual pickup must deliver exactly one diamond");
			helper.assertTrue(backpack.pickupResponseCode()
							== CombatManualPickup.Outcome.PICKED_UP.ordinal() + 1,
					"pickup response must report PICKED_UP");

			player.closeContainer();
			helper.assertTrue(WeaponSlots.setCombat(player, false),
					"ordinary survival must leave combat");
			helper.assertFalse(CombatState.isActive(player.getUUID()),
					"leaving combat must clear combat state");
			helper.assertTrue(GearMenu.openFor(player),
					"leaving combat must restore equipment access");
			GearMenu restored = (GearMenu) player.containerMenu;
			helper.assertTrue(restored.stillValid(player),
					"restored equipment menu must stay valid");
			int gloveSource = findBackpackSlot(restored, 2);
			helper.assertTrue(gloveSource >= GearMenu.PLAYER_START,
					"missing glove slot after leaving combat");
			restored.clicked(gloveSource, 0, ContainerInput.PICKUP, player);
			helper.assertTrue(restored.getCarried().is(gloves),
					"cursor must hold gloves after leaving combat");
			restored.clicked(0, 0, ContainerInput.PICKUP, player);
			helper.assertTrue(restored.getCarried().isEmpty()
							&& GearSlots.get(player).stack(GearSlots.GLOVES).is(gloves)
							&& player.getInventory().getItem(2).isEmpty(),
					"ordinary player must re-equip gloves after leaving combat");
			helper.succeed();
		} finally {
			if (drop != null) {
				drop.discard();
			}
			leave(helper, player);
		}
	}
}
