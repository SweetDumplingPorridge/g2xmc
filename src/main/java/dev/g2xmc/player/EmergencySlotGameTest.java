package dev.g2xmc.player;

import java.util.List;
import java.util.Optional;

import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.gamerules.GameRules;

public final class EmergencySlotGameTest {
	private static ServerPlayer fresh(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.setAttached(EmergencySlot.ATTACHMENT, EmergencySlot.State.empty());
		return player;
	}

	private static ItemStack bandage(int count, String name) {
		ItemStack stack = new ItemStack(G2Items.catalogueItem(EmergencySlot.BANDAGE_GLOBAL_ID), count);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		return stack;
	}

	private static ItemStack potion(Holder<Potion> potion) {
		return PotionContents.createItemStack(Items.POTION, potion);
	}

	private static ItemStack customEffectsPotion() {
		ItemStack stack = new ItemStack(Items.POTION);
		stack.set(DataComponents.POTION_CONTENTS, new PotionContents(
				Optional.of(Potions.HEALING), Optional.empty(),
				List.of(new MobEffectInstance(MobEffects.REGENERATION, 40, 0)),
				Optional.empty()));
		return stack;
	}

	private static int countDrops(ServerLevel level, ServerPlayer near, ItemStack expected) {
		return level.getEntitiesOfClass(ItemEntity.class, near.getBoundingBox().inflate(8.0),
				entity -> ItemStack.matches(entity.getItem(), expected)).size();
	}

	@GameTest(maxTicks = 40)
	public void eligibleAcceptsOnlyBandageAndFivePlainPotions(GameTestHelper helper) {
		ItemStack bandage = bandage(3, "eligible-bandage");
		helper.assertTrue(EmergencySlot.eligible(bandage), "use_0667 must be eligible");

		helper.assertTrue(EmergencySlot.eligible(potion(Potions.HEALING)), "healing must be eligible");
		helper.assertTrue(EmergencySlot.eligible(potion(Potions.STRONG_HEALING)), "strong healing must be eligible");
		helper.assertTrue(EmergencySlot.eligible(potion(Potions.REGENERATION)), "regeneration must be eligible");
		helper.assertTrue(EmergencySlot.eligible(potion(Potions.LONG_REGENERATION)), "long regeneration must be eligible");
		helper.assertTrue(EmergencySlot.eligible(potion(Potions.STRONG_REGENERATION)), "strong regeneration must be eligible");

		ItemStack renamed = potion(Potions.HEALING);
		renamed.set(DataComponents.CUSTOM_NAME, Component.literal("still healing"));
		helper.assertTrue(EmergencySlot.eligible(renamed),
				"a custom display name must not change component eligibility");

		helper.assertFalse(EmergencySlot.eligible(potion(Potions.WATER)), "water bottle must be rejected");
		helper.assertFalse(EmergencySlot.eligible(potion(Potions.AWKWARD)), "awkward potion must be rejected");
		helper.assertFalse(EmergencySlot.eligible(potion(Potions.SWIFTNESS)), "unrelated potion must be rejected");
		helper.assertFalse(EmergencySlot.eligible(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HEALING)),
				"splash potion must be rejected");
		helper.assertFalse(EmergencySlot.eligible(PotionContents.createItemStack(Items.LINGERING_POTION, Potions.HEALING)),
				"lingering potion must be rejected");
		helper.assertFalse(EmergencySlot.eligible(customEffectsPotion()),
				"a potion with custom effects must be rejected");
		helper.assertFalse(EmergencySlot.eligible(new ItemStack(Items.APPLE)), "ordinary food must be rejected");
		helper.assertFalse(EmergencySlot.eligible(null), "null must be rejected");
		helper.assertFalse(EmergencySlot.eligible(ItemStack.EMPTY), "empty stack must be rejected");

		Item misc1102 = G2Items.catalogueItem(1102);
		helper.assertTrue(misc1102 != null, "precondition: misc_1102 must be registered");
		helper.assertFalse(EmergencySlot.eligible(new ItemStack(misc1102)),
				"misc_1102 is misc, not the bandage whitelist");

		ItemStack custom = potion(Potions.HEALING);
		custom.set(DataComponents.CONSUMABLE, dev.g2xmc.loot.BandageItem.consumable());
		helper.assertFalse(EmergencySlot.eligible(custom), "extra custom effects via consumable rejected");

