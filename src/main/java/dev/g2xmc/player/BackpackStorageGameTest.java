package dev.g2xmc.player;

import dev.g2xmc.combat.WeaponSlots;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

public final class BackpackStorageGameTest {
	private static ServerPlayer fresh(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.setAttached(BackpackStorage.ATTACHMENT, BackpackStorage.empty());
		return player;
	}

	@GameTest(maxTicks = 40)
	public void capacityUsesPositiveWholeChannel49(GameTestHelper helper) {
		helper.assertTrue(BackpackStorage.capacityForRaw(-5.0) == 0,
				"negative channel 49 must grant no slots");
		helper.assertTrue(BackpackStorage.capacityForRaw(0.0) == 0,
				"zero channel 49 must grant no slots");
		helper.assertTrue(BackpackStorage.capacityForRaw(0.9) == 0,
				"fractional channel 49 below one must grant no slot");
		helper.assertTrue(BackpackStorage.capacityForRaw(1.9) == 1,
				"channel 49 must use the whole positive value");
		helper.assertTrue(BackpackStorage.capacityForRaw(999.0) == BackpackStorage.MAX_SLOTS,
				"capacity must be bounded by the storage safety ceiling");

		ServerPlayer player = fresh(helper);
		helper.assertTrue(BackpackStorage.capacity(player) == 0,
				"a player with no worn channel-49 gear must have zero capacity");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void shrinkKeepsOverflowWithdrawOnly(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		Inventory inventory = player.getInventory();
		inventory.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
		inventory.setItem(1, new ItemStack(Items.DIRT, 64));

		BackpackStorage.Transfer first = BackpackStorage.empty().deposit(inventory, 2, 0);
		helper.assertTrue(first.outcome() == BackpackStorage.Outcome.STORED
						&& first.moved() == 64 && first.storage() != null,
				"the first stack must fill backpack slot zero");
		BackpackStorage two = first.storage();

		BackpackStorage.Transfer second = two.deposit(inventory, 2, 1);
		helper.assertTrue(second.outcome() == BackpackStorage.Outcome.STORED
						&& second.moved() == 64 && second.storage() != null,
				"the second stack must fill backpack slot one");
		two = second.storage();

		inventory.setItem(2, new ItemStack(Items.STONE, 5));
		BackpackStorage.Transfer noCapacity = two.deposit(inventory, 0, 2);
		helper.assertTrue(noCapacity.outcome() == BackpackStorage.Outcome.NO_CAPACITY
						&& noCapacity.moved() == 0 && noCapacity.storage() == null,
				"zero capacity must refuse every deposit");

		BackpackStorage.Transfer blocked = two.deposit(inventory, 1, 2);
		helper.assertTrue(blocked.outcome() == BackpackStorage.Outcome.NO_ROOM
						&& blocked.moved() == 0 && blocked.storage() == null,
				"a shrunk backpack must not deposit into the overflow slot");
		helper.assertTrue(inventory.getItem(2).getCount() == 5,
				"a refused deposit must leave the source stack untouched");

		inventory.clearContent();
		BackpackStorage.Transfer overflow = two.withdraw(inventory, 1);
		helper.assertTrue(overflow.outcome() == BackpackStorage.Outcome.WITHDRAWN
						&& overflow.moved() == 64 && overflow.storage() != null,
				"an overflow slot must remain withdrawable");
		helper.assertTrue(overflow.storage().stack(1).isEmpty(),
				"withdrawing an overflow slot must clear only that slot");

		int dirt = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.getItem() == Items.DIRT) {
				dirt += stack.getCount();
			}
		}
		helper.assertTrue(dirt == 64, "the full overflow stack must reach the inventory");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void codecKeepsNameEnchantmentAndCount(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);

		ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
		sword.set(DataComponents.CUSTOM_NAME, Component.literal("channel49-sword"));
		sword.enchant(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				.getOrThrow(Enchantments.SHARPNESS), 3);
		helper.assertTrue(sword.has(DataComponents.CUSTOM_NAME),
				"precondition: the fixture sword must be named");
		helper.assertTrue(sword.has(DataComponents.ENCHANTMENTS),
				"precondition: the fixture sword must be enchanted");
		ItemStack expectedSword = sword.copy();

