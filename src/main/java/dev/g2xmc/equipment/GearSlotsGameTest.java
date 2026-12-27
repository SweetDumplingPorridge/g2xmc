package dev.g2xmc.equipment;

import java.util.List;

import dev.g2xmc.G2xmc;
import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class GearSlotsGameTest {
	private static final int[] SLOT_ITEMS = { 1, 53, 468, 422, 598, 168, 112, 296 };
	private static final String[] SLOT_KINDS = {
			"NewEnumerator0", "NewEnumerator3", "NewEnumerator11",
			"NewEnumerator10", "NewEnumerator13", "NewEnumerator4", "NewEnumerator5", "NewEnumerator8"
	};

	private static ItemStack real(GameTestHelper helper, int globalId) {
		Item item = G2Items.catalogueItem(globalId);
		helper.assertTrue(item != null, "catalogue item " + globalId + " must be registered");
		return new ItemStack(item);
	}

	private static void reset(ServerPlayer player) {
		if (player != null) {
			player.setAttached(GearSlots.ATTACHMENT, GearSlots.empty());
		}
	}

	@GameTest(maxTicks = 40)
	public void allFormalSetsCanWearTheirHighestTier(GameTestHelper helper) {
		var seen = new java.util.HashMap<Integer, java.util.Set<String>>();
		var kinds = new java.util.HashMap<Integer, java.util.Set<String>>();
		int colours = 0;
		int jackets = 0;
		var members = new java.util.TreeMap<Integer, Integer>();
		for (int id = 1; id <= 666; id++) {
			var def = GameplayData.items().get(id);
			ItemStack stack = real(helper, id);
			var vanilla = GearSlots.vanilla(def);
			int slot = GearSlots.custom(def);
			var component = stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
			if (def.kindEnum().equals("NewEnumerator11")) {
				helper.assertTrue(slot == GearSlots.PAINT && vanilla == null && component == null && def.suitId() == 0,
						"paint must occupy its own slot without a suit");
				colours++;
			}
			helper.assertTrue((vanilla != null) != GearSlots.accepts(slot, stack), "must occupy one slot: " + id);
			if (vanilla == net.minecraft.world.entity.EquipmentSlot.HEAD) jackets++;
			if (vanilla != null) {
				helper.assertTrue(component != null && component.slot() == vanilla, "wrong vanilla slot: " + id);
				helper.assertTrue(switch (vanilla) {
					case HEAD -> "NewEnumerator6".equals(def.kindEnum());
					case CHEST -> "NewEnumerator9".equals(def.kindEnum());
					case LEGS -> "NewEnumerator12".equals(def.kindEnum());
					case FEET -> "NewEnumerator7".equals(def.kindEnum());
					default -> false;
				}, "unexpected vanilla slot for equipment " + id);
			} else {
				helper.assertTrue(component == null, "custom items must not equip into vanilla slots");
			}
			if (def.suitId() > 0) {
				members.put(id, def.suitId());
				helper.assertTrue(kinds.computeIfAbsent(def.suitId(), ignored -> new java.util.HashSet<>())
								.add(def.kindEnum()), "duplicate original class in set " + def.suitId());
				String key = vanilla == null ? "custom" + slot : vanilla.name();
				helper.assertTrue(seen.computeIfAbsent(def.suitId(), ignored -> new java.util.HashSet<>()).add(key),
						"slot conflict in set " + def.suitId() + " at item " + id);
			}
		}
		helper.assertTrue(jackets == 62, "all jackets and hoods share the helmet slot");
		helper.assertTrue(members.size() == 230 && members.equals(GearBonuses.membership()),
				"exact formal membership must match every generated set");
		for (int id = 1; id <= 75; id++) {
			helper.assertTrue(seen.containsKey(id), "missing set " + id);
		}
		helper.assertTrue(colours == 119, "all 119 paints belong in original slot 10");
		helper.assertTrue(seen.size() == 75, "missing set assignment");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void acceptsRealCatalogueItemsPerSlotAndRejectsInvalid(GameTestHelper helper) {
		for (int slot = 0; slot < GearSlots.SIZE; slot++) {
			ItemStack stack = real(helper, SLOT_ITEMS[slot]);
			helper.assertTrue(SLOT_KINDS[slot].equals(
							GameplayData.items().get(SLOT_ITEMS[slot]).kindEnum()),
					"fixture " + SLOT_ITEMS[slot] + " must be " + SLOT_KINDS[slot]);
			helper.assertTrue(GearSlots.accepts(slot, stack),
					"slot " + slot + " must accept catalogue item " + SLOT_ITEMS[slot]);
		}
		for (int globalId : new int[] { 168, 175, 233 }) {
			helper.assertTrue(GearSlots.accepts(GearSlots.SPECIAL, real(helper, globalId)),
					"special slot must accept kind "
							+ GameplayData.items().get(globalId).kindEnum());
		}
		helper.assertFalse(GearSlots.accepts(GearSlots.GLOVES, real(helper, 53)),
				"belt must not go into gloves");
		helper.assertFalse(GearSlots.accepts(GearSlots.BELT, real(helper, 1)),
				"gloves must not go into belt");
		helper.assertFalse(GearSlots.accepts(GearSlots.CHARM, real(helper, 168)),
				"special must not go into charm");
		helper.assertFalse(GearSlots.accepts(GearSlots.SPECIAL, real(helper, 1)),
				"gloves must not go into special");
		helper.assertFalse(GearSlots.accepts(GearSlots.GLOVES, real(helper, 667)),
				"a non-equipment item with the same kind enum must be rejected");
		helper.assertFalse(GearSlots.accepts(-1, real(helper, 1)),
				"negative slot must be rejected");
		helper.assertFalse(GearSlots.accepts(GearSlots.SIZE, real(helper, 1)),
				"out-of-range slot must be rejected");
		helper.assertFalse(GearSlots.accepts(GearSlots.GLOVES, ItemStack.EMPTY),
				"empty stack is not accepted by accepts");
		helper.assertFalse(GearSlots.accepts(GearSlots.GLOVES, null),
				"null stack must be rejected");
		ItemStack two = real(helper, 1);
		two.setCount(2);
		helper.assertTrue(two.getCount() == 2, "fixture count must be two");
		helper.assertFalse(GearSlots.accepts(GearSlots.GLOVES, two),
				"a stack of two must be rejected");
		helper.assertFalse(GearSlots.accepts(GearSlots.GLOVES, new ItemStack(Items.STONE)),
				"non-catalogue item must be rejected");
		helper.assertFalse(GearSlots.accepts(GearSlots.GLOVES, new ItemStack(G2Items.AMMO_LIGHT)),
				"registered non-catalogue non-equipment item must be rejected");
		for (String weaponId : GameplayData.weapons().keySet()) {
			helper.assertFalse(BuiltInRegistries.ITEM.containsKey(G2xmc.id(weaponId)),
					"gun " + weaponId + " must not be registered as a vanilla item");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void replaceStoresDefensiveCopiesAndValidatesInputs(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			GearSlots fresh = GearSlots.get(player);
			for (int slot = 0; slot < GearSlots.SIZE; slot++) {
				helper.assertTrue(fresh.stack(slot).isEmpty(),
						"fresh slot " + slot + " must be empty");
			}
			for (int slot = 0; slot < GearSlots.SIZE; slot++) {
				ItemStack input = real(helper, SLOT_ITEMS[slot]);
				helper.assertTrue(GearSlots.replace(player, slot, input),
						"valid item must replace slot " + slot);
				input.setCount(0);
			}
			for (int slot = 0; slot < GearSlots.SIZE; slot++) {
				ItemStack stored = GearSlots.get(player).stack(slot);
				helper.assertTrue(stored.is(real(helper, SLOT_ITEMS[slot]).getItem())
								&& stored.getCount() == 1,
						"slot " + slot + " must hold a copy of the input after it was mutated");
				stored.setCount(0);
			}
			for (int slot = 0; slot < GearSlots.SIZE; slot++) {
				helper.assertTrue(GearSlots.get(player).stack(slot)
								.is(real(helper, SLOT_ITEMS[slot]).getItem()),
						"mutating a returned copy must not change stored slot " + slot);
			}
			helper.assertFalse(GearSlots.replace(player, -1, real(helper, 1)),
					"negative slot must be rejected");
			helper.assertFalse(GearSlots.replace(player, GearSlots.SIZE, real(helper, 1)),
					"out-of-range slot must be rejected");
			helper.assertFalse(GearSlots.replace(player, GearSlots.GLOVES, real(helper, 53)),
					"wrong item kind must not overwrite gloves");
			helper.assertFalse(GearSlots.replace(player, GearSlots.GLOVES, real(helper, 667)),
					"non-equipment item must not overwrite gloves");
			helper.assertTrue(GearSlots.get(player).stack(GearSlots.GLOVES)
							.is(real(helper, 1).getItem()),
					"a refused replace must leave the slot untouched");
			helper.assertFalse(GearSlots.replace(player, GearSlots.GLOVES, new ItemStack(G2Items.LUCKY_CHARM)),
					"test charm belongs to the dedicated charm slot");
			helper.assertTrue(GearSlots.get(player).stack(GearSlots.GLOVES).is(real(helper, 1).getItem()),
					"wrong-slot charm must leave gloves untouched");
			ItemStack two = real(helper, 1);
			two.setCount(2);
			helper.assertFalse(GearSlots.replace(player, GearSlots.GLOVES, two),
					"a stack of two must be rejected");
			helper.assertFalse(GearSlots.replace(player, GearSlots.GLOVES, null),
					"null stack must be rejected");
			helper.assertFalse(GearSlots.replace(null, GearSlots.GLOVES, real(helper, 1)),
					"null player must be rejected");
			for (int globalId : new int[] { 168, 175, 233 }) {
				helper.assertTrue(GearSlots.replace(player, GearSlots.SPECIAL, real(helper, globalId)),
						"special slot must accept " + globalId);
				helper.assertTrue(GearSlots.get(player).stack(GearSlots.SPECIAL)
								.is(real(helper, globalId).getItem()),
						"special slot must hold " + globalId);
			}
			helper.assertTrue(GearSlots.replace(player, GearSlots.CHARM, ItemStack.EMPTY),
					"empty stack must clear a slot");
			helper.assertTrue(GearSlots.get(player).stack(GearSlots.CHARM).isEmpty(),
					"cleared slot must be empty");
			helper.assertTrue(GearSlots.get(player).stack(GearSlots.GLOVES)
							.is(real(helper, 1).getItem()),
					"clearing one slot must not touch another");
			helper.assertTrue(GearSlots.get(player).stack(-1).isEmpty()
							&& GearSlots.get(player).stack(GearSlots.SIZE).isEmpty(),
					"out-of-range reads must return an empty copy");
		} finally {
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void realItemsSerializeReloadAndRejectInvalidSavedSlots(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			for (int slot = 0; slot < GearSlots.SIZE; slot++) {
				ItemStack input = real(helper, SLOT_ITEMS[slot]);
				new EquipmentAffix(2).setOn(input);
				helper.assertTrue(GearSlots.replace(player, slot, input),
						"fixture slot " + slot + " must accept");
			}
			GearSlots original = GearSlots.get(player);
			var ops = helper.getLevel().registryAccess()
					.createSerializationContext(NbtOps.INSTANCE);
			Tag saved = GearSlots.CODEC.encodeStart(ops, original).getOrThrow();
			GearSlots reloaded = GearSlots.CODEC.parse(ops, saved).getOrThrow();
			for (int slot = 0; slot < GearSlots.SIZE; slot++) {
				ItemStack expected = original.stack(slot);
				ItemStack actual = reloaded.stack(slot);
				helper.assertTrue(actual.is(expected.getItem()) && actual.getCount() == 1,
						"slot " + slot + " must survive serialization");
				helper.assertTrue(actual.get(G2Components.QUALITY)
								== expected.get(G2Components.QUALITY)
								&& EquipmentAffix.of(actual)
										.map(affix -> affix.vitality() == 2).orElse(false),
						"slot " + slot + " components must survive serialization");
			}
			GearSlots emptyReload = GearSlots.CODEC.parse(ops, new CompoundTag()).getOrThrow();
			helper.assertTrue(emptyReload.stack(0).isEmpty() && emptyReload.stack(7).isEmpty(),
					"a missing slots field must decode as eight empty slots");
			CompoundTag wrongKind = new CompoundTag();
			wrongKind.put("slots", ItemStack.OPTIONAL_CODEC.listOf()
					.encodeStart(ops, List.of(real(helper, 53))).getOrThrow());
			helper.assertTrue(GearSlots.CODEC.parse(ops, wrongKind).isError(),
					"a saved belt in the gloves slot must be rejected");
			ItemStack two = real(helper, 1);
			two.setCount(2);
			CompoundTag wrongCount = new CompoundTag();
			wrongCount.put("slots", ItemStack.OPTIONAL_CODEC.listOf()
					.encodeStart(ops, List.of(two)).getOrThrow());
			helper.assertTrue(GearSlots.CODEC.parse(ops, wrongCount).isError(),
					"a saved stack of two must be rejected");
			CompoundTag tooMany = new CompoundTag();
			tooMany.put("slots", ItemStack.OPTIONAL_CODEC.listOf()
					.encodeStart(ops, java.util.Collections.nCopies(GearSlots.SIZE + 1, ItemStack.EMPTY))
					.getOrThrow());
			helper.assertTrue(GearSlots.CODEC.parse(ops, tooMany).isError(),
					"more than eight saved slots must be rejected");
			player.setAttached(GearSlots.ATTACHMENT, reloaded);
			helper.assertTrue(GearSlots.get(player).stack(GearSlots.PAINT)
							.is(real(helper, 468).getItem()),
					"the reloaded attachment must be readable through get");
		} finally {
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void gearSlotsArePerPlayerAndSurviveCharacterSwitch(GameTestHelper helper) {
		ServerPlayer first = helper.makeMockServerPlayerInLevel();
		ServerPlayer second = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.set(first, new PlayerProfile());
			Profiles.set(second, new PlayerProfile());
			helper.assertTrue(GearSlots.replace(first, GearSlots.GLOVES, real(helper, 1)),
					"first player must store gloves");
			helper.assertTrue(GearSlots.replace(first, GearSlots.PAINT, real(helper, 468)),
					"first player must store a paint");
			for (int slot = 0; slot < GearSlots.SIZE; slot++) {
				helper.assertTrue(GearSlots.get(second).stack(slot).isEmpty(),
						"second player must not inherit first player's slot " + slot);
			}
			helper.assertTrue(GearSlots.replace(second, GearSlots.GLOVES, real(helper, 2)),
					"second player must store its own gloves");
			helper.assertTrue(GearSlots.get(first).stack(GearSlots.GLOVES)
							.is(real(helper, 1).getItem()),
					"second player's write must not change first player's gloves");
			helper.assertTrue(GearSlots.get(second).stack(GearSlots.GLOVES)
							.is(real(helper, 2).getItem()),
					"second player must read its own gloves");
			helper.assertTrue(CharacterSwitch.switchTo(first, "mmj", true)
							== CharacterSwitch.Result.SWITCHED,
					"character switch must succeed");
			helper.assertTrue("mmj".equals(Profiles.get(first).active),
					"fixture active character must be mmj");
			helper.assertTrue(GearSlots.get(first).stack(GearSlots.GLOVES).isEmpty()
							&& GearSlots.get(first).stack(GearSlots.PAINT).isEmpty(),
					"Momiji must not inherit the first character's gloves or paint");
			helper.assertTrue(CharacterSwitch.switchTo(first, "aya", true)
							== CharacterSwitch.Result.SWITCHED, "switch back to inspect the original gear");
			helper.assertTrue(GearSlots.get(first).stack(GearSlots.GLOVES)
							.is(real(helper, 1).getItem())
							&& GearSlots.get(first).stack(GearSlots.PAINT)
									.is(real(helper, 468).getItem()),
					"character switching must not move or lose this player's gear slots");
			helper.assertTrue(GearSlots.get(second).stack(GearSlots.GLOVES)
							.is(real(helper, 2).getItem()),
					"character switching must not touch another player's gear slots");
		} finally {
			reset(first);
			reset(second);
			Profiles.set(first, new PlayerProfile());
			Profiles.set(second, new PlayerProfile());
		}
		helper.succeed();
	}
}
