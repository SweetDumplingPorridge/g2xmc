package dev.g2xmc.combat;

import dev.g2xmc.gametest.MockConnection;
import net.minecraft.server.permissions.Permissions;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** D124: combat backpack menu exposes nearby drops and requests server pickup. */
public final class CombatBackpackPickupGameTest {
	private static ServerPlayer survivalPlayer(GameTestHelper helper, String name) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
				cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	private static ItemEntity drop(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
		// A fresh mock login starts at world zero. Only the test chunk is guaranteed
		// to be entity-tracked when this group runs before any other game tests.
		var feet = helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
		player.setPos(feet.getX()+.5, feet.getY(), feet.getZ()+.5);
		ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack);
		item.setNoPickUpDelay();
		item.setTarget(null);
		helper.assertTrue(player.level().addFreshEntity(item) && player.level().getEntity(item.getUUID())==item,
				"fixture drop must be visible by UUID in the loaded test chunk");
		return item;
	}

	private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
		int total = 0;
		for (int slot = 0; slot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	@GameTest(maxTicks = 60)
	public void menuNearbyPickupUsesServerPathAndRejectsReplay(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper, "backpack-pickup-player");
		player.getInventory().clearContent();
		ItemEntity first = null;
		ItemEntity second = null;
		try {
			CombatState.set(player.getUUID(), true);
			CombatBackpackMenu menu = CombatBackpackMenu.forServer(17, player);
			player.containerMenu = menu;
			helper.assertTrue(CombatManualPickup.manualPathOpen(player),
					"the open combat backpack menu must be the valid manual path");

			first = drop(helper, player, new ItemStack(Items.DIAMOND, 1));
			// While the menu is the manual path, vanilla instant pickup is closed.
			first.playerTouch(player);
			helper.assertTrue(count(player, Items.DIAMOND) == 0 && first.isAlive(),
					"auto-pickup must stay closed while the backpack menu is open");
			var request = menu.pickupRequest(first.getUUID());
			helper.assertTrue(request != null && request.valid(), "menu must build a pickup request");
			helper.assertTrue(menu.acceptPickup(player, request),
					"a server-validated pickup request must move the drop");
			helper.assertTrue(first.isRemoved() && count(player, Items.DIAMOND) == 1,
					"the nearby drop must be moved into the inventory exactly once");
			helper.assertTrue(menu.pickupResponseCode()
							== CombatManualPickup.Outcome.PICKED_UP.ordinal() + 1,
					"response must report PICKED_UP, got " + menu.pickupResponseCode());
			helper.assertFalse(menu.acceptPickup(player, request),
					"replaying the same pickup request must be rejected");
			helper.assertTrue(count(player, Items.DIAMOND) == 1,
					"replaying the pickup request must not duplicate the item");

			// Close the menu: manual path ends and ordinary pickup returns.
			player.containerMenu = player.inventoryMenu;
			CombatBackpack.close(player);
			CombatState.set(player.getUUID(), false);
			second = drop(helper, player, new ItemStack(Items.DIAMOND, 1));
			second.playerTouch(player);
			helper.assertTrue(second.isRemoved() && count(player, Items.DIAMOND) == 2,
					"ordinary auto-pickup must return after leaving combat/backpack");
			helper.succeed();
		} finally {
			if (first != null) first.discard();
			if (second != null) second.discard();
			CombatBackpack.close(player);
			CombatState.clear(player.getUUID());
			player.getInventory().clearContent();
			player.disconnect();
			player.level().getServer().getPlayerList().remove(player);
		}
	}

	@GameTest(maxTicks = 60)
	public void closingOnlyTheBackpackRestoresAutoPickupWhileStillInCombat(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper, "backpack-close-only-player");
		player.getInventory().clearContent();
		ItemEntity drop = null;
		try {
			CombatState.set(player.getUUID(), true);
			CombatBackpackMenu menu = CombatBackpackMenu.forServer(18, player);
			player.containerMenu = menu;
			helper.assertTrue(CombatManualPickup.manualPathOpen(player),
					"the open backpack menu must be the manual path");
			drop = drop(helper, player, new ItemStack(Items.DIAMOND, 1));
			drop.playerTouch(player);
			helper.assertTrue(drop.isAlive() && count(player, Items.DIAMOND) == 0,
					"auto-pickup must be closed while the menu is open");

			// Close only the container: combat stays active and no debug session is
			// cleared, so this isolates the menu-close restoration from leaving combat.
			player.closeContainer();
			helper.assertTrue(CombatState.isActive(player.getUUID()),
					"combat must remain active after closing only the backpack");
			helper.assertFalse(CombatManualPickup.manualPathOpen(player),
					"closing only the backpack must end the manual path");
			drop.playerTouch(player);
			helper.assertTrue(drop.isRemoved() && count(player, Items.DIAMOND) == 1,
					"ordinary auto-pickup must return after closing only the backpack");
			helper.succeed();
		} finally {
			if (drop != null) drop.discard();
			CombatBackpack.close(player);
			CombatState.clear(player.getUUID());
			player.getInventory().clearContent();
			player.disconnect();
			player.level().getServer().getPlayerList().remove(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void pickupWithFullInventoryReportsFullWithoutMovingDrop(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper, "backpack-full-pickup-player");
		player.getInventory().clearContent();
		ItemEntity drop = null;
		try {
			for (int slot = 0; slot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; slot++) {
				player.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
			}
			CombatState.set(player.getUUID(), true);
			CombatBackpackMenu menu = CombatBackpackMenu.forServer(19, player);
			player.containerMenu = menu;
			drop = drop(helper, player, new ItemStack(Items.DIAMOND, 1));
			var request = menu.pickupRequest(drop.getUUID());
			helper.assertTrue(request != null && request.valid(),
					"full-inventory fixture must build a valid pickup request");
			helper.assertFalse(menu.acceptPickup(player, request),
					"a full inventory must refuse the pickup instead of reporting success");
			helper.assertTrue(menu.pickupResponseCode()
							== CombatManualPickup.Outcome.INVENTORY_FULL.ordinal() + 1,
					"a full inventory must report INVENTORY_FULL, got " + menu.pickupResponseCode());
			helper.assertTrue(drop.isAlive() && !drop.isRemoved()
							&& drop.getItem().is(Items.DIAMOND) && drop.getItem().getCount() == 1
							&& count(player, Items.DIAMOND) == 0,
					"a refused full-inventory pickup must leave the drop untouched");
			helper.succeed();
		} finally {
			if (drop != null) drop.discard();
			CombatBackpack.close(player);
			CombatState.clear(player.getUUID());
			player.getInventory().clearContent();
			player.disconnect();
			player.level().getServer().getPlayerList().remove(player);
		}
	}

	@GameTest(maxTicks = 60)
	public void ordinarySurvivalOpensIAndPicksUpWithoutOperatorPermission(GameTestHelper helper) {
		ServerPlayer player = MockConnection.named(helper, "backpack-i-survival");
		player.getInventory().clearContent();
		ItemEntity drop = null;
		try {
			CombatState.set(player.getUUID(), true);
			helper.assertFalse(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"the fixture must be an ordinary survival player");
			helper.assertTrue(CombatBackpack.clientEntryAllowed(player),
					"the I entry must be available to ordinary players by default");
			helper.assertTrue(CombatBackpackNetwork.requestOpen(player),
					"the I request must open the backpack for ordinary survival");
			helper.assertTrue(player.containerMenu instanceof CombatBackpackMenu,
					"the backpack menu must open");
			helper.assertTrue(CombatManualPickup.manualPathOpen(player),
					"the opened I menu must be the manual pickup path");
			drop = drop(helper, player, new ItemStack(Items.DIAMOND, 1));
			var menu = (CombatBackpackMenu) player.containerMenu;
			var request = menu.pickupRequest(drop.getUUID());
			helper.assertTrue(request != null && request.valid(),
					"the open menu must build a pickup request");
			helper.assertTrue(CombatBackpackNetwork.requestPickup(player, request),
					"the server pickup intent must move the nearby drop");
			helper.assertTrue(drop.isRemoved() && count(player, Items.DIAMOND) == 1,
					"manual pickup must deliver exactly one diamond");
			helper.assertTrue(menu.pickupResponseCode()
							== CombatManualPickup.Outcome.PICKED_UP.ordinal() + 1,
					"pickup response must report PICKED_UP, got " + menu.pickupResponseCode());
		} finally {
			if (drop != null) drop.discard();
			CombatBackpack.close(player);
			CombatState.clear(player.getUUID());
			player.getInventory().clearContent();
			player.disconnect();
			player.level().getServer().getPlayerList().remove(player);
		}
		helper.succeed();
	}
}
