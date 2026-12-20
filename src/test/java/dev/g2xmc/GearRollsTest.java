package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.equipment.GearRolls;
import dev.g2xmc.equipment.GearRolls.Choice;
import dev.g2xmc.equipment.GearRolls.Merged;
import dev.g2xmc.equipment.GearRolls.Mode;
import dev.g2xmc.equipment.GearRolls.Point;
import dev.g2xmc.equipment.GearRolls.Pool;
import dev.g2xmc.equipment.GearRolls.Range;
import dev.g2xmc.equipment.GearRolls.Rules;
import dev.g2xmc.equipment.GearRolls.State;
import org.junit.jupiter.api.Test;

/**
 * Guards the pure gear roll/reroll/upgrade core: fixed seeds, the decoded
 * point window, tier/type mode differences, merge caps, upgrade caps and
 * invalid input rejection. No Minecraft type is involved.
 */
class GearRollsTest {
	private static Pool samplePool() {
		return new Pool(2, 6, 2, List.of(
				new Choice(1, List.of(new Range(0.01, 0.02), new Range(0.02, 0.04))),
				new Choice(2, List.of(new Range(0.01, 0.01), new Range(0.01, 0.08))),
				new Choice(3, List.of(new Range(10.0, 30.0), new Range(30.0, 50.0),
						new Range(50.0, 80.0)))));
	}

	private static Rules sampleRules() {
		return new Rules(new double[] {1.0, 1.1, 1.2}, 0.5, 2.0);
	}

	private static Choice choiceOf(Pool pool, int channel) {
		for (Choice choice : pool.choices()) {
			if (choice.channel() == channel) {
				return choice;
			}
		}
		throw new AssertionError("channel " + channel + " is not configured");
	}

	private static void assertPointMatchesPool(Pool pool, Point point) {
		Choice choice = choiceOf(pool, point.channel());
		assertTrue(point.rangeIndex() < choice.ranges().size(),
				"range index " + point.rangeIndex() + " is outside channel " + point.channel());
		Range range = choice.ranges().get(point.rangeIndex());
		assertTrue(point.value() >= range.min() && point.value() <= range.max(),
				"value " + point.value() + " is outside " + range);
	}

	@Test
	void rollIsDeterministicForTheSameSeed() {
		Pool pool = samplePool();
		Rules rules = sampleRules();
		for (long seed : new long[] {0L, 42L, -7L, Long.MIN_VALUE, Long.MAX_VALUE}) {
			assertEquals(GearRolls.roll(pool, rules, seed), GearRolls.roll(pool, rules, seed),
					"seed " + seed);
		}
		assertNotEquals(GearRolls.roll(pool, rules, 42L), GearRolls.roll(pool, rules, 43L));
	}

	@Test
	void rollOnlyProducesRawPointsInTheConfiguredWindow() {
		Pool pool = samplePool();
		Rules rules = sampleRules();
		for (int seed = 0; seed < 128; seed++) {
			State state = GearRolls.roll(pool, rules, seed);
			assertTrue(state.points().size() >= pool.minPoints());
			assertTrue(state.points().size() <= pool.maxPoints());
			assertTrue(state.upgradeParts().isEmpty());
			assertEquals(0, state.rerolls());
			for (Point point : state.points()) {
				assertPointMatchesPool(pool, point);
			}
		}
	}

	@Test
	void aZeroBudgetRollsNoPointsAndConsumesNoUpgrade() {
		Pool pool = new Pool(0, 0, 0, List.of(new Choice(4, List.of(new Range(1.0, 1.0)))));
		State state = GearRolls.roll(pool, sampleRules(), 1L);
		assertTrue(state.points().isEmpty());
		assertEquals(State.empty(), state);
	}

