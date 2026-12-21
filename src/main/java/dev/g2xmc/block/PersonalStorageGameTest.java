package dev.g2xmc.block;

import java.util.Optional;

import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RecycleAmount;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class PersonalStorageGameTest {
	private static void grantAdmin(GameTestHelper helper, ServerPlayer player) {
		var playerList = helper.getLevel().getServer().getPlayerList();
		playerList.op(player.nameAndId(), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
	}

	private static void resetInventory(ServerPlayer player) {
		player.getInventory().setSelectedSlot(0);
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			player.getInventory().setItem(i, ItemStack.EMPTY);
		}
	}

	private static ItemStack marked(int count) {
		ItemStack stack = new ItemStack(Items.IRON_INGOT, count);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal("G2 storage trophy"));
		new RecycleAmount(77).setOn(stack);
		return stack;
	}

	private static ItemStack soleStack(Inventory inventory) {
		ItemStack found = ItemStack.EMPTY;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty()) {
				if (!found.isEmpty()) {
					return null;
				}
				found = stack;
			}
		}
		return found;
	}

	private static ItemStack find(Inventory inventory, Item item) {
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			if (inventory.getItem(i).is(item)) {
				return inventory.getItem(i);
			}
		}
		return ItemStack.EMPTY;
	}

	private static void release(GameTestHelper helper, ServerPlayer player) {
		var playerList = helper.getLevel().getServer().getPlayerList();
		playerList.deop(player.nameAndId());
		player.closeContainer();
		player.disconnect();
		playerList.remove(player);
	}

	@GameTest(maxTicks = 60)
	public void depositReloadWithdrawPreservesComponentsAndRejectsReplay(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			grantAdmin(helper, player);
			resetInventory(player);
			player.setAttached(PersonalStorage.ATTACHMENT, new PersonalStorage());
			ItemStack original = marked(3);
			Tag expected = ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, original).getOrThrow();
			player.setItemInHand(InteractionHand.MAIN_HAND, original);

			helper.assertTrue(PersonalStorage.apply(player, PersonalStorage.DEPOSIT_INDEX),
					"administrator must be able to deposit the main-hand stack");
			helper.assertTrue(player.getMainHandItem().isEmpty(),
					"deposit must remove the original main-hand stack");
			helper.assertFalse(PersonalStorage.apply(player, PersonalStorage.DEPOSIT_INDEX),
					"an empty hand must not create a second copy");
			helper.assertTrue(PersonalStorage.label(player, 1).getString().contains("G2 storage trophy"),
					"the stored slot label must expose the preserved custom name");

			PersonalStorage saved = player.getAttached(PersonalStorage.ATTACHMENT);
			helper.assertTrue(saved != null, "the storage attachment must exist after deposit");
			Tag encoded = PersonalStorage.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
			PersonalStorage reloaded = PersonalStorage.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
			player.setAttached(PersonalStorage.ATTACHMENT, reloaded);
			helper.assertTrue(PersonalStorage.apply(player, 1),
					"the persisted stack must be withdrawable after attachment reload");
			helper.assertFalse(PersonalStorage.apply(player, 1),
					"a repeated withdrawal must not duplicate the stack");

			ItemStack withdrawn = soleStack(player.getInventory());
			helper.assertTrue(withdrawn != null, "withdrawal must place exactly one stack in the inventory");
			helper.assertTrue(withdrawn.getCount() == 3, "the full stack count must survive");
			helper.assertTrue(RecycleAmount.of(withdrawn) == 77, "the mod component must survive");
			Tag actual = ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, withdrawn).getOrThrow();
			helper.assertTrue(expected.equals(actual),
					"all item components must survive deposit, codec reload and withdrawal");
			helper.succeed();
		} finally {
			release(helper, player);
		}
	}

	@GameTest(maxTicks = 60)
	public void upgradeIsAdminOnlyChargesOnceAndAddsCapacity(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			resetInventory(player);
			player.setAttached(PersonalStorage.ATTACHMENT, new PersonalStorage());
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 1));

			helper.assertFalse(PersonalStorage.apply(player, PersonalStorage.DEPOSIT_INDEX),
					"a non-administrator must not mutate the personal storage");
			helper.assertTrue(player.getMainHandItem().is(Items.STONE),
					"a refused mutation must leave the main hand untouched");

			grantAdmin(helper, player);
			helper.assertTrue(PersonalStorage.maxLevel() >= 2,
					"the upgrade test requires maxLevel >= 2");
			int before = PersonalStorage.size(player);
			int upgradeIndex = before - 1;
			long cost = PersonalStorage.upgradeCost();
			var profile = Profiles.get(player);
			long funded = cost > Long.MAX_VALUE - 5L ? Long.MAX_VALUE : cost + 5L;
			profile.credits = funded;

			helper.assertTrue(PersonalStorage.apply(player, upgradeIndex),
					"an administrator with enough credits must upgrade once");
			int step = PersonalStorage.slotsPerLevel();
			helper.assertTrue(PersonalStorage.size(player) == before + step,
					"one upgrade must add exactly one level of slots");
			helper.assertTrue(profile.credits == funded - cost,
					"upgrade must charge exactly one configured cost");

			if (cost > 0L) {
				profile.credits = cost - 1L;
				int currentSize = PersonalStorage.size(player);
				helper.assertFalse(PersonalStorage.apply(player, currentSize - 1),
						"insufficient credits must refuse the upgrade");
				helper.assertTrue(profile.credits == cost - 1L
								&& PersonalStorage.size(player) == currentSize,
						"a refused upgrade must not charge or add capacity");
			}

			if (PersonalStorage.maxLevel() >= 3) {
				profile.credits = cost;
				int currentSize = PersonalStorage.size(player);
				helper.assertTrue(PersonalStorage.apply(player, currentSize - 1),
						"a second funded upgrade must succeed below the configured cap");
				helper.assertTrue(profile.credits == 0L
								&& PersonalStorage.size(player) == currentSize + step,
						"the second upgrade must charge once and add one level of slots");
			}
			helper.succeed();
		} finally {
			release(helper, player);
		}
	}

	@GameTest(maxTicks = 60)
	public void fullInventoryRefusesWithdrawAndPlayersHaveSeparateStorage(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer other = helper.makeMockServerPlayerInLevel();
		try {
			grantAdmin(helper, player);
			grantAdmin(helper, other);
			resetInventory(player);
			resetInventory(other);
			player.setAttached(PersonalStorage.ATTACHMENT, new PersonalStorage());
			other.setAttached(PersonalStorage.ATTACHMENT, new PersonalStorage());
			player.setItemInHand(InteractionHand.MAIN_HAND, marked(3));
			helper.assertTrue(PersonalStorage.apply(player, PersonalStorage.DEPOSIT_INDEX),
					"the first administrator must deposit successfully");

			helper.assertTrue(PersonalStorage.label(other, 1).getString().contains("空"),
					"another player must not see the first player's stored stack");
			helper.assertFalse(PersonalStorage.apply(other, 1),
					"another player must not withdraw the first player's stack");

			for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
				player.getInventory().setItem(i, new ItemStack(Items.STONE, 1));
			}
			helper.assertFalse(PersonalStorage.apply(player, 1),
					"withdrawal must fail when every main-inventory slot is occupied");
			helper.assertTrue(find(player.getInventory(), Items.IRON_INGOT).isEmpty(),
					"a refused withdrawal must not create an inventory copy");
			helper.assertTrue(PersonalStorage.label(player, 1).getString().contains("G2 storage trophy"),
					"a refused withdrawal must leave the stored stack intact");

			player.getInventory().setItem(17, ItemStack.EMPTY);
			helper.assertTrue(PersonalStorage.apply(player, 1),
					"withdrawal must succeed once an inventory slot is free");
			helper.assertFalse(PersonalStorage.apply(player, 1),
					"a repeated withdrawal must not duplicate the stack");
			ItemStack withdrawn = find(player.getInventory(), Items.IRON_INGOT);
			helper.assertTrue(withdrawn.getCount() == 3 && RecycleAmount.of(withdrawn) == 77,
					"the withdrawn stack must keep its count and all components");
			helper.succeed();
		} finally {
			release(helper, other);
			release(helper, player);
		}
	}
}
