package dev.g2xmc.equipment;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;

/** WP4 B2 independent golden checks against decoded gear rules. */
public final class GearGoldenGameTest {
	private static final long SEED = 0x5EED_1234L;
	private static final double EPSILON = 1e-9;

	@GameTest(maxTicks = 200)
	public void catalogueRollBudgetsStrengthAndDeterminismMatchDecoded(GameTestHelper helper) {
		assertPointBudget(helper, 7, 1, 2);
		assertPointBudget(helper, 6, 2, 4);
		assertPointBudget(helper, 1, 4, 7);
		assertPointBudget(helper, 2, 7, 10);
		assertPointBudget(helper, 3, 10, 14);

		Map<String, Double> low = GearFactory.attributes(GearFactory.create(7, SEED));
		helper.assertTrue(low.equals(Map.of("DEX", 1.0)),
				"grade 0 stat class must pin DEX=1.0, got " + low);

		Map<String, Double> high = GearFactory.attributes(GearFactory.create(3, SEED));
		helper.assertTrue(high.getOrDefault("DEX", 0.0) == 1.0,
				"grade 6 primary DEX must stay 1.0, got " + high);
		for (Map.Entry<String, Double> entry : high.entrySet()) {
			if ("DEX".equals(entry.getKey())) {
				continue;
			}
			helper.assertTrue(Math.abs(entry.getValue()) == 1.0,
					"grade 6 secondary must be +1.0 or -1.0, got " + entry);
		}

		ItemStack first = GearFactory.create(1, SEED);
		ItemStack second = GearFactory.create(1, SEED);
		GearRolls.State state = state(helper, first, "item 1 create");
		helper.assertTrue(state.equals(state(helper, second, "item 1 repeat")),
				"item 1 must repeat exactly for a fixed seed");
		helper.assertTrue(!state.points().isEmpty(), "item 1 roll must contain points");
		helper.assertTrue(state.points().getFirst().channel() == 7,
				"item 1 required channel 7 must be rolled first");
		Set<Integer> allowed = Set.of(1, 2, 6, 7, 10, 14, 20, 23, 25, 27, 39, 44, 45, 46, 50);
		for (GearRolls.Point point : state.points()) {
			helper.assertTrue(allowed.contains(point.channel()),
					"item 1 rolled channel outside decoded pools: " + point.channel());
			helper.assertTrue(Double.isFinite(point.value()),
					"item 1 point value must be finite");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void fixedShieldAndArmourGoldenValuesMatchDecoded(GameTestHelper helper) {
		assertFixed(helper, 296, 15, 1500.0);
		assertFixed(helper, 297, 15, 1700.0);
		assertFixed(helper, 302, 19, 1500.0);
		assertFixed(helper, 303, 19, 2000.0);
		assertNoFixed(helper, 1, 15);
		helper.assertFalse(GearFactory.raw(new ItemStack(G2Items.LIGHT_PISTOL)).containsKey(15),
				"non-catalogue gun must not expose fixed gear channel 15");
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void upgradeGoldenStatsCapacityAndNegativeInputs(GameTestHelper helper) {
		ItemStack low = GearFactory.create(7, SEED);
		GearRolls.State lowBefore = state(helper, low, "grade 0 before upgrade");
		helper.assertFalse(GearFactory.upgrade(low, GearRolls.MIN_PART_ID),
				"grade 0 maxUpgrades=0 must reject an upgrade");
		helper.assertTrue(lowBefore.equals(state(helper, low, "grade 0 after rejected upgrade")),
				"rejected upgrade must not mutate grade 0");

		ItemStack stack = GearFactory.create(3, SEED);
		GearRolls.State before = state(helper, stack, "grade 6 before upgrade");
		Map<Integer, Double> rawBefore = Map.copyOf(GearFactory.raw(stack));
		Map<String, Double> attributesBefore = Map.copyOf(GearFactory.attributes(stack));

		helper.assertTrue(GearFactory.upgrade(stack, 1440), "part 1440 must fit grade 6");
		helper.assertTrue(GearFactory.upgrade(stack, 1441), "part 1441 must fit grade 6");
		GearRolls.State after = state(helper, stack, "grade 6 after upgrade");
		helper.assertTrue(after.upgradeParts().equals(List.of(1440, 1441)),
				"upgrade parts must be [1440, 1441], got " + after.upgradeParts());
		helper.assertTrue(after.points().equals(before.points()) && after.rerolls() == before.rerolls(),
				"upgrade must preserve points and reroll count");
		helper.assertTrue(rawBefore.equals(GearFactory.raw(stack)),
				"parts 1440/1441 have empty gains and must not change raw");
		Map<String, Double> attributesAfter = GearFactory.attributes(stack);
		assertDelta(helper, attributesBefore, attributesAfter, "STR", 1.0);
		assertDelta(helper, attributesBefore, attributesAfter, "VIT", 1.0);

		helper.assertFalse(GearFactory.upgrade(stack, 1442),
				"grade 6 maxUpgrades=2 must reject the third upgrade");
		helper.assertTrue(after.equals(state(helper, stack, "grade 6 after capacity reject")),
				"capacity rejection must not mutate");

		helper.assertTrue(GearFactory.clear(stack), "clear must remove upgrades");
		GearRolls.State cleared = state(helper, stack, "grade 6 after clear");
		helper.assertTrue(cleared.upgradeParts().isEmpty() && cleared.points().equals(before.points())
						&& cleared.rerolls() == before.rerolls(),
				"clear must keep points and reroll count");
		helper.assertFalse(GearFactory.clear(stack), "clear must reject when no upgrade exists");

		for (int badPart : new int[] {GearRolls.MIN_PART_ID - 1, GearRolls.MAX_PART_ID + 1}) {
			ItemStack probe = GearFactory.create(3, SEED);
			GearRolls.State probeBefore = state(helper, probe, "bad part " + badPart);
			helper.assertFalse(GearFactory.upgrade(probe, badPart),
					"out-of-range part " + badPart + " must be rejected");
			helper.assertTrue(probeBefore.equals(state(helper, probe, "bad part unchanged " + badPart)),
					"out-of-range upgrade must not mutate");
		}
		helper.assertFalse(GearFactory.upgrade(new ItemStack(G2Items.LIGHT_PISTOL), 1440),
				"non-catalogue gun must reject upgrade");
		helper.assertFalse(GearFactory.upgrade(ItemStack.EMPTY, 1440),
				"empty stack must reject upgrade");
		helper.succeed();
	}

	@GameTest(maxTicks = 160)
	public void rerollModesKeepGoldenShapeAndNegativeCases(GameTestHelper helper) {
		for (GearRolls.Mode mode : GearRolls.Mode.values()) {
			ItemStack stack = GearFactory.create(1, SEED);
			ItemStack twin = GearFactory.create(1, SEED);
			helper.assertTrue(GearFactory.upgrade(stack, 1440),
					"upgrade before reroll " + mode);
			helper.assertTrue(GearFactory.upgrade(twin, 1440),
					"twin upgrade before reroll " + mode);
			GearRolls.State before = state(helper, stack, "before reroll " + mode);
			helper.assertTrue(GearFactory.reroll(stack, mode, 444L),
					"reroll must succeed for " + mode);
			helper.assertTrue(GearFactory.reroll(twin, mode, 444L),
					"twin reroll must succeed for " + mode);
			GearRolls.State after = state(helper, stack, "after reroll " + mode);
			helper.assertTrue(after.equals(state(helper, twin, "twin after reroll " + mode)),
					mode + " reroll must be deterministic");
			helper.assertTrue(after.rerolls() == before.rerolls() + 1,
					mode + " reroll must increment rerolls");
			helper.assertTrue(after.points().size() == before.points().size(),
					mode + " reroll must keep point count");
			helper.assertTrue(after.upgradeParts().equals(before.upgradeParts()),
					mode + " reroll must keep upgrades");
			helper.assertTrue(after.points().getFirst().channel() == 7,
					mode + " reroll must keep required channel 7");
			if (mode == GearRolls.Mode.VALUES) {
				for (int index = 0; index < before.points().size(); index++) {
					helper.assertTrue(after.points().get(index).channel() == before.points().get(index).channel()
									&& after.points().get(index).rangeIndex() == before.points().get(index).rangeIndex(),
							"VALUES must keep channel and range tier at " + index);
				}
			}
			if (mode == GearRolls.Mode.TYPES) {
				helper.assertTrue(after.points().getFirst().rangeIndex() == before.points().getFirst().rangeIndex(),
						"TYPES must keep the required slot range tier");
			}
		}

		ItemStack stack = GearFactory.create(1, SEED);
		helper.assertFalse(GearFactory.reroll(stack, null, 1L),
				"null mode must be rejected");
		GearRolls.State base = state(helper, stack, "max reroll base");
		stack.set(G2Components.GEAR_ROLL,
				new GearRolls.State(base.points(), base.upgradeParts(), GearRollCodec.MAX_REROLLS));
		GearRolls.State capped = state(helper, stack, "max reroll capped");
		helper.assertFalse(GearFactory.reroll(stack, GearRolls.Mode.VALUES, 1L),
				"reroll at MAX_REROLLS must be rejected");
		helper.assertTrue(capped.equals(state(helper, stack, "max reroll unchanged")),
				"rejected reroll must not mutate");
		helper.assertFalse(GearFactory.reroll(new ItemStack(G2Items.LIGHT_PISTOL),
						GearRolls.Mode.FULL, 1L),
				"non-catalogue gun must reject reroll");
		helper.assertFalse(GearFactory.reroll(ItemStack.EMPTY, GearRolls.Mode.FULL, 1L),
				"empty stack must reject reroll");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void fixedGoldenRangesPinExactRollAndRerollValues(GameTestHelper helper) {
		GearRolls.Choice required = new GearRolls.Choice(1, List.of(
				new GearRolls.Range(1.0, 1.0),
				new GearRolls.Range(2.0, 2.0),
				new GearRolls.Range(3.0, 3.0),
				new GearRolls.Range(4.0, 4.0)));
		GearRolls.Choice optional = new GearRolls.Choice(2, List.of(
				new GearRolls.Range(9.0, 9.0)));
		GearAffixes.Source sizes = new GearAffixes.Source(
				Map.of(1, 2),
				Map.of(2, 0),
				Map.of(2, 0),
				List.of(required, optional),
				2, 2, 1);
		GearRolls.Rules rules = new GearRolls.Rules(
				new double[] {1.0, 1.0, 1.0, 1.0}, 0.5, 1.0);
		GearAffixes affixes = GearAffixes.decoded(sizes, rules, 1.0);

		GearRolls.State rolled = affixes.roll(17L);
		GearRolls.State expectedRoll = new GearRolls.State(
				List.of(
						new GearRolls.Point(1, 2, 3.0),
						new GearRolls.Point(2, 0, -9.0)),
				List.of(), 0);
		helper.assertTrue(rolled.equals(expectedRoll),
				"decoded required tier and negative sign must pin exact roll, got " + rolled);

		GearRolls.State seeded = new GearRolls.State(rolled.points(), List.of(1440), 0);
		for (GearRolls.Mode mode : GearRolls.Mode.values()) {
			GearRolls.State next = affixes.reroll(seeded, mode, 23L);
			GearRolls.State expectedReroll = new GearRolls.State(
					List.of(
							new GearRolls.Point(1, 2, 3.0),
							new GearRolls.Point(2, 0, -9.0)),
					List.of(1440), 1);
			helper.assertTrue(next.equals(expectedReroll),
					mode + " must keep exact golden values and upgrades, got " + next);
		}
		helper.succeed();
	}

	private static GearRolls.State state(GameTestHelper helper, ItemStack stack, String what) {
		GearRolls.State state = stack.get(G2Components.GEAR_ROLL);
		helper.assertTrue(state != null, what + " must carry GEAR_ROLL");
		return Objects.requireNonNull(state);
	}

	private static void assertPointBudget(GameTestHelper helper, int id, int min, int max) {
		for (long seed = 0L; seed < 8L; seed++) {
			GearRolls.State state = state(helper, GearFactory.create(id, seed),
					"budget item " + id + " seed " + seed);
			int size = state.points().size();
			helper.assertTrue(size >= min && size <= max,
					"item " + id + " expected points " + min + ".." + max + ", got " + size);
			helper.assertTrue(state.upgradeParts().isEmpty() && state.rerolls() == 0,
					"fresh roll must start without upgrades or rerolls");
		}
	}

	private static void assertFixed(GameTestHelper helper, int id, int channel, double expected) {
		double actual = GearFactory.fixed(id, channel);
		helper.assertTrue(Math.abs(actual - expected) <= EPSILON,
				"fixed(" + id + ", " + channel + ") expected " + expected + ", got " + actual);
		ItemStack bare = new ItemStack(Objects.requireNonNull(G2Items.catalogueItem(id)));
		bare.set(G2Components.GEAR_ROLL, GearRolls.State.empty());
		Double raw = GearFactory.raw(bare).get(channel);
		helper.assertTrue(raw != null && Math.abs(raw - expected) <= EPSILON,
				"raw fixed(" + id + ", " + channel + ") expected " + expected + ", got " + raw);
	}

	private static void assertNoFixed(GameTestHelper helper, int id, int channel) {
		helper.assertTrue(GearFactory.fixed(id, channel) == 0.0,
				"item " + id + " must not declare fixed channel " + channel);
		ItemStack bare = new ItemStack(Objects.requireNonNull(G2Items.catalogueItem(id)));
		bare.set(G2Components.GEAR_ROLL, GearRolls.State.empty());
		helper.assertFalse(GearFactory.raw(bare).containsKey(channel),
				"item " + id + " raw must not contain undeclared fixed channel " + channel);
	}

	private static void assertDelta(GameTestHelper helper, Map<String, Double> before,
			Map<String, Double> after, String key, double expected) {
		double delta = after.getOrDefault(key, 0.0) - before.getOrDefault(key, 0.0);
		helper.assertTrue(Math.abs(delta - expected) <= EPSILON,
				"attribute " + key + " delta expected " + expected + ", got " + delta);
	}
}