		ItemStack overstacked = new ItemStack(G2Items.catalogueItem(EmergencySlot.BANDAGE_GLOBAL_ID), 64);
		overstacked.setCount(65);
		helper.assertFalse(EmergencySlot.eligible(overstacked), "count above max stack size must be rejected");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void swapMovesWholeStacksAndKeepsComponents(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		Inventory inventory = player.getInventory();
		ItemStack first = bandage(5, "swap-first");
		inventory.setItem(0, first);
		long start = EmergencySlot.version(player);
		helper.assertTrue(EmergencySlot.swap(player, 0),
				"an eligible inventory stack must enter an empty slot");
		helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), first),
				"the whole source stack and its components must move into the slot");
		helper.assertTrue(inventory.getItem(0).isEmpty(), "the source inventory slot must be cleared");
		helper.assertTrue(EmergencySlot.version(player) == start + 1L, "a successful swap bumps the version");

		ItemStack read = EmergencySlot.get(player);
		read.setCount(1);
		helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), first),
				"mutating the returned copy must not change the stored stack");

		ItemStack second = potion(Potions.HEALING);
		second.set(DataComponents.CUSTOM_NAME, Component.literal("swap-second"));
		inventory.setItem(35, second);
		long beforeSecond = EmergencySlot.version(player);
		helper.assertTrue(EmergencySlot.swap(player, 35), "two eligible stacks must swap");
		helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), second),
				"the inventory stack must replace the slot stack with all components");
		helper.assertTrue(ItemStack.matches(inventory.getItem(35), first),
				"the old slot stack must land in the inventory slot with all components");
		helper.assertTrue(EmergencySlot.version(player) == beforeSecond + 1L, "swap bumps once");

		inventory.setItem(9, new ItemStack(Items.STONE, 3));
		long guarded = EmergencySlot.version(player);
		helper.assertFalse(EmergencySlot.swap(player, 9), "a non-eligible inventory stack must be refused");
		helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), second), "a refused swap keeps the slot");
		helper.assertTrue(inventory.getItem(9).getCount() == 3, "a refused swap keeps the inventory stack");
		helper.assertTrue(EmergencySlot.version(player) == guarded, "a refused swap must not bump the version");

		helper.assertFalse(EmergencySlot.swap(player, -1), "negative inventory index must be refused");
		helper.assertFalse(EmergencySlot.swap(player, Inventory.INVENTORY_SIZE),
				"equipment/offhand indexes must be outside the swap range");
		helper.assertFalse(EmergencySlot.swap(null, 0), "null player must be refused");

		inventory.setItem(1, ItemStack.EMPTY);
		helper.assertTrue(EmergencySlot.swap(player, 1), "an empty inventory slot must take the slot stack back");
		helper.assertTrue(EmergencySlot.get(player).isEmpty(), "taking back must empty the slot");
		helper.assertTrue(ItemStack.matches(inventory.getItem(1), second),
				"taking back must preserve the stack and components");

		long empty = EmergencySlot.version(player);
		helper.assertFalse(EmergencySlot.swap(player, 2), "empty-to-empty swap must not count as a write");
		helper.assertTrue(EmergencySlot.version(player) == empty, "empty-to-empty swap must not bump the version");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void refillTakesFirstEligibleWholeStackFromZeroToThirtyFive(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		Inventory inventory = player.getInventory();
		inventory.setItem(0, new ItemStack(Items.STONE, 2));
		ItemStack atEight = bandage(4, "refill-slot-8");
		ItemStack atNine = bandage(3, "refill-slot-9");
		ItemStack atTen = potion(Potions.REGENERATION);
		inventory.setItem(8, atEight);
		inventory.setItem(9, atNine);
		inventory.setItem(10, atTen);
		inventory.setItem(35, bandage(2, "refill-slot-35"));

		long start = EmergencySlot.version(player);
		helper.assertTrue(EmergencySlot.refill(player), "the first eligible stack must refill an empty slot");
		helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), atEight),
				"refill must move the whole first stack and preserve components");
		helper.assertTrue(inventory.getItem(8).isEmpty(), "the chosen source slot must be cleared");
		helper.assertTrue(ItemStack.matches(inventory.getItem(9), atNine),
				"a same-id stack with different components must stay untouched");
		helper.assertTrue(EmergencySlot.version(player) == start + 1L, "refill bumps the version once");

		long filled = EmergencySlot.version(player);
		helper.assertFalse(EmergencySlot.refill(player), "a non-empty slot must not refill");
		helper.assertTrue(EmergencySlot.version(player) == filled, "a refused refill must not bump the version");

		inventory.setItem(11, ItemStack.EMPTY);
		helper.assertTrue(EmergencySlot.swap(player, 11), "precondition: move the refilled stack past the scan cursor");
		helper.assertTrue(EmergencySlot.refill(player), "the next eligible stack must refill");
		helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), atNine),
				"refill must preserve the next same-id stack's different components");
		helper.assertTrue(EmergencySlot.version(player) == filled + 2L,
				"swap plus refill advance the version twice");
		helper.assertTrue(inventory.getItem(9).isEmpty(), "the second chosen source must be cleared");

		inventory.setItem(12, ItemStack.EMPTY);
		helper.assertTrue(EmergencySlot.swap(player, 12), "precondition: move the second stack past slot ten");
		helper.assertTrue(EmergencySlot.refill(player), "the potion must be the next eligible stack");
		helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), atTen),
				"refill must move a cross-category potion stack");

		ServerPlayer slotZero = fresh(helper);
		ItemStack zero = bandage(6, "refill-slot-0");
		slotZero.getInventory().setItem(0, zero);
		helper.assertTrue(EmergencySlot.refill(slotZero), "slot 0 must be part of the refill scan");
		helper.assertTrue(ItemStack.matches(EmergencySlot.get(slotZero), zero), "slot 0 stack must be moved whole");

		ServerPlayer slotLast = fresh(helper);
		ItemStack last = potion(Potions.HEALING);
		slotLast.getInventory().setItem(35, last);
		helper.assertTrue(EmergencySlot.refill(slotLast), "slot 35 must be the final refill source");
		helper.assertTrue(ItemStack.matches(EmergencySlot.get(slotLast), last), "slot 35 stack must be moved whole");

		ServerPlayer none = fresh(helper);
		none.getInventory().setItem(0, new ItemStack(Items.STONE, 1));
		helper.assertFalse(EmergencySlot.refill(none), "no eligible stack means no refill");
		helper.assertFalse(EmergencySlot.refill(null), "null player must be refused");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void replaceChecksExpectedStackAndVersionCatchesRoundTrips(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		Inventory inventory = player.getInventory();
		ItemStack original = bandage(3, "replace-original");
		inventory.setItem(0, original);
		helper.assertTrue(EmergencySlot.swap(player, 0), "precondition");
		long version = EmergencySlot.version(player);
		ItemStack expected = EmergencySlot.get(player);

		ItemStack wrongCount = expected.copy();
		wrongCount.setCount(2);
		helper.assertFalse(EmergencySlot.replace(player, wrongCount, bandage(1, "unused")),
				"expected count mismatch must be refused");
		ItemStack wrongName = expected.copy();
		wrongName.set(DataComponents.CUSTOM_NAME, Component.literal("replace-other"));
		helper.assertFalse(EmergencySlot.replace(player, wrongName, bandage(1, "unused")),
				"expected component mismatch must be refused");
		helper.assertFalse(EmergencySlot.replace(player, expected, new ItemStack(Items.STONE, 1)),
				"a non-eligible replacement must be refused");
		helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), original), "failed replace keeps the slot");
		helper.assertTrue(EmergencySlot.version(player) == version, "failed replace must not bump the version");

		ItemStack consumedOne = expected.copy();
		consumedOne.setCount(2);
		helper.assertTrue(EmergencySlot.replace(player, expected, consumedOne),
				"a matching replacement must be applied");
		helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), consumedOne),
				"replace must store the exact new value");
		helper.assertTrue(EmergencySlot.version(player) == version + 1L, "changed replace bumps the version");
		long afterReplace = EmergencySlot.version(player);

		helper.assertFalse(EmergencySlot.replace(player, expected, ItemStack.EMPTY),
				"a stale expected snapshot must not overwrite the new value");
		helper.assertTrue(EmergencySlot.version(player) == afterReplace, "stale replace must not bump");

		ItemStack current = EmergencySlot.get(player);
		helper.assertTrue(EmergencySlot.replace(player, current, ItemStack.EMPTY),
				"empty next must be an allowed transition");
		helper.assertTrue(EmergencySlot.get(player).isEmpty(), "replace with empty must clear the slot");
		long emptyVersion = EmergencySlot.version(player);
		helper.assertTrue(EmergencySlot.replace(player, ItemStack.EMPTY, ItemStack.EMPTY),
				"empty-to-empty compare-and-set matches without a state change");
		helper.assertTrue(EmergencySlot.version(player) == emptyVersion,
				"empty-to-empty must not bump the version");

		helper.assertFalse(EmergencySlot.replace(null, ItemStack.EMPTY, ItemStack.EMPTY), "null player");
		helper.assertFalse(EmergencySlot.replace(player, null, ItemStack.EMPTY), "null expected");
		helper.assertFalse(EmergencySlot.replace(player, ItemStack.EMPTY, null), "null next");

		ItemStack aba = bandage(2, "replace-aba");
		inventory.setItem(4, aba);
		helper.assertTrue(EmergencySlot.swap(player, 4), "precondition: slot gets aba stack");
		long capturedVersion = EmergencySlot.version(player);
		ItemStack captured = EmergencySlot.get(player);
		inventory.setItem(5, ItemStack.EMPTY);
		helper.assertTrue(EmergencySlot.swap(player, 5), "write one: slot to inventory");
		helper.assertTrue(EmergencySlot.swap(player, 5), "write two: inventory back to slot");
		helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), captured),
				"write-then-revert leaves the same value");
		helper.assertTrue(EmergencySlot.version(player) != capturedVersion,
				"the monotonic version must still expose the two writes");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void codecPersistsExactStackAndVersion(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		ItemStack potion = potion(Potions.LONG_REGENERATION);
		potion.set(DataComponents.CUSTOM_NAME, Component.literal("codec-potion"));
		player.getInventory().setItem(0, potion);
		helper.assertTrue(EmergencySlot.swap(player, 0), "precondition");
		helper.assertTrue(EmergencySlot.version(player) == 1L, "first write starts at version one");
		EmergencySlot.State stored = player.getAttached(EmergencySlot.ATTACHMENT);
		helper.assertTrue(stored != null, "precondition: attachment must be present");

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = EmergencySlot.CODEC.encodeStart(ops, stored).getOrThrow();
		EmergencySlot.State loaded = EmergencySlot.CODEC.parse(ops, saved).getOrThrow();
		player.setAttached(EmergencySlot.ATTACHMENT, loaded);

		helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), potion),
				"potions, custom names and counts must survive codec persistence");
		helper.assertTrue(EmergencySlot.version(player) == 1L,
				"the write version must survive codec persistence");
		helper.assertTrue(EmergencySlot.get(null).isEmpty(), "null player reads empty");
		helper.assertTrue(EmergencySlot.version(null) == 0L, "null player has version zero");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void deathUsesVanillaDropAndKeepInventoryRules(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		var rules = level.getGameRules();
		boolean previous = rules.get(GameRules.KEEP_INVENTORY);
		try {
			rules.set(GameRules.KEEP_INVENTORY, false, level.getServer());
			ServerPlayer dying = fresh(helper);
			ItemStack doomed = bandage(2, "death-drop");
			dying.getInventory().setItem(0, doomed);
			helper.assertTrue(EmergencySlot.swap(dying, 0), "precondition: stack in slot");
			var existingDrops = level.getEntitiesOfClass(ItemEntity.class, dying.getBoundingBox().inflate(8.0));
			int beforeDrop = countDrops(level, dying, doomed);
			EmergencySlot.onDeath(dying);
			helper.assertTrue(EmergencySlot.get(dying).isEmpty(),
					"death without keepInventory must clear the emergency slot");
			int afterDrop = countDrops(level, dying, doomed);
			helper.assertTrue(afterDrop == beforeDrop + 1,
					"death without keepInventory must drop exactly one real stack, before=" + beforeDrop
							+ " after=" + afterDrop);
			EmergencySlot.onDeath(dying);
			helper.assertTrue(countDrops(level, dying, doomed) == afterDrop,
					"a repeated death hook must not duplicate the drop");
			level.getEntitiesOfClass(ItemEntity.class, dying.getBoundingBox().inflate(8.0),
					entity -> !existingDrops.contains(entity) && ItemStack.matches(entity.getItem(), doomed))
					.forEach(ItemEntity::discard);

			rules.set(GameRules.KEEP_INVENTORY, true, level.getServer());
			ServerPlayer keeping = fresh(helper);
			ItemStack kept = potion(Potions.STRONG_HEALING);
			kept.set(DataComponents.CUSTOM_NAME, Component.literal("death-keep"));
			keeping.getInventory().setItem(0, kept);
			helper.assertTrue(EmergencySlot.swap(keeping, 0), "precondition: kept stack in slot");
			long keptVersion = EmergencySlot.version(keeping);
			EmergencySlot.onDeath(keeping);
			helper.assertTrue(ItemStack.matches(EmergencySlot.get(keeping), kept),
					"keepInventory must leave the stack intact on the dying player");
			helper.assertTrue(countDrops(level, keeping, kept) == 0,
					"keepInventory must not drop the emergency stack");
			ServerPlayer respawned = helper.makeMockServerPlayerInLevel();
			respawned.getInventory().clearContent();
			EmergencySlot.onRespawn(keeping, respawned, false);
			helper.assertTrue(ItemStack.matches(EmergencySlot.get(respawned), kept),
					"respawn with keepInventory must receive the exact stack");
			helper.assertTrue(EmergencySlot.version(respawned) == keptVersion + 1L,
					"the respawn transfer bumps the version");
			helper.assertTrue(EmergencySlot.get(keeping).isEmpty(),
					"the dying player must be cleared so no copy remains");

			rules.set(GameRules.KEEP_INVENTORY, false, level.getServer());
			ServerPlayer replacement = helper.makeMockServerPlayerInLevel();
			replacement.getInventory().clearContent();
			EmergencySlot.onRespawn(respawned, replacement, true);
			helper.assertTrue(ItemStack.matches(EmergencySlot.get(replacement), kept),
					"an alive data-preserving replacement must receive the stack");
			helper.assertTrue(EmergencySlot.get(respawned).isEmpty(),
					"the replaced player must be cleared");
		} finally {
			rules.set(GameRules.KEEP_INVENTORY, previous, level.getServer());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void cursorAndShiftPreserveStacksEvenWhenFull(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		int cursor = dev.g2xmc.net.InventoryEmergencySlotPayload.CURSOR;
		int quick = dev.g2xmc.net.InventoryEmergencySlotPayload.QUICK_MOVE;
		ItemStack source = bandage(4, "cursor");
		player.inventoryMenu.setCarried(source.copy());
		helper.assertTrue(InventoryEmergencySlotServer.exchange(player, cursor), "cursor deposit");
		helper.assertTrue(player.inventoryMenu.getCarried().isEmpty(), "deposit clears cursor");
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
		}
		helper.assertFalse(InventoryEmergencySlotServer.exchange(player, quick), "no free slot");
		helper.assertTrue(ItemStack.matches(source, EmergencySlot.get(player)), "full keeps stack");
		helper.assertTrue(InventoryEmergencySlotServer.exchange(player, cursor), "take to cursor");
		helper.assertTrue(ItemStack.matches(source, player.inventoryMenu.getCarried()), "full cursor take");
		helper.assertTrue(InventoryEmergencySlotServer.exchange(player, cursor), "put back");
		player.getInventory().setItem(35, ItemStack.EMPTY);
		helper.assertTrue(InventoryEmergencySlotServer.exchange(player, quick), "shift take");
		helper.assertTrue(ItemStack.matches(source, player.getInventory().getItem(35)), "all components");
		helper.assertTrue(EmergencySlot.get(player).isEmpty(), "manual removal never refills");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void dragTargetsUseOnlyRealInventoryAndAnEmptyCursor(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		for (int index : new int[] {0, 8, 9, 35}) {
			ItemStack original = bandage(3, "slot-" + index);
			player.getInventory().setItem(index, original.copy());
			helper.assertTrue(new dev.g2xmc.net.InventoryEmergencySlotPayload(index, 0).valid(), "valid index");
			helper.assertTrue(InventoryEmergencySlotServer.exchange(player, index), "drag in");
			player.inventoryMenu.setCarried(bandage(1, "busy"));
			helper.assertFalse(InventoryEmergencySlotServer.exchange(player, index), "occupied cursor");
			player.inventoryMenu.setCarried(ItemStack.EMPTY);
			player.getInventory().setItem(index, new ItemStack(Items.STONE));
			helper.assertFalse(InventoryEmergencySlotServer.exchange(player, index), "reject stone");
			helper.assertTrue(player.getInventory().getItem(index).is(Items.STONE)
					&& ItemStack.matches(original, EmergencySlot.get(player)), "no partial exchange");
			player.getInventory().setItem(index, ItemStack.EMPTY);
			helper.assertTrue(InventoryEmergencySlotServer.exchange(player, index), "drag out");
			helper.assertTrue(ItemStack.matches(original, player.getInventory().getItem(index)), "keep components");
		}
		for (int index : new int[] {-4, 36, 40, Integer.MAX_VALUE}) {
			helper.assertFalse(new dev.g2xmc.net.InventoryEmergencySlotPayload(index, 0).valid(), "invalid index");
		}
		helper.succeed();
	}
}
