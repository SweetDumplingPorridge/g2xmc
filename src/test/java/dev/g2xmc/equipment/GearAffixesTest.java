package dev.g2xmc.equipment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

class GearAffixesTest {
	@Test
	void decodedZeroIsRandomAndSignedOverridesAreNotWeights() {
		var source = new GearAffixes.Source(Map.of(1, 2), Map.of(2, 0), Map.of(2, 3),
				List.of(fixed4(1, 1, 2, 3, 4), fixed4(2, 5, 6, 7, 8)), 2, 2, 1);
		var good = GearAffixes.decoded(source, RULES, 0).roll(7);
		var bad = GearAffixes.decoded(source, RULES, 1).roll(7);
		assertEquals(3.0, good.points().getFirst().value());
		assertEquals(2, good.points().getLast().channel());
		assertTrue(good.points().getLast().value() >= 5.0);
		assertEquals(-8.0, bad.points().getLast().value());
	}

	private static final GearRolls.Rules RULES = new GearRolls.Rules(
			new double[] {1.0, 1.0, 1.0, 1.0}, 1.0, 10.0);

	@Test
	void rollUsesRequiredThenWeightedPoolsWithSignFlipAndDeterminism() {
		GearAffixes.Source source = new GearAffixes.Source(
				Map.of(1, 0),
				Map.of(2, 1, 3, 0),
				Map.of(3, 1),
				List.of(
						fixed4(1, 1.0, 1.0, 1.0, 1.0),
						fixed4(2, 2.0, 2.0, 2.0, 2.0),
						fixed4(3, 10.0, 10.0, 10.0, 10.0)),
				4, 4, 2);
		GearAffixes affixes = new GearAffixes(source, RULES, 1.0);
		GearRolls.State negative = affixes.roll(42L);

		assertEquals(4, negative.points().size());
		assertEquals(1, negative.points().get(0).channel());
		assertEquals(1.0, negative.points().get(0).value());
		for (int index = 1; index < 4; index++) {
			assertEquals(3, negative.points().get(index).channel());
			assertEquals(-10.0, negative.points().get(index).value());
		}
		assertEquals(negative, affixes.roll(42L));

		GearAffixes positiveOnly = new GearAffixes(source, RULES, 0.0);
		GearRolls.State positive = positiveOnly.roll(42L);
		for (int index = 1; index < 4; index++) {
			assertEquals(2, positive.points().get(index).channel());
			assertEquals(2.0, positive.points().get(index).value());
		}
	}

	@Test
	void rollLevelBudgetSpanAndFallbackSignAreBounded() {
		GearAffixes.Source source = new GearAffixes.Source(
				Map.of(),
				Map.of(1, 1),
				Map.of(2, 1),
				List.of(
						fixed4(1, 1.0, 1.0, 1.0, 1.0),
						fixed4(2, 2.0, 2.0, 2.0, 2.0)),
				1, 4, 0);
		GearAffixes affixes = new GearAffixes(source, RULES, 1.0);
		Set<Integer> sizes = new HashSet<>();
		for (long seed = 0L; seed < 64L; seed++) {
			GearRolls.State state = affixes.roll(seed);
			sizes.add(state.points().size());
			assertTrue(state.points().size() >= 1 && state.points().size() <= 4);
			for (GearRolls.Point point : state.points()) {
				assertEquals(2, point.channel());
				assertEquals(-2.0, point.value());
			}
		}
		assertTrue(sizes.contains(1));
		assertTrue(sizes.contains(4));
	}

	@Test
	void requiredOverBudgetPicksSeedDependentSubset() {
		GearAffixes.Source source = new GearAffixes.Source(
				Map.of(1, 0, 2, 0, 3, 0),
				Map.of(4, 1),
				Map.of(),
				List.of(
						fixed4(1, 1.0, 1.0, 1.0, 1.0),
						fixed4(2, 2.0, 2.0, 2.0, 2.0),
						fixed4(3, 3.0, 3.0, 3.0, 3.0),
						fixed4(4, 4.0, 4.0, 4.0, 4.0)),
				2, 2, 0);
		GearAffixes affixes = new GearAffixes(source, RULES, 0.0);
		Set<Set<Integer>> subsets = new HashSet<>();
		for (long seed = 0L; seed < 64L; seed++) {
			GearRolls.State state = affixes.roll(seed);
			assertEquals(2, state.points().size());
			Set<Integer> channels = new HashSet<>();
			for (GearRolls.Point point : state.points()) {
				channels.add(point.channel());
			}
			assertEquals(2, channels.size());
			assertTrue(Set.of(1, 2, 3).containsAll(channels));
			subsets.add(channels);
		}
		assertTrue(subsets.size() > 1);
	}