	@Test
	void mergeSumsRepeatedChannelsAndCapsAtTheHighestBound() {
		Pool pool = new Pool(0, 0, 0, List.of(
				new Choice(3, List.of(new Range(0.1, 0.4))),
				new Choice(7, List.of(new Range(0.0, 5.0), new Range(5.0, 10.0)))));
		State state = new State(List.of(
				new Point(7, 0, 4.0),
				new Point(7, 0, 4.0),
				new Point(7, 1, 6.0),
				new Point(3, 0, 0.25),
				new Point(3, 0, 0.125)), List.of(), 0);
		assertEquals(List.of(new Merged(3, 0.375), new Merged(7, 10.0)),
				GearRolls.merge(state, pool));
	}

	@Test
	void mergeCapsTheMagnitudeForNegativeWindows() {
		Pool pool = new Pool(0, 0, 0, List.of(new Choice(5, List.of(new Range(-2.0, -1.0)))));
		State state = new State(List.of(new Point(5, 0, -1.5), new Point(5, 0, -1.5)),
				List.of(), 0);
		assertEquals(List.of(new Merged(5, -2.0)), GearRolls.merge(state, pool));
	}

	@Test
	void mergeRejectsAChannelThatThePoolDoesNotContain() {
		Pool pool = new Pool(0, 0, 0, List.of(new Choice(1, List.of(new Range(0.0, 1.0)))));
		State state = new State(List.of(new Point(2, 0, 0.5)), List.of(), 0);
		assertThrows(IllegalArgumentException.class, () -> GearRolls.merge(state, pool));
	}

	@Test
	void rerollValuesKeepsChannelsAndTiers() {
		Pool pool = samplePool();
		Rules rules = sampleRules();
		State before = GearRolls.roll(pool, rules, 42L);
		State after = GearRolls.reroll(before, pool, rules, Mode.VALUES, 7L);

		assertEquals(before.points().size(), after.points().size());
		for (int index = 0; index < before.points().size(); index++) {
			Point old = before.points().get(index);
			Point now = after.points().get(index);
			assertEquals(old.channel(), now.channel());
			assertEquals(old.rangeIndex(), now.rangeIndex());
			assertPointMatchesPool(pool, now);
		}
		assertNotEquals(before.points(), after.points(), "VALUES must re-sample the values");
		assertEquals(1, after.rerolls());
		assertEquals(before, GearRolls.roll(pool, rules, 42L), "the input state must not mutate");
	}

	@Test
	void rerollTypesKeepsTheTierWhileFullRepicksIt() {
		Pool pool = new Pool(16, 16, 1, List.of(
				new Choice(1, List.of(new Range(1.0, 2.0), new Range(2.0, 3.0),
						new Range(3.0, 4.0))),
				new Choice(2, List.of(new Range(10.0, 20.0), new Range(20.0, 30.0),
						new Range(30.0, 40.0)))));
		List<Point> points = new ArrayList<>();
		for (int index = 0; index < 16; index++) {
			points.add(new Point(1, 0, 1.5));
		}
		State state = new State(points, List.of(1440), 0);
		Rules rules = new Rules(new double[] {1.0, 1.0, 1.0}, 0.5, 2.0);

		State types = GearRolls.reroll(state, pool, rules, Mode.TYPES, 11L);
		assertTrue(types.points().stream().allMatch(point -> point.rangeIndex() == 0),
				"TYPES keeps the old tier index");
		State full = GearRolls.reroll(state, pool, rules, Mode.FULL, 11L);
		assertTrue(full.points().stream().anyMatch(point -> point.rangeIndex() != 0),
				"FULL repicks the tier");
		for (Point point : types.points()) {
			assertPointMatchesPool(pool, point);
		}
		for (Point point : full.points()) {
			assertPointMatchesPool(pool, point);
		}
		assertEquals(1, full.rerolls());
		assertEquals(List.of(1440), full.upgradeParts());
	}

	@Test
	void rerollIncrementsTheCountAndKeepsUpgrades() {
		Pool pool = samplePool();
		Rules rules = sampleRules();
		State before = new State(List.of(new Point(1, 0, 0.015)), List.of(1440, 1441), 4);
		State after = GearRolls.reroll(before, pool, rules, Mode.VALUES, 3L);
		assertEquals(5, after.rerolls());
		assertEquals(List.of(1440, 1441), after.upgradeParts());
		assertEquals(4, before.rerolls());
	}

