package dev.g2xmc.combat;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

public final class CombatBackpackGameTest {
	private static ServerPlayer prepare(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		WeaponSlots.setCombat(player, true);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(9, new ItemStack(Items.APPLE, 2));
		return player;
	}

	@GameTest(maxTicks = 60)
	public void realMenuIsReadOnlyAndCloseCancels(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		helper.assertTrue(CombatBackpackMenu.openFor(player), "Fabric menu must open");
		var menu = (CombatBackpackMenu) player.containerMenu;
		helper.assertTrue(menu.getSlot(9).getItem() == player.getInventory().getItem(9), "must bind actual slot");
		menu.clicked(9, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(menu.getCarried().isEmpty() && player.getInventory().getItem(9).getCount() == 2,
				"click must not transfer");
		helper.assertTrue(menu.acceptEat(player, menu.eatRequest(9)), "valid eat should begin");
		var progress = CombatEating.progress(player);
		helper.assertTrue(progress != null && progress.slot() == 9 && progress.remaining() > 0,
				"existing D84 progress must address the active server slot");
		player.closeContainer();
		helper.assertFalse(CombatEating.isEating(player), "menu removal must cancel immediately");
		for (int i = 0; i < 40; i++) CombatEating.tick(player);
		helper.assertTrue(player.getInventory().getItem(9).getCount() == 2 && player.getFoodData().getFoodLevel() == 10,
				"cancellation cannot eat or feed");
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void recycledContainerIdDoesNotRecycleItsEatSession(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		var previous = CombatBackpackMenu.forServer(9, player);
		var request = previous.eatRequest(9);
		var current = CombatBackpackMenu.forServer(9, player);
		player.containerMenu = current;
		helper.assertFalse(current.acceptEat(player, request), "an old menu request cannot target a recycled ID");
		var fresh = current.eatRequest(9);
		helper.assertTrue(current.acceptEat(player, fresh), "current menu's request should start");
		previous.removed(player);
		helper.assertTrue(CombatEating.isEating(player), "late removal of another menu must not cancel current request");
		for (int i = 0; i < 40; i++) CombatEating.tick(player);
		helper.assertTrue(player.getInventory().getItem(9).getCount() == 1 && player.getFoodData().getFoodLevel() > 10,
				"exactly one real item should be consumed");
		helper.assertFalse(current.acceptEat(player, fresh), "a menu must not repeat a completed request");
		player.containerMenu = player.inventoryMenu;
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}
}