	@Test
	void valuesModeKeepsChannelTierAndSignAndPreservesUpgrades() {
		GearRolls.Choice choice = new GearRolls.Choice(1, List.of(
				new GearRolls.Range(10.0, 20.0),
				new GearRolls.Range(30.0, 40.0),
				new GearRolls.Range(50.0, 60.0),
				new GearRolls.Range(70.0, 80.0)));
		GearAffixes.Source source = new GearAffixes.Source(
				Map.of(), Map.of(1, 1), Map.of(), List.of(choice), 1, 1, 2);
		GearAffixes affixes = new GearAffixes(source, RULES, 0.0);
		GearRolls.State state = new GearRolls.State(
				List.of(new GearRolls.Point(1, 2, 55.0)), List.of(1440), 0);

		GearRolls.State changed = find(affixes, state, GearRolls.Mode.VALUES,
				result -> result.points().get(0).value() != 55.0);
		assertEquals(1, changed.points().get(0).channel());
		assertEquals(2, changed.points().get(0).rangeIndex());
		assertTrue(changed.points().get(0).value() >= 50.0
				&& changed.points().get(0).value() <= 60.0);
		assertEquals(List.of(1440), changed.upgradeParts());
		assertEquals(1, changed.rerolls());

		GearRolls.State negative = new GearRolls.State(
				List.of(new GearRolls.Point(1, 2, -55.0)), List.of(1440), 0);
		GearRolls.State keptNegative = find(affixes, negative, GearRolls.Mode.VALUES,
				result -> result.points().get(0).value() < 0.0);
		assertEquals(2, keptNegative.points().get(0).rangeIndex());
		assertTrue(keptNegative.points().get(0).value() >= -60.0
				&& keptNegative.points().get(0).value() <= -50.0);
		assertEquals(List.of(1440), keptNegative.upgradeParts());
		assertEquals(1, keptNegative.rerolls());
	}

	@Test
	void typesModeKeepsTierAndRequiredSlot() {
		GearAffixes.Source source = new GearAffixes.Source(
				Map.of(1, 0),
				Map.of(2, 1, 3, 1),
				Map.of(),
				List.of(
						fixed4(1, 1.0, 2.0, 3.0, 4.0),
						fixed4(2, 5.0, 6.0, 7.0, 8.0),
						fixed4(3, 9.0, 10.0, 11.0, 12.0)),
				2, 2, 3);
		GearAffixes affixes = new GearAffixes(source, RULES, 0.0);
		GearRolls.State state = new GearRolls.State(
				List.of(
						new GearRolls.Point(1, 2, 3.0),
						new GearRolls.Point(2, 2, 7.0)),
				List.of(1440, 1441), 0);

		GearRolls.State typed = find(affixes, state, GearRolls.Mode.TYPES,
				result -> result.points().get(1).channel() == 3);
		assertEquals(1, typed.points().get(0).channel());
		assertEquals(2, typed.points().get(0).rangeIndex());
		assertEquals(3.0, typed.points().get(0).value());
		assertEquals(3, typed.points().get(1).channel());
		assertEquals(2, typed.points().get(1).rangeIndex());
		assertEquals(11.0, typed.points().get(1).value());
		assertEquals(List.of(1440, 1441), typed.upgradeParts());
		assertEquals(1, typed.rerolls());

		GearRolls.State full = find(affixes, state, GearRolls.Mode.FULL,
				result -> result.points().get(0).channel() == 1
						&& result.points().get(0).rangeIndex() != 2);
		assertEquals(1, full.points().get(0).channel());
		assertEquals(List.of(1440, 1441), full.upgradeParts());
		assertEquals(1, full.rerolls());
	}

	@Test
	void fullModeUsesRerollBonusForHigherTiers() {
		GearAffixes.Source source = new GearAffixes.Source(
				Map.of(),
				Map.of(1, 1, 2, 1),
				Map.of(),
				List.of(
						fixed4(1, 1.0, 2.0, 3.0, 4.0),
						fixed4(2, 5.0, 6.0, 7.0, 8.0)),
				1, 1, 0);
		GearAffixes affixes = new GearAffixes(source, RULES, 0.0);
		GearRolls.State state = new GearRolls.State(
				List.of(new GearRolls.Point(1, 0, 1.0)), List.of(), 0);

		GearRolls.State full = find(affixes, state, GearRolls.Mode.FULL,
				result -> result.points().get(0).rangeIndex() == 3);
		assertEquals(3, full.points().get(0).rangeIndex());
		double value = full.points().get(0).value();
		assertTrue(value == 4.0 || value == 8.0);
		assertEquals(1, full.rerolls());
	}

