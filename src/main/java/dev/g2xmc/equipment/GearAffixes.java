package dev.g2xmc.equipment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * WP4 B2: per-item affix pool extraction on top of {@link GearRolls}.
 * The source maps come from the committed gear rules and keep original
 * channel ids and signed ranges. A channel drawn from the negative pool has
 * its sampled value negated; the range tier itself is never rewritten.
 * Required channels consume the point budget first and remain locked during
 * type and full rerolls. The exposed pool contains every source channel so
 * callers can reuse {@link GearRolls#upgrade} and {@link GearRolls#merge}.
 */
public final class GearAffixes {
	public record Source(
			Map<Integer, Integer> required,
			Map<Integer, Integer> positive,
			Map<Integer, Integer> negative,
			List<GearRolls.Choice> channels,
			int minPoints,
			int maxPoints,
			int maxUpgrades) {
		public Source {
			required = GearAffixes.copyWeights(required, "required");
			positive = GearAffixes.copyWeights(positive, "positive");
			negative = GearAffixes.copyWeights(negative, "negative");
			Objects.requireNonNull(channels, "channels");
			if (channels.isEmpty()) {
				throw new IllegalArgumentException("source must declare at least one channel");
			}
			channels = List.copyOf(channels);
			Set<Integer> ids = new HashSet<>();
			for (GearRolls.Choice choice : channels) {
				if (!ids.add(choice.channel())) {
					throw new IllegalArgumentException(
							"duplicate affix channel " + choice.channel() + " in source");
				}
			}
			for (Map<Integer, Integer> pool : List.of(required, positive, negative)) {
				for (int channel : pool.keySet()) {
					if (!ids.contains(channel)) {
						throw new IllegalArgumentException(
								"affix channel " + channel + " is missing from source channels");
					}
				}
			}
			if (minPoints < 0) {
				throw new IllegalArgumentException(
						"minPoints must be >= 0, was " + minPoints);
			}
			if (maxPoints < minPoints) {
				throw new IllegalArgumentException(
						"maxPoints must be >= minPoints, was " + maxPoints + " < " + minPoints);
			}
			if (maxUpgrades < 0) {
				throw new IllegalArgumentException(
						"maxUpgrades must be >= 0, was " + maxUpgrades);
			}
			if (maxPoints > 0 && required.isEmpty() && positive.isEmpty() && negative.isEmpty()) {
				throw new IllegalArgumentException(
						"source has a positive point budget but no selectable affix");
			}
		}
	}

	private record Selection(int channel, boolean negative) {
	}

	private final Source source;
	private final GearRolls.Rules rules;
	private final double negativeChance;
	private final double[] multipliers;
	private final GearRolls.Choice[] choices;
	private final GearRolls.Pool pool;

	private final Source sizes;

	// Decoded maps store size codes, not weights. A zero is a selectable
	// channel with a random tier. Both signs can reference the same channel.
	public static GearAffixes decoded(Source sizes, GearRolls.Rules rules, double negativeChance) {
		var weighted = new Source(uniform(sizes.required()), uniform(sizes.positive()), uniform(sizes.negative()),
				sizes.channels(), sizes.minPoints(), sizes.maxPoints(), sizes.maxUpgrades());
		return new GearAffixes(weighted, rules, negativeChance, sizes);
	}

	private static Map<Integer, Integer> uniform(Map<Integer, Integer> sizes) {
		Map<Integer, Integer> weights = new TreeMap<>();
		sizes.forEach((channel, size) -> {
			if (size < 0 || size > 3) throw new IllegalArgumentException("invalid range tier " + size);
			weights.put(channel, 1);
		});
		return weights;
	}

	private int tier(GearRolls.Choice choice, boolean required, boolean negative, int fallback) {
		if (sizes == null) return fallback;
		var overrides = required ? sizes.required() : negative ? sizes.negative() : sizes.positive();
		int fixed = overrides.getOrDefault(choice.channel(), 0);
		return fixed == 0 ? fallback : fixed;
	}

	public GearAffixes(Source source, GearRolls.Rules rules, double negativeChance) {
		this(source, rules, negativeChance, null);
	}

	private GearAffixes(Source source, GearRolls.Rules rules, double negativeChance, Source sizes) {
		this.sizes = sizes;
		this.source = Objects.requireNonNull(source, "source");
		if (source.maxPoints() > 0 && !hasCandidate(source.required(), source.positive(), source.negative())) {
			throw new IllegalArgumentException("empty weighted pool");
		}
		this.rules = Objects.requireNonNull(rules, "rules");
		if (!Double.isFinite(negativeChance) || negativeChance < 0.0 || negativeChance > 1.0) {
			throw new IllegalArgumentException(
					"negativeChance must be finite and within 0..1, was " + negativeChance);
		}
		this.negativeChance = negativeChance;
		this.multipliers = rules.multipliers();

		List<GearRolls.Choice> sorted = new ArrayList<>(source.channels());
		sorted.sort(Comparator.comparingInt(GearRolls.Choice::channel));
		this.pool = new GearRolls.Pool(
				source.minPoints(),
				source.maxPoints(),
				source.maxUpgrades(),
				List.copyOf(sorted));

		GearRolls.Choice[] table = new GearRolls.Choice[GearRolls.MAX_CHANNEL + 1];
		for (GearRolls.Choice choice : sorted) {
			table[choice.channel()] = choice;
		}
		this.choices = table;
	}

	/** Rolls a fresh state using required points first, then weighted pools. */
	public GearRolls.State roll(long seed) {
		Random random = new Random(seed);
		int count = pointCount(random);

		List<Integer> required = new ArrayList<>(source.required().keySet());
		if (required.size() > count) {
			shuffle(required, random);
			required = new ArrayList<>(required.subList(0, count));
		}

		List<GearRolls.Point> points = new ArrayList<>(count);
		for (int channel : required) {
			GearRolls.Choice choice = requireChoice(channel);
			int tier = tier(choice, true, false, chooseTier(random, choice, 0.0));
			points.add(sampleAt(random, choice, tier, false));
		}
		while (points.size() < count) {
			Selection selected = requireOptional(random);
			GearRolls.Choice choice = requireChoice(selected.channel());
			int tier = tier(choice, false, selected.negative(), chooseTier(random, choice, 0.0));
			points.add(sampleAt(random, choice, tier, selected.negative()));
		}
		return new GearRolls.State(points, List.of(), 0);
	}

	/** Rerolls values, types or both while retaining upgrades and required slots. */
	public GearRolls.State reroll(
			GearRolls.State state, GearRolls.Mode mode, long seed) {
		Objects.requireNonNull(state, "state");
		Objects.requireNonNull(mode, "mode");
		if (state.rerolls() == Integer.MAX_VALUE) {
			throw new IllegalArgumentException("reroll count overflow");
		}

		int rerolls = state.rerolls() + 1;
		double bonus = GearRolls.rerollBonus(rerolls, rules);
		Random random = new Random(seed);
		List<GearRolls.Point> points = new ArrayList<>(state.points().size());
		Set<Integer> locked = new HashSet<>(source.required().keySet());

		for (GearRolls.Point previous : state.points()) {
			GearRolls.Choice current = requireChoice(previous.channel());
			int currentTier = clampIndex(previous.rangeIndex(), current.ranges().size());
			boolean preserveSign = isFlipped(
					previous, current.ranges().get(currentTier));
			boolean requiredSlot = locked.remove(previous.channel());

			switch (mode) {
				case VALUES -> points.add(
						sampleAt(random, current, currentTier, preserveSign));
				case TYPES -> {
					if (requiredSlot) {
						points.add(sampleAt(random, current, currentTier, preserveSign));
					} else {
						Selection selected = requireOptional(random);
						GearRolls.Choice next = requireChoice(selected.channel());
						int nextTier = tier(next, false, selected.negative(), clampIndex(currentTier, next.ranges().size()));
						points.add(sampleAt(random, next, nextTier, selected.negative()));
					}
				}
				case FULL -> {
					if (requiredSlot) {
						int nextTier = tier(current, true, preserveSign, chooseTier(random, current, bonus));
						points.add(sampleAt(random, current, nextTier, preserveSign));
					} else {
						Selection selected = requireOptional(random);
						GearRolls.Choice next = requireChoice(selected.channel());
						int nextTier = tier(next, false, selected.negative(), chooseTier(random, next, bonus));
						points.add(sampleAt(random, next, nextTier, selected.negative()));
					}
				}
			}
		}
		return new GearRolls.State(points, state.upgradeParts(), rerolls);
	}

	/** The full source pool, reusable by GearRolls upgrade and merge. */
	public GearRolls.Pool pool() {
		return pool;
	}

	private int pointCount(Random random) {
		long span = (long) source.maxPoints() - source.minPoints();
		long offset = span == 0L ? 0L : random.nextLong(span + 1L);
		return (int) ((long) source.minPoints() + offset);
	}

	private static void shuffle(List<Integer> values, Random random) {
		for (int index = values.size() - 1; index > 0; index--) {
			int other = random.nextInt(index + 1);
			Collections.swap(values, index, other);
		}
	}

	private Selection requireOptional(Random random) {
		boolean wantsNegative = random.nextDouble() < negativeChance;
		if (wantsNegative) {
			int channel = pickWeighted(random, source.negative());
			if (channel >= 0) {
				return new Selection(channel, true);
			}
			channel = pickWeighted(random, source.positive());
			if (channel >= 0) {
				return new Selection(channel, false);
			}
		} else {
			int channel = pickWeighted(random, source.positive());
			if (channel >= 0) {
				return new Selection(channel, false);
			}
			channel = pickWeighted(random, source.negative());
			if (channel >= 0) {
				return new Selection(channel, true);
			}
		}
		throw new IllegalStateException("no weighted affix channel is available");
	}

	private static int pickWeighted(Random random, Map<Integer, Integer> weights) {
		double total = 0.0;
		for (int weight : weights.values()) {
			if (weight > 0) {
				total += weight;
			}
		}
		if (total == 0.0) {
			return -1;
		}
		double ticket = random.nextDouble() * total;
		int last = -1;
		for (Map.Entry<Integer, Integer> entry : weights.entrySet()) {
			int weight = entry.getValue();
			if (weight <= 0) {
				continue;
			}
			last = entry.getKey();
			ticket -= weight;
			if (ticket < 0.0) {
				return last;
			}
		}
		return last;
	}

	private int chooseTier(Random random, GearRolls.Choice choice, double bonus) {
		int size = choice.ranges().size();
		if (size <= 1) {
			return 0;
		}
		double[] weights = new double[size];
		double total = 0.0;
		for (int tier = 0; tier < size; tier++) {
			double base = multipliers[Math.min(tier, multipliers.length - 1)];
			weights[tier] = base * (1.0 + bonus * tier);
			if (!Double.isFinite(weights[tier]) || weights[tier] <= 0.0) {
				throw new IllegalStateException(
						"invalid tier weight " + weights[tier] + " for channel "
								+ choice.channel() + " tier " + tier);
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

	private static GearRolls.Point sampleAt(
			Random random, GearRolls.Choice choice, int tier, boolean negative) {
		GearRolls.Range range = choice.ranges().get(tier);
		double value = range.sample(random);
		if (negative && value != 0.0) {
			value = -value;
		}
		return new GearRolls.Point(choice.channel(), tier, value);
	}

	private static boolean isFlipped(
			GearRolls.Point point, GearRolls.Range range) {
		if (range.min() >= 0.0 && range.max() > 0.0) {
			return point.value() < 0.0;
		}
		if (range.max() <= 0.0 && range.min() < 0.0) {
			return point.value() > 0.0;
		}
		return point.value() < 0.0;
	}

	private GearRolls.Choice requireChoice(int channel) {
		if (channel < GearRolls.MIN_CHANNEL || channel > GearRolls.MAX_CHANNEL) {
			throw new IllegalArgumentException(
					"affix channel must be in [" + GearRolls.MIN_CHANNEL + ", "
							+ GearRolls.MAX_CHANNEL + "], was " + channel);
		}
		GearRolls.Choice choice = choices[channel];
		if (choice == null) {
			throw new IllegalArgumentException(
					"affix channel " + channel + " is not in the source");
		}
		return choice;
	}

	private static int clampIndex(int rangeIndex, int size) {
		return Math.min(rangeIndex, size - 1);
	}

	private static Map<Integer, Integer> copyWeights(
			Map<Integer, Integer> weights, String label) {
		Objects.requireNonNull(weights, label);
		TreeMap<Integer, Integer> sorted = new TreeMap<>();
		for (Map.Entry<Integer, Integer> entry : weights.entrySet()) {
			Integer channel = entry.getKey();
			Integer weight = entry.getValue();
			if (channel == null || weight == null) {
				throw new NullPointerException(label + " contains a null entry");
			}
			if (channel < GearRolls.MIN_CHANNEL || channel > GearRolls.MAX_CHANNEL) {
				throw new IllegalArgumentException(
						label + " channel must be in [" + GearRolls.MIN_CHANNEL + ", "
								+ GearRolls.MAX_CHANNEL + "], was " + channel);
			}
			if (weight < 0) {
				throw new IllegalArgumentException(
						label + " weight must be >= 0, was " + weight);
			}
			sorted.put(channel, weight);
		}
		return Collections.unmodifiableMap(sorted);
	}

	private static boolean hasCandidate(
			Map<Integer, Integer> required,
			Map<Integer, Integer> positive,
			Map<Integer, Integer> negative) {
		if (!required.isEmpty() || hasWeight(positive)) {
			return true;
		}
		return hasWeight(negative);
	}

	private static boolean hasWeight(Map<Integer, Integer> weights) {
		for (int weight : weights.values()) {
			if (weight > 0) {
				return true;
			}
		}
		return false;
	}
}