		ItemStack pile = new ItemStack(Items.COBBLESTONE, 17);
		pile.set(DataComponents.CUSTOM_NAME, Component.literal("channel49-pile"));
		ItemStack expectedPile = pile.copy();

		Inventory inventory = player.getInventory();
		inventory.setItem(0, sword);
		inventory.setItem(1, pile);
		BackpackStorage.Transfer first = BackpackStorage.empty().deposit(inventory, 2, 0);
		BackpackStorage.Transfer second = first.storage().deposit(inventory, 2, 1);
		BackpackStorage storage = second.storage();

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = BackpackStorage.CODEC.encodeStart(ops, storage).getOrThrow();
		BackpackStorage loaded = BackpackStorage.CODEC.parse(ops, saved).getOrThrow();

		helper.assertTrue(ItemStack.matches(loaded.stack(0), expectedSword),
				"custom name, enchantment and count must survive codec persistence");
		helper.assertTrue(loaded.stack(0).getCount() == 1,
				"the persisted sword count must stay one");
		helper.assertTrue(ItemStack.matches(loaded.stack(1), expectedPile),
				"the persisted pile name and count must survive codec persistence");
		helper.assertTrue(loaded.stack(1).getCount() == 17,
				"the persisted pile count must stay seventeen");
		helper.assertTrue(loaded.stack(2).isEmpty(),
				"empty slots must decode as empty");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void combatLocksBothDirectionsAndVanillaSlotsStayUnchanged(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		Inventory inventory = player.getInventory();

		inventory.setItem(0, new ItemStack(Items.DIRT, 4));
		BackpackStorage.Transfer prepared = BackpackStorage.empty().deposit(inventory, 1, 0);
		helper.assertTrue(prepared.storage() != null,
				"precondition: one dirt stack must be stored before combat");
		player.setAttached(BackpackStorage.ATTACHMENT, prepared.storage());

		inventory.setItem(0, new ItemStack(Items.STONE, 8));
		int sizeBefore = inventory.getContainerSize();

		WeaponSlots.setCombat(player, true);
		try {
			BackpackStorage.MoveResult stored = BackpackStorage.store(player, 0);
			helper.assertTrue(stored.outcome() == BackpackStorage.Outcome.LOCKED_IN_COMBAT
							&& stored.moved() == 0,
					"combat must refuse storing from the vanilla inventory");
			helper.assertTrue(inventory.getItem(0).getCount() == 8,
					"a refused combat store must not touch the source");

			BackpackStorage.MoveResult taken = BackpackStorage.take(player, 0);
			helper.assertTrue(taken.outcome() == BackpackStorage.Outcome.LOCKED_IN_COMBAT
							&& taken.moved() == 0,
					"combat must refuse withdrawing the extra backpack");
			helper.assertTrue(BackpackStorage.of(player).stack(0).getCount() == 4,
					"a refused combat withdrawal must leave the stored stack intact");
		} finally {
			WeaponSlots.setCombat(player, false);
		}

		BackpackStorage.MoveResult afterCombat = BackpackStorage.take(player, 0);
		helper.assertTrue(afterCombat.outcome() == BackpackStorage.Outcome.WITHDRAWN
						&& afterCombat.moved() == 4,
				"outside combat the overflow stack must be withdrawable even with zero capacity");

		helper.assertTrue(inventory.getContainerSize() == sizeBefore,
				"the extra backpack must not change the vanilla inventory size");
		helper.assertTrue(Inventory.INVENTORY_SIZE == 36
				&& sizeBefore == Inventory.INVENTORY_SIZE + Inventory.EQUIPMENT_SLOT_MAPPING.size(),
				"the vanilla inventory must remain its original 36 slots");
		helper.assertTrue(inventory.getItem(0).getCount() == 8,
				"withdrawing the extra backpack must not consume the stone stack");
		helper.succeed();
	}
}
