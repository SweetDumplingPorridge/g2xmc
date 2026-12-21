package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RecycleAmount;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;

public final class StorageCapacityGameTest {
	private static ServerPlayer joinPlayer(GameTestHelper helper, String name) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
				cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList()
				.placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		resetInventory(player);
		player.setAttached(PersonalStorage.ATTACHMENT, new PersonalStorage());
		return player;
	}

	private static void setAdmin(GameTestHelper helper, ServerPlayer player, boolean admin) {
		var playerList = helper.getLevel().getServer().getPlayerList();
		if (admin) {
			playerList.op(player.nameAndId(),
					Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		} else {
			playerList.deop(player.nameAndId());
		}
		helper.assertTrue(player.permissions()
						.hasPermission(Permissions.COMMANDS_GAMEMASTER) == admin,
				"operator fixture permission state must be " + admin);
	}

	private static void resetInventory(ServerPlayer player) {
		player.getInventory().setSelectedSlot(0);
		player.getInventory().clearContent();
	}

	private static void release(GameTestHelper helper, ServerPlayer player) {
		if (player == null) {
			return;
		}
		var playerList = helper.getLevel().getServer().getPlayerList();
		try {
			playerList.deop(player.nameAndId());
		} finally {
			player.closeContainer();
			resetInventory(player);
			player.disconnect();
			playerList.remove(player);
		}
	}

	private static CompoundTag markerData() {
		CompoundTag custom = new CompoundTag();
		custom.putString("g2_storage_marker", "keep-me");
		return custom;
	}

	private static ItemStack marked(int count) {
		ItemStack stack = new ItemStack(Items.IRON_INGOT, count);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal("G2 storage trophy"));
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(markerData()));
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

	private static List<ItemStack> stacksOf(Inventory inventory, Item item) {
		List<ItemStack> found = new ArrayList<>();
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(item)) {
				found.add(stack);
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

	@GameTest(maxTicks = 60)
	public void depositReloadWithdrawPreservesAllComponentsAndRejectsReplay(GameTestHelper helper) {
		ServerPlayer player = joinPlayer(helper, "storage-components");
		try {
			setAdmin(helper, player, true);
			var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
			ItemStack original = marked(3);
			Tag expected = ItemStack.CODEC.encodeStart(ops, original).getOrThrow();
			player.setItemInHand(InteractionHand.MAIN_HAND, original);

			helper.assertTrue(PersonalStorage.apply(player, PersonalStorage.DEPOSIT_INDEX),
					"administrator must be able to deposit the main-hand stack");
			helper.assertTrue(player.getMainHandItem().isEmpty(),
					"deposit must remove the original main-hand stack");
			helper.assertTrue(soleStack(player.getInventory()).isEmpty(),
					"the deposited stack must not remain in the player inventory");
			helper.assertFalse(PersonalStorage.apply(player, PersonalStorage.DEPOSIT_INDEX),
					"an empty hand must not create a second copy");
			helper.assertTrue(PersonalStorage.label(player, 1).getString().contains("G2 storage trophy"),
					"the stored slot label must expose the preserved custom name");

			PersonalStorage saved = player.getAttached(PersonalStorage.ATTACHMENT);
			helper.assertTrue(saved != null, "the storage attachment must exist after deposit");
			Tag encoded = PersonalStorage.CODEC.encodeStart(ops, saved).getOrThrow();
			PersonalStorage reloaded = PersonalStorage.CODEC.parse(ops, encoded).getOrThrow();
			player.setAttached(PersonalStorage.ATTACHMENT, reloaded);
			helper.assertTrue(PersonalStorage.apply(player, 1),
					"the persisted stack must be withdrawable after attachment reload");
			helper.assertFalse(PersonalStorage.apply(player, 1),
					"a repeated withdrawal must not duplicate the stack");

			ItemStack withdrawn = soleStack(player.getInventory());
			helper.assertTrue(withdrawn != null && !withdrawn.isEmpty(),
					"withdrawal must place exactly one stack in the inventory");
			helper.assertTrue(withdrawn.getCount() == 3, "the full stack count must survive");
			helper.assertTrue(RecycleAmount.of(withdrawn) == 77, "the mod component must survive");
			helper.assertTrue(withdrawn.has(DataComponents.CUSTOM_DATA)
							&& markerData().equals(withdrawn.get(DataComponents.CUSTOM_DATA).copyTag()),
					"custom data components must survive deposit, codec reload and withdrawal");
			Tag actual = ItemStack.CODEC.encodeStart(ops, withdrawn).getOrThrow();
			helper.assertTrue(expected.equals(actual),
					"all item components must survive deposit, codec reload and withdrawal");
			helper.assertTrue(PersonalStorage.label(player, 1).getString().contains("空"),
					"the emptied storage slot must be reported empty");
			helper.succeed();
		} finally {
			release(helper, player);
		}
	}

	@GameTest(maxTicks = 60)
	public void fullInventoryRefusesWithdrawAndPlayersHaveSeparateStorage(GameTestHelper helper) {
		ServerPlayer player = joinPlayer(helper, "storage-full-inventory");
		ServerPlayer other = joinPlayer(helper, "storage-other-player");
		try {
			setAdmin(helper, player, true);
			setAdmin(helper, other, true);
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
			helper.assertTrue(stacksOf(player.getInventory(), Items.IRON_INGOT).size() == 1,
					"the withdrawn stack must be a single inventory stack");
			helper.succeed();
		} finally {
			release(helper, other);
			release(helper, player);
		}
	}

	@GameTest(maxTicks = 60)
	public void withdrawOnlyUsesEmptySlotsWithoutMergingOrSplitting(GameTestHelper helper) {
		ServerPlayer player = joinPlayer(helper, "storage-no-merge");
		try {
			setAdmin(helper, player, true);
			player.setItemInHand(InteractionHand.MAIN_HAND, marked(3));
			helper.assertTrue(PersonalStorage.apply(player, PersonalStorage.DEPOSIT_INDEX),
					"deposit must store the marked stack");

			resetInventory(player);
			for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
				if (i != 17) {
					player.getInventory().setItem(i, new ItemStack(Items.STONE, 1));
				}
			}
			player.getInventory().setItem(5, new ItemStack(Items.IRON_INGOT, 2));
			helper.assertTrue(PersonalStorage.apply(player, 1),
					"withdrawal must succeed when exactly one empty inventory slot exists");
			List<ItemStack> irons = stacksOf(player.getInventory(), Items.IRON_INGOT);
			helper.assertTrue(irons.size() == 2,
					"withdrawal must not merge the stored stack into an existing partial stack");
			long total = 0L;
			int markedCount = 0;
			for (ItemStack stack : irons) {
				total += stack.getCount();
				if (stack.has(DataComponents.CUSTOM_NAME)
						&& "G2 storage trophy".equals(stack.getHoverName().getString())) {
					markedCount++;
					helper.assertTrue(stack.getCount() == 3 && RecycleAmount.of(stack) == 77,
							"the withdrawn marked stack must keep its count and components");
				} else {
					helper.assertTrue(stack.getCount() == 2,
							"the existing partial stack must stay untouched");
				}
			}
			helper.assertTrue(total == 5L && markedCount == 1,
					"withdrawal must conserve the total iron count and create exactly one marked stack");
			helper.assertTrue(player.getInventory().getItem(17).has(DataComponents.CUSTOM_NAME)
							&& player.getInventory().getItem(5).getCount() == 2,
					"the marked stack must land in the empty slot, leaving the partial stack alone");
			helper.assertFalse(PersonalStorage.apply(player, 1),
					"replaying withdrawal must not duplicate the stored stack");
			helper.succeed();
		} finally {
			release(helper, player);
		}
	}

	@GameTest(maxTicks = 120)
	public void fullStorageRejectsDepositWithoutConsumingHandOrDuplicating(GameTestHelper helper) {
		ServerPlayer player = joinPlayer(helper, "storage-full-capacity");
		try {
			setAdmin(helper, player, true);
			int capacity = PersonalStorage.size(player) - 2;
			helper.assertTrue(capacity == PersonalStorage.slotsPerLevel()
							&& capacity > 0 && capacity <= 1000,
					"a level-one storage must expose one configured level of slots, got " + capacity);
			for (int slot = 0; slot < capacity; slot++) {
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT, 1));
				helper.assertTrue(PersonalStorage.apply(player, PersonalStorage.DEPOSIT_INDEX),
						"deposit " + slot + " must fill the next empty storage slot");
			}
			helper.assertFalse(PersonalStorage.label(player, capacity).getString().contains("空"),
					"the last storage slot must no longer be reported empty");

			var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
			ItemStack refused = marked(3);
			Tag expected = ItemStack.CODEC.encodeStart(ops, refused).getOrThrow();
			player.setItemInHand(InteractionHand.MAIN_HAND, refused);
			helper.assertFalse(PersonalStorage.apply(player, PersonalStorage.DEPOSIT_INDEX),
					"a full storage must refuse the deposit");
			helper.assertTrue(ItemStack.CODEC.encodeStart(ops, player.getMainHandItem())
							.getOrThrow().equals(expected),
					"a refused deposit must leave the main-hand stack untouched");
			helper.assertTrue(stacksOf(player.getInventory(), Items.IRON_INGOT).size() == 1,
					"a refused deposit must not create an inventory copy");

			PersonalStorage saved = player.getAttached(PersonalStorage.ATTACHMENT);
			Tag encoded = PersonalStorage.CODEC.encodeStart(ops, saved).getOrThrow();
			PersonalStorage reloaded = PersonalStorage.CODEC.parse(ops, encoded).getOrThrow();
			player.setAttached(PersonalStorage.ATTACHMENT, reloaded);
			helper.assertFalse(PersonalStorage.apply(player, PersonalStorage.DEPOSIT_INDEX),
					"a reloaded full storage must still refuse the deposit");
			helper.assertTrue(ItemStack.CODEC.encodeStart(ops, player.getMainHandItem())
							.getOrThrow().equals(expected),
					"the reloaded refusal must keep the main-hand stack untouched");

			resetInventory(player);
			helper.assertTrue(PersonalStorage.apply(player, 1),
					"the persisted full storage must remain withdrawable");
			helper.assertTrue(find(player.getInventory(), Items.GOLD_INGOT).getCount() == 1,
					"withdrawal after reload must return exactly one stored item");
			helper.assertFalse(PersonalStorage.apply(player, 1),
					"a repeated withdrawal must not duplicate the stored item");
			helper.succeed();
		} finally {
			release(helper, player);
		}
	}

	@GameTest(maxTicks = 60)
	public void upgradeIsAdminOnlyChargesOnceAndRespectsCap(GameTestHelper helper) {
		ServerPlayer player = joinPlayer(helper, "storage-upgrade");
		try {
			setAdmin(helper, player, false);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 1));
			long cost = PersonalStorage.upgradeCost();
			var profile = Profiles.get(player);
			long startingCredits = cost > Long.MAX_VALUE - 5L ? Long.MAX_VALUE : cost + 5L;
			profile.credits = startingCredits;
			int upgradeIndex = PersonalStorage.size(player) - 1;

			helper.assertFalse(PersonalStorage.apply(player, PersonalStorage.DEPOSIT_INDEX),
					"a non-administrator must not mutate the personal storage");
			helper.assertFalse(PersonalStorage.apply(player, upgradeIndex),
					"a non-administrator must not upgrade the personal storage");
			helper.assertTrue(player.getMainHandItem().is(Items.STONE)
							&& profile.credits == startingCredits,
					"a refused mutation must leave the main hand and credits untouched");

			setAdmin(helper, player, true);
			helper.assertTrue(PersonalStorage.maxLevel() >= 2,
					"the upgrade test requires maxLevel >= 2");
			int before = PersonalStorage.size(player);
			int step = PersonalStorage.slotsPerLevel();

			helper.assertTrue(PersonalStorage.apply(player, before - 1),
					"an administrator with enough credits must upgrade once");
			helper.assertTrue(PersonalStorage.size(player) == before + step,
					"one upgrade must add exactly one level of slots");
			helper.assertTrue(profile.credits == startingCredits - cost,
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

			int level = 2;
			if (PersonalStorage.maxLevel() >= 3) {
				profile.credits = cost;
				int currentSize = PersonalStorage.size(player);
				helper.assertTrue(PersonalStorage.apply(player, currentSize - 1),
						"a second funded upgrade must succeed below the configured cap");
				helper.assertTrue(profile.credits == 0L
								&& PersonalStorage.size(player) == currentSize + step,
						"the second upgrade must charge once and add one level of slots");
				level = 3;
			}

			if (PersonalStorage.maxLevel() <= 8) {
				while (level < PersonalStorage.maxLevel()) {
					profile.credits = cost;
					int currentSize = PersonalStorage.size(player);
					helper.assertTrue(PersonalStorage.apply(player, currentSize - 1),
							"funded upgrade must succeed below the configured cap at level " + level);
					helper.assertTrue(profile.credits == 0L
									&& PersonalStorage.size(player) == currentSize + step,
							"each upgrade must charge once and add one level of slots");
					level++;
				}
				long capCredits = cost > Long.MAX_VALUE - 7L ? Long.MAX_VALUE : cost + 7L;
				profile.credits = capCredits;
				int capSize = PersonalStorage.size(player);
				helper.assertFalse(PersonalStorage.apply(player, capSize - 1),
						"an upgrade at the configured max level must be refused");
				helper.assertTrue(profile.credits == capCredits
								&& PersonalStorage.size(player) == capSize,
						"a capped upgrade must not charge or add capacity");
				helper.assertTrue(PersonalStorage.label(player, capSize - 1).getString().contains("满级"),
						"the max-level entry must report the configured cap");
			}
			helper.succeed();
		} finally {
			release(helper, player);
		}
	}
}
