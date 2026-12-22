package dev.g2xmc.combat;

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

/** D121: manual pickup gate, nearby list, two-player/full/partial/leave boundaries. */
public final class CombatManualPickupGameTest {
	private static ServerPlayer survivalPlayer(GameTestHelper helper, String name) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
				cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		// Other templates can drop items at the shared login point in this batch.
		var at = helper.absolutePos(new net.minecraft.core.BlockPos(3, 2, 3));
		player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		return player;
	}

	private static ItemEntity drop(ServerPlayer player, ItemStack stack) {
		ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack);
		item.setNoPickUpDelay();
		item.setTarget(null);
		player.level().addFreshEntity(item);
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

	private static void openManual(ServerPlayer player) {
		CombatState.set(player.getUUID(), true);
		CombatBackpack.open(player);
	}

	private static void cleanup(ServerPlayer... players) {
		for (ServerPlayer player : players) {
			CombatBackpack.close(player);
			CombatState.clear(player.getUUID());
			player.getInventory().clearContent();
			player.disconnect();
			player.level().getServer().getPlayerList().remove(player);
		}
	}

	@GameTest(maxTicks = 80)
	public void manualPickupOnlyClosesAutoPickupWhilePathOpenAndConservesItems(GameTestHelper helper) {
		ServerPlayer first = survivalPlayer(helper, "manual-pickup-first");
		ServerPlayer second = survivalPlayer(helper, "manual-pickup-second");
		first.getInventory().clearContent();
		second.getInventory().clearContent();
		ItemEntity autoItem = null;
		ItemEntity shared = null;
		ItemEntity fullDrop = null;
		ItemEntity partialDrop = null;
		try {
			// A mock player's default spawn is shared by other loot tests.
			var origin = helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2));
			first.setPos(origin.getX(), origin.getY() + 12, origin.getZ());
			openManual(first);
			helper.assertTrue(CombatManualPickup.manualPathOpen(first),
					"combat backpack session must be the active manual path");

			autoItem = drop(first, new ItemStack(Items.DIAMOND, 1));
			autoItem.playerTouch(first);
			helper.assertTrue(count(first, Items.DIAMOND) == 0 && autoItem.isAlive(),
					"auto-pickup must be closed while the manual path is open");
			helper.assertTrue(CombatManualPickup.nearby(first).size() == 1,
					"the open manual path must list the nearby item");
			CombatBackpack.close(first);
			autoItem.playerTouch(first);
			helper.assertTrue(count(first, Items.DIAMOND) == 1 && autoItem.isRemoved(),
					"closing the manual path must restore ordinary auto-pickup");
			first.getInventory().clearContent();

			openManual(first);
			shared = drop(first, new ItemStack(Items.DIAMOND, 2));
			var list = CombatManualPickup.nearby(first);
			helper.assertTrue(list.size() == 1 && list.get(0).stack().getCount() == 2,
					"nearby list must report the drop count once: " + list);
			CombatManualPickup.Result one = CombatManualPickup.pick(first, shared.getUUID(), 1);
			helper.assertTrue(one.outcome() == CombatManualPickup.Outcome.PARTIAL && one.moved() == 1,
					"one requested item from two must be a partial pickup, got " + one);
			helper.assertTrue(shared.getItem().getCount() == 1 && count(first, Items.DIAMOND) == 1,
					"partial pickup must remove exactly one from the entity and add one to the bag");

			second.setPos(first.getX(), first.getY(), first.getZ());
			openManual(second);
			CombatManualPickup.Result rest = CombatManualPickup.pick(second, shared.getUUID(), 1);
			helper.assertTrue(rest.outcome() == CombatManualPickup.Outcome.PICKED_UP && rest.moved() == 1,
					"the second player must take the remaining one, got " + rest);
			helper.assertTrue(shared.isRemoved() && count(first, Items.DIAMOND) == 1
							&& count(second, Items.DIAMOND) == 1,
					"the shared drop must be conserved between the two players, not duplicated");
			CombatManualPickup.Result gone = CombatManualPickup.pick(second, shared.getUUID(), 1);
			helper.assertTrue(gone.outcome() == CombatManualPickup.Outcome.NOT_FOUND,
					"a picked-clean drop must not be picked again, got " + gone);

			// Full inventory: no move, entity untouched.
			first.getInventory().clearContent();
			for (int slot = 0; slot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; slot++) {
				first.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
			}
			fullDrop = drop(first, new ItemStack(Items.DIAMOND, 2));
			CombatManualPickup.Result full = CombatManualPickup.pick(first, fullDrop.getUUID(), 2);
			helper.assertTrue(full.outcome() == CombatManualPickup.Outcome.INVENTORY_FULL && full.moved() == 0,
					"a full inventory must refuse without moving, got " + full);
			helper.assertTrue(fullDrop.isAlive() && fullDrop.getItem().getCount() == 2,
					"a full inventory must leave the entity untouched");

			// Partial inventory: one free slot remains only for one diamond.
			first.getInventory().clearContent();
			for (int slot = 0; slot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; slot++) {
				first.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
			}
			first.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 63));
			partialDrop = drop(first, new ItemStack(Items.DIAMOND, 2));
			CombatManualPickup.Result partial = CombatManualPickup.pick(first, partialDrop.getUUID(), 2);
			helper.assertTrue(partial.outcome() == CombatManualPickup.Outcome.PARTIAL && partial.moved() == 1,
					"a one-space bag must accept exactly one, got " + partial);
			helper.assertTrue(count(first, Items.DIAMOND) == 64 && partialDrop.getItem().getCount() == 1,
					"partial pickup must conserve the diamond stack (bag 64 + entity 1)");

			// Closing or leaving combat rejects the manual path and restores auto-pickup.
			first.getInventory().clearContent();
			CombatBackpack.close(first);
			helper.assertTrue(CombatManualPickup.nearby(first).isEmpty(),
					"closing the backpack must close the nearby list");
			helper.assertTrue(CombatManualPickup.pick(first, partialDrop.getUUID(), 1).outcome()
							== CombatManualPickup.Outcome.NOT_OPEN,
					"closing the backpack must reject a manual pick");
			openManual(first);
			CombatState.set(first.getUUID(), false);
			helper.assertTrue(CombatManualPickup.pick(first, partialDrop.getUUID(), 1).outcome()
							== CombatManualPickup.Outcome.NOT_OPEN,
					"leaving combat must reject a manual pick");
			partialDrop.playerTouch(first);
			helper.assertTrue(partialDrop.isRemoved() && count(first, Items.DIAMOND) == 1,
					"after leaving combat, ordinary pickup must work again and conserve the last item");
			helper.succeed();
		} finally {
			if (autoItem != null) {
				autoItem.discard();
			}
			if (shared != null) {
				shared.discard();
			}
			if (fullDrop != null) {
				fullDrop.discard();
			}
			if (partialDrop != null) {
				partialDrop.discard();
			}
			cleanup(first, second);
		}
	}
}