	@Test
	void poolSupportsUpgradeAndMergeWithSignedCaps() {
		GearRolls.Choice signed = new GearRolls.Choice(1, List.of(
				new GearRolls.Range(-5.0, 5.0),
				new GearRolls.Range(-5.0, 5.0),
				new GearRolls.Range(-5.0, 5.0),
				new GearRolls.Range(-5.0, 5.0)));
		GearAffixes.Source source = new GearAffixes.Source(
				Map.of(),
				Map.of(1, 1, 2, 1),
				Map.of(),
				List.of(signed, fixed4(2, 1.0, 1.0, 1.0, 1.0)),
				2, 4, 2);
		GearAffixes affixes = new GearAffixes(source, RULES, 0.0);
		GearRolls.Pool pool = affixes.pool();

		assertEquals(2, pool.minPoints());
		assertEquals(4, pool.maxPoints());
		assertEquals(2, pool.maxUpgrades());
		assertEquals(2, pool.choices().size());

		GearRolls.State upgraded = GearRolls.upgrade(
				GearRolls.State.empty(), pool, 1440, true);
		upgraded = GearRolls.upgrade(upgraded, pool, 1441, true);
		upgraded = GearRolls.upgrade(upgraded, pool, 1442, true);
		assertEquals(List.of(1440, 1441), upgraded.upgradeParts());

		GearRolls.State over = new GearRolls.State(
				List.of(
						new GearRolls.Point(1, 0, 4.0),
						new GearRolls.Point(1, 0, 3.0)),
				List.of(), 0);
		assertEquals(
				List.of(new GearRolls.Merged(1, 5.0)),
				GearRolls.merge(over, pool));

		GearRolls.State under = new GearRolls.State(
				List.of(
						new GearRolls.Point(1, 0, -4.0),
						new GearRolls.Point(1, 0, -3.0)),
				List.of(), 0);
		assertEquals(
				List.of(new GearRolls.Merged(1, -5.0)),
				GearRolls.merge(under, pool));
	}

	@Test
	void sourceAndEntryValidationRejectInvalidInput() {
		GearAffixes.Source good = new GearAffixes.Source(
				Map.of(),
				Map.of(1, 1),
				Map.of(),
				List.of(
						fixed4(1, 1.0, 1.0, 1.0, 1.0),
						fixed4(2, 2.0, 2.0, 2.0, 2.0)),
				1, 2, 1);

		assertThrows(NullPointerException.class,
				() -> new GearAffixes(null, RULES, 0.0));
		assertThrows(NullPointerException.class,
				() -> new GearAffixes(good, null, 0.0));
		assertThrows(IllegalArgumentException.class,
				() -> new GearAffixes(good, RULES, -0.01));
		assertThrows(IllegalArgumentException.class,
				() -> new GearAffixes(good, RULES, 1.01));
		assertThrows(IllegalArgumentException.class,
				() -> new GearAffixes(good, RULES, Double.NaN));
		assertThrows(IllegalArgumentException.class,
				() -> new GearAffixes.Source(
						Map.of(), Map.of(), Map.of(),
						List.of(
								fixed4(1, 1.0, 1.0, 1.0, 1.0),
								fixed4(1, 2.0, 2.0, 2.0, 2.0)),
						0, 0, 0));
		assertThrows(IllegalArgumentException.class,
				() -> new GearAffixes.Source(
						Map.of(), Map.of(2, 1), Map.of(),
						List.of(fixed4(1, 1.0, 1.0, 1.0, 1.0)),
						1, 1, 0));
		assertThrows(IllegalArgumentException.class,
				() -> new GearAffixes.Source(
						Map.of(), Map.of(1, -1), Map.of(),
						List.of(fixed4(1, 1.0, 1.0, 1.0, 1.0)),
						1, 1, 0));
		assertThrows(IllegalArgumentException.class,
				() -> new GearAffixes.Source(
						Map.of(), Map.of(1, 1), Map.of(),
						List.of(fixed4(1, 1.0, 1.0, 1.0, 1.0)),
						2, 1, 0));

		GearAffixes affixes = new GearAffixes(good, RULES, 0.0);
		GearRolls.State unknown = new GearRolls.State(
				List.of(new GearRolls.Point(3, 0, 1.0)), List.of(), 0);
		assertThrows(IllegalArgumentException.class,
				() -> affixes.reroll(unknown, GearRolls.Mode.FULL, 1L));
		assertThrows(NullPointerException.class,
				() -> affixes.reroll(null, GearRolls.Mode.FULL, 1L));
		assertThrows(NullPointerException.class,
				() -> affixes.reroll(GearRolls.State.empty(), null, 1L));

		GearAffixes.Source bothPools = new GearAffixes.Source(
				Map.of(),
				Map.of(1, 1),
				Map.of(1, 1),
				List.of(fixed4(1, 2.0, 2.0, 2.0, 2.0)),
				1, 1, 0);
		GearRolls.State flipped = new GearAffixes(bothPools, RULES, 1.0).roll(7L);
		assertEquals(1, flipped.points().get(0).channel());
		assertEquals(-2.0, flipped.points().get(0).value());
	}

	private static GearRolls.Choice fixed4(
			int channel, double first, double second, double third, double fourth) {
		return new GearRolls.Choice(channel, List.of(
				new GearRolls.Range(first, first),
				new GearRolls.Range(second, second),
				new GearRolls.Range(third, third),
				new GearRolls.Range(fourth, fourth)));
	}

	private static GearRolls.State find(
			GearAffixes affixes,
			GearRolls.State input,
			GearRolls.Mode mode,
			Predicate<GearRolls.State> wanted) {
		for (long seed = 0L; seed < 10000L; seed++) {
			GearRolls.State result = affixes.reroll(input, mode, seed);
			if (wanted.test(result)) {
				return result;
			}
		}
		throw new AssertionError("no seed produced the target reroll state");
	}
}