	@Test
	void rerollBonusGrowsAndIsCapped() {
		Rules rules = new Rules(new double[] {1.0}, 0.25, 2.0);
		assertEquals(0.0, GearRolls.rerollBonus(0, rules));
		assertEquals(0.25, GearRolls.rerollBonus(1, rules));
		assertEquals(2.0, GearRolls.rerollBonus(8, rules));
		assertEquals(2.0, GearRolls.rerollBonus(1_000_000, rules));
	}

	@Test
	void upgradeAddsPartsUpToTheTierCapAndAllowsDuplicates() {
		Pool pool = new Pool(1, 1, 3, List.of(new Choice(1, List.of(new Range(0.0, 1.0)))));
		State state = State.empty();
		State first = GearRolls.upgrade(state, pool, 1440, true);
		State second = GearRolls.upgrade(first, pool, 1440, true);
		assertEquals(List.of(1440, 1440), second.upgradeParts());
		State full = GearRolls.upgrade(second, pool, 1515, true);
		assertEquals(List.of(1440, 1440, 1515), full.upgradeParts());
		assertSame(full, GearRolls.upgrade(full, pool, 1440, true), "cap is a no-op");
		assertSame(full, GearRolls.upgrade(full, pool, 1440, false), "incompatible is a no-op");
		assertThrows(IllegalArgumentException.class,
				() -> GearRolls.upgrade(state, pool, 1439, true));
		assertThrows(IllegalArgumentException.class,
				() -> GearRolls.upgrade(state, pool, 1516, true));
	}

	@Test
	void clearUpgradesKeepsPointsAndRerolls() {
		State state = new State(List.of(new Point(1, 0, 0.01)), List.of(1440, 1515), 6);
		State cleared = GearRolls.clearUpgrades(state);
		assertTrue(cleared.upgradeParts().isEmpty());
		assertEquals(state.points(), cleared.points());
		assertEquals(6, cleared.rerolls());
		assertFalse(state.upgradeParts().isEmpty());
		assertSame(cleared, GearRolls.clearUpgrades(cleared));
	}

	@Test
	void recordsCopyTheirMutableInputs() {
		List<Range> ranges = new ArrayList<>(List.of(new Range(0.0, 1.0)));
		Choice choice = new Choice(1, ranges);
		ranges.clear();
		assertEquals(1, choice.ranges().size());

		double[] multipliers = {1.0, 1.2};
		Rules rules = new Rules(multipliers, 0.1, 1.0);
		multipliers[0] = 9.0;
		assertArrayEquals(new double[] {1.0, 1.2}, rules.multipliers());
		double[] exposed = rules.multipliers();
		exposed[1] = 9.0;
		assertArrayEquals(new double[] {1.0, 1.2}, rules.multipliers());

		List<Point> points = new ArrayList<>(List.of(new Point(1, 0, 0.01)));
		List<Integer> parts = new ArrayList<>(List.of(1440));
		State state = new State(points, parts, 0);
		points.clear();
		parts.clear();
		assertEquals(1, state.points().size());
		assertEquals(List.of(1440), state.upgradeParts());
		assertThrows(UnsupportedOperationException.class,
				() -> state.points().add(new Point(2, 0, 0.01)));
		assertThrows(UnsupportedOperationException.class, () -> state.upgradeParts().add(1441));
	}

