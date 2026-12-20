package dev.g2xmc.equipment;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.mojang.serialization.JsonOps;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** WP4b: full gear factory contract over the real 666-item catalogue. */
public final class GearFactoryGameTest {
	private static final long FIXED_SEED = 0x5EED_1234L;
	private static final double EPSILON = 1e-9;

	@GameTest(maxTicks = 200)
	public void allCatalogueItemsCreateDeterministicLegalRolls(GameTestHelper helper) {
		for (int id = 1; id <= 666; id++) {
			helper.assertTrue(GameplayData.items().get(id) != null,
					"item_tables must contain equipment global id " + id);
			Item item = itemFor(helper, id);
			ItemStack fresh = new ItemStack(item);
			ItemStack first = GearFactory.create(id, FIXED_SEED);
			ItemStack second = GearFactory.create(id, FIXED_SEED);
			helper.assertTrue(first != null && !first.isEmpty(),
					"factory must create item " + id);
			helper.assertTrue(second != null && !second.isEmpty(),
					"factory must repeat item " + id);
			if (first == null || second == null) {
				continue;
			}
			helper.assertTrue(first.getItem() == item,
					"item " + id + " created the wrong item");
			assertPreserved(helper, first, fresh, "create " + id);
			assertDecodedState(helper, roll(helper, first, "create " + id),
					"create " + id);

			GearRolls.State state = roll(helper, first, "create " + id);
			helper.assertTrue(state.upgradeParts().isEmpty() && state.rerolls() == 0,
					"create " + id + " must start without upgrades or rerolls");
			helper.assertTrue(state.equals(roll(helper, second, "create repeat " + id)),
					"item " + id + " must be deterministic for a fixed seed");

			Map<Integer, Double> raw = GearFactory.raw(first);
			assertRaw(helper, raw, "create raw " + id);
			assertFixedChannelPresent(helper, raw, id, 15);
			assertFixedChannelPresent(helper, raw, id, 19);
			assertFixedChannelPresent(helper, raw, id, 49);
			helper.assertTrue(Objects.equals(raw, GearFactory.raw(second)),
					"raw map for item " + id + " must be deterministic");

			Map<String, Double> attributes = GearFactory.attributes(first);
			assertAttributes(helper, attributes, "create attributes " + id);
			helper.assertTrue(Objects.equals(attributes, GearFactory.attributes(second)),
					"attributes for item " + id + " must be deterministic");
			for (var mode : GearRolls.Mode.values()) {
				helper.assertTrue(GearFactory.reroll(second, mode, FIXED_SEED + id + mode.ordinal()),
						"legal " + mode + " reroll must work for " + id);
				assertAttributes(helper, GearFactory.attributes(second), "after " + mode + " item " + id);
			}
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void fixedShieldAndArmourValuesFeedRawWithoutMutation(GameTestHelper helper) {
		int fixedRows = 0;
		for (int id = 1; id <= 666; id++) {
			Item item = itemFor(helper, id);
			double fixed15 = GearFactory.fixed(id, 15);
			double fixed19 = GearFactory.fixed(id, 19);
			helper.assertTrue(Double.isFinite(fixed15) && Double.isFinite(fixed19),
					"item " + id + " fixed 15/19 must be finite");
			if (fixed15 != 0.0 || fixed19 != 0.0) {
				fixedRows++;
			}

			ItemStack bare = new ItemStack(item);
			bare.set(G2Components.GEAR_ROLL, GearRolls.State.empty());
			ItemStack snapshot = bare.copy();
			Map<Integer, Double> raw = GearFactory.raw(bare);
			assertRaw(helper, raw, "fixed raw " + id);
			assertFixedValue(helper, raw, 15, fixed15, id);
			assertFixedValue(helper, raw, 19, fixed19, id);
			assertPreserved(helper, bare, snapshot, "raw fixed " + id);
		}
		helper.assertTrue(fixedRows > 0,
				"shield and armour rows must expose fixed channels 15 or 19");
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void allThreeRerollModesAreDeterministicAndPreserveShape(GameTestHelper helper) {
		for (GearRolls.Mode mode : GearRolls.Mode.values()) {
			ItemStack stack = GearFactory.create(1, FIXED_SEED ^ 0x11L);
			helper.assertTrue(GearFactory.upgrade(stack, GearRolls.MIN_PART_ID),
					"universal upgrade must succeed before reroll " + mode);
			ItemStack original = stack.copy();
			ItemStack twin = stack.copy();
			GearRolls.State before = roll(helper, stack, "reroll before " + mode);

			helper.assertTrue(GearFactory.reroll(stack, mode, 444L),
					"reroll must succeed for " + mode);
			helper.assertTrue(GearFactory.reroll(twin, mode, 444L),
					"repeat reroll must succeed for " + mode);
			GearRolls.State after = roll(helper, stack, "reroll after " + mode);
			assertDecodedState(helper, after, "reroll " + mode);
			helper.assertTrue(after.rerolls() == before.rerolls() + 1,
					mode + " must increment the reroll count");
			helper.assertTrue(after.points().size() == before.points().size(),
					mode + " must keep the point count");
			helper.assertTrue(after.upgradeParts().equals(before.upgradeParts()),
					mode + " must keep upgrade parts");
			helper.assertTrue(after.equals(roll(helper, twin, "reroll twin " + mode)),
					mode + " must be deterministic for a fixed seed");

			if (mode == GearRolls.Mode.VALUES) {
				for (int index = 0; index < before.points().size(); index++) {
					GearRolls.Point oldPoint = before.points().get(index);
					GearRolls.Point newPoint = after.points().get(index);
					helper.assertTrue(newPoint.channel() == oldPoint.channel()
									&& newPoint.rangeIndex() == oldPoint.rangeIndex(),
							"VALUES must keep channel and range tier at point " + index);
				}
			}
			assertPreserved(helper, stack, original, "reroll " + mode);
		}

		ItemStack gun = new ItemStack(G2Items.LIGHT_PISTOL);
		helper.assertFalse(GearFactory.reroll(gun, GearRolls.Mode.VALUES, 1L),
				"reroll must reject a non-catalogue gun");
		helper.assertFalse(GearFactory.reroll(ItemStack.EMPTY, GearRolls.Mode.FULL, 1L),
				"reroll must reject an empty stack");
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void universalUpgradeFillsCapacityAndClassRestrictionRejects(GameTestHelper helper) {
		ItemStack stack = GearFactory.create(168, 88L);
		ItemStack original = stack.copy();
		GearRolls.State before = roll(helper, stack, "upgrade before");
		helper.assertTrue(GearFactory.upgrade(stack, GearRolls.MIN_PART_ID),
				"part 1440 must be universal");
		GearRolls.State one = roll(helper, stack, "upgrade one");
		helper.assertTrue(one.upgradeParts().equals(List.of(GearRolls.MIN_PART_ID)),
					"first upgrade must record part 1440");
		helper.assertTrue(one.points().equals(before.points())
						&& one.rerolls() == before.rerolls(),
				"upgrade must not touch affixes or reroll count");
		helper.assertTrue(GearFactory.upgrade(stack, GearRolls.MIN_PART_ID),
				"second upgrade must fit capacity " + GearRollCodec.MAX_UPGRADES);
		GearRolls.State full = roll(helper, stack, "upgrade full");
		helper.assertTrue(full.upgradeParts().size() == GearRollCodec.MAX_UPGRADES,
				"upgrade capacity must be " + GearRollCodec.MAX_UPGRADES);
		helper.assertFalse(GearFactory.upgrade(stack, GearRolls.MIN_PART_ID),
				"third upgrade must exceed capacity");
		helper.assertTrue(full.equals(roll(helper, stack, "upgrade rejected")),
				"capacity rejection must not mutate the stack");
		assertDecodedState(helper, full, "upgrade full");
		assertPreserved(helper, stack, original, "upgrade");

		ItemStack base = GearFactory.create(168, 88L);
		int restrictedPart = -1;
		for (int part = GearRolls.MIN_PART_ID + 1; part <= GearRolls.MAX_PART_ID; part++) {
			ItemStack probe = base.copy();
			GearRolls.State probeBefore = roll(helper, probe, "class probe " + part);
			if (!GearFactory.upgrade(probe, part)) {
				restrictedPart = part;
				helper.assertTrue(probeBefore.equals(roll(helper, probe, "class reject " + part)),
						"class rejection must not mutate part " + part);
				break;
			}
		}
		helper.assertTrue(restrictedPart >= 0,
				"item 168 must reject at least one class-restricted part");

		for (int part : new int[] { GearRolls.MIN_PART_ID - 1, GearRolls.MAX_PART_ID + 1 }) {
			ItemStack probe = base.copy();
			GearRolls.State probeBefore = roll(helper, probe, "bad part " + part);
			helper.assertFalse(GearFactory.upgrade(probe, part),
					"out-of-range part " + part + " must be rejected");
			helper.assertTrue(probeBefore.equals(roll(helper, probe, "bad part reject " + part)),
					"out-of-range part must not mutate the stack");
		}
		ItemStack gun = new ItemStack(G2Items.LIGHT_PISTOL);
		helper.assertFalse(GearFactory.upgrade(gun, GearRolls.MIN_PART_ID),
				"upgrade must reject a non-catalogue gun");
		helper.assertFalse(GearFactory.upgrade(ItemStack.EMPTY, GearRolls.MIN_PART_ID),
				"upgrade must reject an empty stack");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void clearRemovesOnlyUpgradesAndKeepsRollAndComponents(GameTestHelper helper) {
		ItemStack stack = GearFactory.create(168, 99L);
		helper.assertTrue(GearFactory.upgrade(stack, GearRolls.MIN_PART_ID),
				"upgrade must succeed before clear");
		helper.assertTrue(GearFactory.upgrade(stack, GearRolls.MIN_PART_ID),
				"second upgrade must succeed before clear");
		GearRolls.State before = roll(helper, stack, "clear before");
		ItemStack snapshot = stack.copy();
		helper.assertTrue(GearFactory.clear(stack), "clear must report success");
		GearRolls.State after = roll(helper, stack, "clear after");
		helper.assertTrue(after.upgradeParts().isEmpty(),
				"clear must remove every upgrade part");
		helper.assertTrue(after.points().equals(before.points())
						&& after.rerolls() == before.rerolls(),
				"clear must keep affixes and reroll count");
		assertDecodedState(helper, after, "clear");
		assertPreserved(helper, stack, snapshot, "clear");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void factoryOperationsKeepOriginalComponents(GameTestHelper helper) {
		ItemStack stack = GearFactory.create(1, 7L);
		EquipmentQuality.GOOD.setOn(stack);
		new EquipmentAffix(2).setOn(stack);
		EquipmentSet.FIELD.setOn(stack);
		stack.set(G2Components.STAT_POINTS, Map.of("str", 3, "vit", 2));
		ItemStack snapshot = stack.copy();

		Map<Integer, Double> raw = GearFactory.raw(stack);
		assertRaw(helper, raw, "preserve raw query");
		Map<String, Double> attributes = GearFactory.attributes(stack);
		assertAttributes(helper, attributes, "preserve attribute query");
		assertPreserved(helper, stack, snapshot, "queries");

		helper.assertTrue(GearFactory.upgrade(stack, GearRolls.MIN_PART_ID),
				"upgrade must preserve components");
		assertPreserved(helper, stack, snapshot, "upgrade components");
		helper.assertTrue(GearFactory.reroll(stack, GearRolls.Mode.VALUES, 123L),
				"reroll must preserve components");
		assertPreserved(helper, stack, snapshot, "reroll components");
		helper.assertTrue(GearFactory.clear(stack),
				"clear must preserve components");
		assertPreserved(helper, stack, snapshot, "clear components");
		helper.succeed();
	}

	private static Item itemFor(GameTestHelper helper, int id) {
		Item item = G2Items.catalogueItem(id);
		helper.assertTrue(item != null, "catalogue item " + id + " must be registered");
		return Objects.requireNonNull(item);
	}

	private static GearRolls.State roll(GameTestHelper helper, ItemStack stack, String what) {
		GearRolls.State state = stack.get(G2Components.GEAR_ROLL);
		helper.assertTrue(state != null, what + " must carry GEAR_ROLL");
		return Objects.requireNonNull(state);
	}

	private static void assertDecodedState(GameTestHelper helper, GearRolls.State state,
			String what) {
		helper.assertTrue(state.points().size() >= 1
						&& state.points().size() <= GearRollCodec.MAX_POINTS,
				what + " point count must be in 1.." + GearRollCodec.MAX_POINTS
						+ ", was " + state.points().size());
		for (GearRolls.Point point : state.points()) {
			helper.assertTrue(point.channel() >= GearRolls.MIN_CHANNEL
							&& point.channel() <= GearRolls.MAX_CHANNEL,
					what + " channel out of range: " + point.channel());
			helper.assertTrue(point.rangeIndex() >= 0
							&& point.rangeIndex() <= GearRollCodec.MAX_RANGE_INDEX,
					what + " range index out of range: " + point.rangeIndex());
			helper.assertTrue(Double.isFinite(point.value()),
					what + " value must be finite: " + point.value());
		}
		helper.assertTrue(state.upgradeParts().size() <= GearRollCodec.MAX_UPGRADES,
				what + " upgrade count exceeds " + GearRollCodec.MAX_UPGRADES);
		helper.assertTrue(state.rerolls() >= 0
						&& state.rerolls() <= GearRollCodec.MAX_REROLLS,
				what + " reroll count out of range: " + state.rerolls());

		var encoded = GearRollCodec.CODEC.encodeStart(JsonOps.INSTANCE, state);
		helper.assertTrue(encoded.result().isPresent(),
				what + " must encode through GearRollCodec, got " + encoded);
		var decoded = GearRollCodec.CODEC.parse(JsonOps.INSTANCE, encoded.getOrThrow());
		helper.assertTrue(decoded.result().filter(state::equals).isPresent(),
				what + " must round-trip through GearRollCodec, got " + decoded);
	}

	private static void assertRaw(GameTestHelper helper, Map<Integer, Double> raw, String what) {
		if (raw == null) {
			helper.fail(what + ": raw map must not be null");
			return;
		}
		for (Map.Entry<Integer, Double> entry : raw.entrySet()) {
			Integer channel = entry.getKey();
			Double value = entry.getValue();
			helper.assertTrue(channel != null && channel >= GearRolls.MIN_CHANNEL
							&& channel <= GearRolls.MAX_CHANNEL,
					what + ": raw channel out of range: " + channel);
			helper.assertTrue(value != null && Double.isFinite(value),
					what + ": raw value must be finite for channel " + channel);
		}
	}

	private static void assertAttributes(GameTestHelper helper, Map<String, Double> attributes,
			String what) {
		if (attributes == null) {
			helper.fail(what + ": attributes map must not be null");
			return;
		}
		helper.assertFalse(attributes.isEmpty(), what + ": attributes must not be empty");
		for (Map.Entry<String, Double> entry : attributes.entrySet()) {
			String key = entry.getKey();
			Double value = entry.getValue();
			helper.assertTrue(key != null && GameplayData.stats().containsKey(key.toLowerCase(java.util.Locale.ROOT)),
					what + ": unknown stat id " + key);
			helper.assertTrue(value != null && Double.isFinite(value),
					what + ": attribute " + key + " must be finite");
		}
	}

	private static void assertFixedChannelPresent(GameTestHelper helper,
			Map<Integer, Double> raw, int id, int channel) {
		if (GearFactory.fixed(id, channel) == 0.0) {
			return;
		}
		helper.assertTrue(raw != null && raw.containsKey(channel),
				"item " + id + " raw must include fixed channel " + channel);
	}

	private static void assertFixedValue(GameTestHelper helper, Map<Integer, Double> raw,
			int channel, double fixed, int id) {
		if (fixed == 0.0 || raw == null) {
			return;
		}
		helper.assertTrue(raw.containsKey(channel),
				"item " + id + " raw must include fixed channel " + channel);
		Double actual = raw.get(channel);
		helper.assertTrue(actual != null && Math.abs(actual - fixed) <= EPSILON,
				"item " + id + " fixed channel " + channel + " expected " + fixed
						+ ", got " + actual);
	}

	private static void assertPreserved(GameTestHelper helper, ItemStack actual,
			ItemStack expected, String what) {
		helper.assertTrue(Objects.equals(actual.get(G2Components.QUALITY),
						expected.get(G2Components.QUALITY)),
				what + ": quality must be preserved");
		helper.assertTrue(Objects.equals(actual.get(G2Components.AFFIX),
						expected.get(G2Components.AFFIX)),
				what + ": affix must be preserved");
		helper.assertTrue(Objects.equals(actual.get(G2Components.EQUIPMENT_SET),
						expected.get(G2Components.EQUIPMENT_SET)),
				what + ": equipment set must be preserved");
		helper.assertTrue(Objects.equals(actual.get(G2Components.STAT_POINTS),
						expected.get(G2Components.STAT_POINTS)),
				what + ": stat points must be preserved");
		helper.assertTrue(Objects.equals(actual.get(G2Components.RECYCLE_AMOUNT),
						expected.get(G2Components.RECYCLE_AMOUNT)),
				what + ": recycle amount must be preserved");
	}

	@GameTest(maxTicks = 60)
	public void impossibleAffixWindowDoesNotGrantBonusesOrAllowEdits(GameTestHelper helper) {
		var item = GearFactory.create(1, FIXED_SEED);
		var state = roll(helper, item, "baseline");
		var points = new java.util.ArrayList<>(state.points());
		var first = points.getFirst();
		points.set(0, new GearRolls.Point(first.channel(), first.rangeIndex(), 99999));
		var forged = new GearRolls.State(points, List.of(), 0);
		item.set(G2Components.GEAR_ROLL, forged);
		helper.assertTrue(GearFactory.attributes(item).isEmpty() && GearFactory.raw(item).isEmpty(),
				"impossible rolls must not enter equipment totals");
		helper.assertFalse(GearFactory.reroll(item, GearRolls.Mode.FULL, 1L),
				"the workshop must refuse out-of-window data");
		helper.assertTrue(forged.equals(item.get(G2Components.GEAR_ROLL)), "refusal preserves the stack");
		helper.succeed();
	}
}
