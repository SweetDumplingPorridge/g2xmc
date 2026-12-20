package dev.g2xmc.equipment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * Pure-Java affix roll, reroll and upgrade core for the P4 equipment slice
 * (WP4 B2). No Minecraft, loader or item-stack type is referenced: the caller
 * parses the decoded range and part tables into the records below and applies
 * the returned state to its own stat or component layer.
 *
 * <p>State keeps one entry per rolled affix point because the original tables
 * roll a point budget by item level (LV0 1-2 ... LV7 12-16), and repeated hits
 * on one channel merge with a cap only for display; that is why
 * {@link #merge(State, Pool)} is separate from {@link #roll(Pool, Rules, long)}.
 *
 * <p>The original evidence does not pin the exact tier weighting or the
 * reroll-growth curve. Under D173 those two parts are the configurable MC
 * adaptation here: {@link Rules#multipliers()} is the base weight of each
 * range tier (the decoded 1.0, 1.1, 1.2, 1.3, 1.5 array), and
 * {@link Rules#rerollBonus()} adds weight to higher tiers for every reroll,
 * capped by {@link Rules#maxBonus()}. A value is always sampled inside its
 * configured {@link Range}; unit, sign and percentage adaptation stay in the
 * parser. All methods are pure and deterministic for a fixed seed.
 *
 * <p>Upgrade parts are tracked by id and cap only. The part-to-affix gain in
 * table_UG_mod is not part of this pure input, so the caller adds it when it
 * resolves the part; this class never invents that mapping.
 */
public final class GearRolls {
	public static final int MIN_CHANNEL = 1;
	public static final int MAX_CHANNEL = 55;
	public static final int MIN_PART_ID = 1440;
	public static final int MAX_PART_ID = 1515;
	/** The decoded random multiplier array, used as the base tier weights. */
	public static final List<Double> DECODED_TIER_WEIGHTS = List.of(1.0, 1.1, 1.2, 1.3, 1.5);

	private GearRolls() {
	}

	/** The three reroll modes from design section 5. */
	public enum Mode {
		/** Value only: keep channel and range tier, sample a new value. */
		VALUES,
		/** Type only: pick a new channel, keep the range tier, sample a value. */
		TYPES,
		/** Full reroll: pick a new channel and range tier, then sample a value. */
		FULL
	}

	/** One decoded value window. Bounds are inclusive and may be negative. */
	public record Range(double min, double max) {
		public Range {
			if (!Double.isFinite(min) || !Double.isFinite(max)) {
				throw new IllegalArgumentException(
						"range bounds must be finite, was " + min + ".." + max);
			}
			if (min > max) {
				throw new IllegalArgumentException(
						"range minimum must be <= maximum, was " + min + " > " + max);
			}
		}

		/** Uniform sample inside this window using the caller-supplied RNG. */
		public double sample(Random random) {
			Objects.requireNonNull(random, "random");
			double value = min + (max - min) * random.nextDouble();
			if (!Double.isFinite(value)) {
				throw new IllegalStateException("affix sample overflowed range " + this);
			}
			return value;
		}
	}

	/** One affix channel and its ordered small/normal/big value tiers. */
	public record Choice(int channel, List<Range> ranges) {
		public Choice {
			requireChannel(channel);
			Objects.requireNonNull(ranges, "ranges");
			if (ranges.isEmpty()) {
				throw new IllegalArgumentException(
						"choice " + channel + " must have at least one range");
			}
			ranges = List.copyOf(ranges);
		}

		/** Largest absolute bound, used as the merge cap for this channel. */
		public double cap() {
			double cap = 0.0;
			for (Range range : ranges) {
				cap = Math.max(cap, Math.max(Math.abs(range.min()), Math.abs(range.max())));
			}
			return cap;
		}
	}

	/** One item level's point budget, upgrade cap and allowed channels. */
	public record Pool(int minPoints, int maxPoints, int maxUpgrades, List<Choice> choices) {
		public Pool {
			if (minPoints < 0) {
				throw new IllegalArgumentException("minPoints must be >= 0, was " + minPoints);
			}
			if (maxPoints < minPoints) {
				throw new IllegalArgumentException(
						"maxPoints must be >= minPoints, was " + maxPoints + " < " + minPoints);
			}
			if (maxUpgrades < 0) {
				throw new IllegalArgumentException("maxUpgrades must be >= 0, was " + maxUpgrades);
			}
			Objects.requireNonNull(choices, "choices");
			if (choices.isEmpty()) {
				throw new IllegalArgumentException("pool must declare at least one choice");
			}
			choices = List.copyOf(choices);
			Set<Integer> channels = new HashSet<>();
			for (Choice choice : choices) {
				if (!channels.add(choice.channel())) {
					throw new IllegalArgumentException(
							"duplicate affix channel " + choice.channel() + " in pool");
				}
			}
		}

		private Choice choiceFor(int channel) {
			for (Choice choice : choices) {
				if (choice.channel() == channel) {
					return choice;
				}
			}
			return null;
		}
	}

	/** Tier weights and the reroll-growth curve (D173 configurable adaptation). */
	public record Rules(double[] multipliers, double rerollBonus, double maxBonus) {
		public Rules {
			Objects.requireNonNull(multipliers, "multipliers");
			if (multipliers.length == 0) {
				throw new IllegalArgumentException("rules must declare at least one multiplier");
			}
			for (double multiplier : multipliers) {
				if (!Double.isFinite(multiplier) || multiplier <= 0.0) {
					throw new IllegalArgumentException(
							"multipliers must be finite and > 0, found " + multiplier);
				}
			}
			requireNonNegativeFinite(rerollBonus, "rerollBonus");
			requireNonNegativeFinite(maxBonus, "maxBonus");
			multipliers = multipliers.clone();
		}

		@Override
		public double[] multipliers() {
			return multipliers.clone();
		}

		private double weightAt(int tier) {
			return multipliers[Math.min(tier, multipliers.length - 1)];
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Rules rules
					&& Arrays.equals(multipliers, rules.multipliers)
					&& Double.compare(rerollBonus, rules.rerollBonus) == 0
					&& Double.compare(maxBonus, rules.maxBonus) == 0;
		}

		@Override
		public int hashCode() {
			return 31 * (31 * Arrays.hashCode(multipliers) + Double.hashCode(rerollBonus))
					+ Double.hashCode(maxBonus);
		}

		@Override
		public String toString() {
			return "Rules[multipliers=" + Arrays.toString(multipliers)
					+ ", rerollBonus=" + rerollBonus + ", maxBonus=" + maxBonus + "]";
		}
	}

	/** One raw affix point. rangeIndex points into the channel's ranges. */
	public record Point(int channel, int rangeIndex, double value) {
		public Point {
			requireChannel(channel);
			if (rangeIndex < 0) {
				throw new IllegalArgumentException("rangeIndex must be >= 0, was " + rangeIndex);
			}
			if (!Double.isFinite(value)) {
				throw new IllegalArgumentException("affix value must be finite, was " + value);
			}
		}
	}

	/** Immutable raw gear state: per-point affixes, upgrade parts and rerolls. */
	public record State(List<Point> points, List<Integer> upgradeParts, int rerolls) {
		public State {
			Objects.requireNonNull(points, "points");
			points = List.copyOf(points);
			Objects.requireNonNull(upgradeParts, "upgradeParts");
			upgradeParts = List.copyOf(upgradeParts);
			for (int partId : upgradeParts) {
				if (partId < MIN_PART_ID || partId > MAX_PART_ID) {
					throw new IllegalArgumentException(
							"upgrade part id must be in [" + MIN_PART_ID + ", " + MAX_PART_ID
									+ "], was " + partId);
				}
			}
			if (rerolls < 0) {
				throw new IllegalArgumentException("rerolls must be >= 0, was " + rerolls);
			}
		}

		public static State empty() {
			return new State(List.of(), List.of(), 0);
		}

		/** Alias for {@link #upgradeParts()}. */
		public List<Integer> upgrades() {
			return upgradeParts;
		}

		/** Alias for {@link #rerolls()}. */
		public int rerollCount() {
			return rerolls;
		}
	}

	/** One channel after repeated hits are summed and capped. */
	public record Merged(int channel, double value) {
		public Merged {
			requireChannel(channel);
			if (!Double.isFinite(value)) {
				throw new IllegalArgumentException("merged affix value must be finite, was " + value);
			}
		}
	}

	/** Rolls a fresh gear state with the configured point budget. */
	public static State roll(Pool pool, Rules rules, long seed) {
		Objects.requireNonNull(pool, "pool");
		Objects.requireNonNull(rules, "rules");
		Random random = new Random(seed);
		long span = (long) pool.maxPoints() - pool.minPoints();
		int count = pool.minPoints() + (span == 0L ? 0 : (int) random.nextLong(span + 1L));
		List<Point> points = new ArrayList<>(count);
		for (int index = 0; index < count; index++) {
			Choice choice = pool.choices().get(nextIndex(random, pool.choices().size()));
			int rangeIndex = chooseTier(random, choice, rules, 0.0);
			Range range = choice.ranges().get(rangeIndex);
			points.add(new Point(choice.channel(), rangeIndex, range.sample(random)));
		}
		return new State(points, List.of(), 0);
	}

	/** Applies one of the three design reroll modes without mutating the input. */
	public static State reroll(State state, Pool pool, Rules rules, Mode mode, long seed) {
		Objects.requireNonNull(state, "state");
		Objects.requireNonNull(pool, "pool");
		Objects.requireNonNull(rules, "rules");
		Objects.requireNonNull(mode, "mode");
		if (state.rerolls() == Integer.MAX_VALUE) {
			throw new IllegalArgumentException("reroll count overflow");
		}
		int rerolls = state.rerolls() + 1;
		double bonus = rerollBonus(rerolls, rules);
		Random random = new Random(seed);
		List<Point> points = new ArrayList<>(state.points().size());
		for (Point previous : state.points()) {
			switch (mode) {
				case VALUES -> {
					Choice choice = requireChoice(pool, previous.channel());
					int rangeIndex = clampIndex(previous.rangeIndex(), choice.ranges().size());
					Range range = choice.ranges().get(rangeIndex);
					points.add(new Point(previous.channel(), rangeIndex, range.sample(random)));
				}
				case TYPES -> {
					Choice choice = pool.choices().get(nextIndex(random, pool.choices().size()));
					int rangeIndex = clampIndex(previous.rangeIndex(), choice.ranges().size());
					Range range = choice.ranges().get(rangeIndex);
					points.add(new Point(choice.channel(), rangeIndex, range.sample(random)));
				}
				case FULL -> {
					Choice choice = pool.choices().get(nextIndex(random, pool.choices().size()));
					int rangeIndex = chooseTier(random, choice, rules, bonus);
					Range range = choice.ranges().get(rangeIndex);
					points.add(new Point(choice.channel(), rangeIndex, range.sample(random)));
				}
			}
		}
		return new State(points, state.upgradeParts(), rerolls);
	}

	/** Effective tier bonus: reroll count times the rule, capped by maxBonus. */
	public static double rerollBonus(int rerollCount, Rules rules) {
		Objects.requireNonNull(rules, "rules");
		if (rerollCount < 0) {
			throw new IllegalArgumentException("rerollCount must be >= 0, was " + rerollCount);
		}
		return Math.min(rerollCount * rules.rerollBonus(), rules.maxBonus());
	}

	/** Adds one upgrade part when compatible and below the tier's cap. */
	public static State upgrade(State state, Pool pool, int partId, boolean compatible) {
		Objects.requireNonNull(state, "state");
		Objects.requireNonNull(pool, "pool");
		if (partId < MIN_PART_ID || partId > MAX_PART_ID) {
			throw new IllegalArgumentException(
					"upgrade part id must be in [" + MIN_PART_ID + ", " + MAX_PART_ID
							+ "], was " + partId);
		}
		if (!compatible || state.upgradeParts().size() >= pool.maxUpgrades()) {
			return state;
		}
		List<Integer> parts = new ArrayList<>(state.upgradeParts());
		parts.add(partId);
		return new State(state.points(), parts, state.rerolls());
	}

	/** Clears the accumulated upgrade parts, keeping points and reroll count. */
	public static State clearUpgrades(State state) {
		Objects.requireNonNull(state, "state");
		if (state.upgradeParts().isEmpty()) {
			return state;
		}
		return new State(state.points(), List.of(), state.rerolls());
	}

	/** Sums repeated channels and caps each channel at its largest bound. */
	public static List<Merged> merge(State state, Pool pool) {
		Objects.requireNonNull(state, "state");
		Objects.requireNonNull(pool, "pool");
		Map<Integer, Double> sums = new TreeMap<>();
		for (Point point : state.points()) {
			requireChoice(pool, point.channel());
			double sum = sums.getOrDefault(point.channel(), 0.0) + point.value();
			if (!Double.isFinite(sum)) {
				throw new IllegalStateException(
						"merged affix overflowed channel " + point.channel());
			}
			sums.put(point.channel(), sum);
		}
		List<Merged> merged = new ArrayList<>(sums.size());
		for (Map.Entry<Integer, Double> entry : sums.entrySet()) {
			Choice choice = requireChoice(pool, entry.getKey());
			double cap = choice.cap();
			double value = entry.getValue();
			if (value > cap) {
				value = cap;
			} else if (value < -cap) {
				value = -cap;
			}
			merged.add(new Merged(entry.getKey(), value));
		}
		return List.copyOf(merged);
	}

	private static Choice requireChoice(Pool pool, int channel) {
		Choice choice = pool.choiceFor(channel);
		if (choice == null) {
			throw new IllegalArgumentException("affix channel " + channel + " is not in the pool");
		}
		return choice;
	}

	private static int clampIndex(int rangeIndex, int size) {
		return Math.min(rangeIndex, size - 1);
	}

	private static int nextIndex(Random random, int size) {
		return size <= 1 ? 0 : random.nextInt(size);
	}

	private static int chooseTier(Random random, Choice choice, Rules rules, double bonus) {
		int size = choice.ranges().size();
		if (size <= 1) {
			return 0;
		}
		double[] weights = new double[size];
		double total = 0.0;
		for (int tier = 0; tier < size; tier++) {
			weights[tier] = rules.weightAt(tier) * (1.0 + bonus * tier);
			if (!Double.isFinite(weights[tier]) || weights[tier] <= 0.0) {
				throw new IllegalStateException("invalid tier weight " + weights[tier]
						+ " for channel " + choice.channel() + " tier " + tier);
			}
			total += weights[tier];
			if (!Double.isFinite(total)) {
				throw new IllegalStateException(
						"tier weight overflow for channel " + choice.channel());
			}
		}
		double roll = random.nextDouble() * total;
		for (int tier = 0; tier < size; tier++) {
			if (roll < weights[tier]) {
				return tier;
			}
			roll -= weights[tier];
		}
		return size - 1;
	}

	private static void requireChannel(int channel) {
		if (channel < MIN_CHANNEL || channel > MAX_CHANNEL) {
			throw new IllegalArgumentException(
					"affix channel must be in [" + MIN_CHANNEL + ", " + MAX_CHANNEL
							+ "], was " + channel);
		}
	}

	private static void requireNonNegativeFinite(double value, String name) {
		if (!Double.isFinite(value) || value < 0.0) {
			throw new IllegalArgumentException(name + " must be finite and >= 0, was " + value);
		}
	}
}