	@Test
	void boundariesAndNonFiniteInputsAreRejected() {
		assertThrows(IllegalArgumentException.class, () -> new Range(Double.NaN, 1.0));
		assertThrows(IllegalArgumentException.class,
				() -> new Range(0.0, Double.POSITIVE_INFINITY));
		assertThrows(IllegalArgumentException.class, () -> new Range(1.0, 0.0));

		assertThrows(IllegalArgumentException.class,
				() -> new Choice(0, List.of(new Range(0.0, 1.0))));
		assertThrows(IllegalArgumentException.class,
				() -> new Choice(56, List.of(new Range(0.0, 1.0))));
		assertThrows(IllegalArgumentException.class, () -> new Choice(1, List.of()));
		assertThrows(NullPointerException.class, () -> new Choice(1, null));

		Choice choice = new Choice(1, List.of(new Range(0.0, 1.0)));
		assertThrows(IllegalArgumentException.class, () -> new Pool(-1, 1, 0, List.of(choice)));
		assertThrows(IllegalArgumentException.class, () -> new Pool(2, 1, 0, List.of(choice)));
		assertThrows(IllegalArgumentException.class, () -> new Pool(1, 1, -1, List.of(choice)));
		assertThrows(IllegalArgumentException.class, () -> new Pool(1, 1, 0, List.of()));
		assertThrows(IllegalArgumentException.class,
				() -> new Pool(1, 1, 0, List.of(choice, choice)));

		assertThrows(IllegalArgumentException.class, () -> new Rules(new double[0], 0.0, 0.0));
		assertThrows(IllegalArgumentException.class,
				() -> new Rules(new double[] {0.0}, 0.0, 0.0));
		assertThrows(IllegalArgumentException.class,
				() -> new Rules(new double[] {Double.NaN}, 0.0, 0.0));
		assertThrows(IllegalArgumentException.class,
				() -> new Rules(new double[] {1.0}, -0.1, 0.0));
		assertThrows(IllegalArgumentException.class,
				() -> new Rules(new double[] {1.0}, 0.0, -0.1));

		assertThrows(IllegalArgumentException.class, () -> new Point(0, 0, 0.0));
		assertThrows(IllegalArgumentException.class, () -> new Point(56, 0, 0.0));
		assertThrows(IllegalArgumentException.class, () -> new Point(1, -1, 0.0));
		assertThrows(IllegalArgumentException.class, () -> new Point(1, 0, Double.NaN));

		assertThrows(IllegalArgumentException.class,
				() -> new State(List.of(), List.of(1439), 0));
		assertThrows(IllegalArgumentException.class,
				() -> new State(List.of(), List.of(1516), 0));
		assertThrows(IllegalArgumentException.class, () -> new State(List.of(), List.of(), -1));
	}

	@Test
	void rerollRejectsAFullCounter() {
		State state = new State(List.of(), List.of(), Integer.MAX_VALUE);
		assertThrows(IllegalArgumentException.class,
				() -> GearRolls.reroll(state, samplePool(), sampleRules(), Mode.FULL, 1L));
	}

	@Test
	void nullArgumentsAreRejected() {
		Pool pool = samplePool();
		Rules rules = sampleRules();
		State state = GearRolls.roll(pool, rules, 1L);

		assertThrows(NullPointerException.class, () -> GearRolls.roll(null, rules, 1L));
		assertThrows(NullPointerException.class, () -> GearRolls.roll(pool, null, 1L));
		assertThrows(NullPointerException.class,
				() -> GearRolls.reroll(null, pool, rules, Mode.VALUES, 1L));
		assertThrows(NullPointerException.class,
				() -> GearRolls.reroll(state, null, rules, Mode.VALUES, 1L));
		assertThrows(NullPointerException.class,
				() -> GearRolls.reroll(state, pool, null, Mode.VALUES, 1L));
		assertThrows(NullPointerException.class,
				() -> GearRolls.reroll(state, pool, rules, null, 1L));
		assertThrows(NullPointerException.class, () -> GearRolls.upgrade(null, pool, 1440, true));
		assertThrows(NullPointerException.class, () -> GearRolls.upgrade(state, null, 1440, true));
		assertThrows(NullPointerException.class, () -> GearRolls.clearUpgrades(null));
		assertThrows(NullPointerException.class, () -> GearRolls.merge(null, pool));
		assertThrows(NullPointerException.class, () -> GearRolls.merge(state, null));
	}
}
