package dev.g2xmc.noise;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * The default model: {@code radius = loudness x per-kind weight x 8}, capped.
 *
 * <p>These are the numbers the placeholder {@code NoiseBus.radius} used, kept
 * bit-identical so S5 does not rebalance anything on its way in: a light pistol
 * shot ({@code noise = 1.0}, weight {@code 1.4}) still puts an 11.2-block radius
 * on the map, a reload ({@code 0.5}, weight {@code 0.6}) 2.4 blocks. The single
 * new number is {@link NoiseKind#EXPLOSION}, which had no placeholder value
 * because no explosion emitted noise before S5 (authored anchor: {@code 2.5} →
 * 20 blocks at loudness {@code 1.0}).
 *
 * <p><b>Why a table and not a switch.</b> A model is meant to be replaced or
 * tuned; the weights are a constructor argument, so a test can build the
 * "everything is twice as loud" model, and a future balancing pass can install a
 * different table without editing a {@code switch} in the hot path. As of S6-2
 * ({@code DECISIONS D101}) the three numbers the radius depends on — the weight
 * table, {@code blocksPerLoudness} and the {@code maxRadius} ceiling — are all
 * constructor inputs and are built from the {@code noise} section of the server
 * config. The no-argument-style constructor {@link #WeightedNoiseModel(Map)}
 * keeps the shipped 8 / 128 defaults, so existing callers are unchanged.
 *
 * <p><b>The radius ceiling.</b> {@link #MAX_RADIUS} is the one bound the emitters
 * do not have to know about. A legal event may still be absurd (a datapack or a
 * future skill with loudness {@code 1e308}); without the ceiling the product
 * would be {@code Infinity}, and an infinite radius would silently mean "every
 * infected in the level hears this". {@code 128} blocks is far beyond any
 * authored value (the loudest, an explosion, is 20) while staying finite. The
 * server config clamps its {@code noise.maxRadius} to this same ceiling so a
 * mis-edited file cannot disable the bound; the constructor also refuses a
 * ceiling above {@link #MAX_RADIUS} so the invariant holds for every instance.
 */
public final class WeightedNoiseModel implements NoiseModel {
	/** Blocks per unit of loudness; the placeholder model's own constant. */
	public static final double BLOCKS_PER_LOUDNESS = 8.0;

	/** Hard ceiling on a resolved radius; see the class comment. */
	public static final double MAX_RADIUS = 128.0;

	/** The weights of the shipped model, per kind (see the class comment). */
	public static final Map<NoiseKind, Double> DEFAULT_WEIGHTS = Map.of(
			NoiseKind.FIRE, 1.4,
			NoiseKind.RELOAD, 0.6,
			NoiseKind.MOVE, 0.5,
			NoiseKind.BLOCK, 0.8,
			NoiseKind.SKILL, 1.0,
			NoiseKind.HURT, 0.7,
			NoiseKind.EXPLOSION, 2.5);

	/** The shipped model instance at the default 8 / 128 settings. */
	public static final WeightedNoiseModel DEFAULT = new WeightedNoiseModel(DEFAULT_WEIGHTS,
			BLOCKS_PER_LOUDNESS, MAX_RADIUS);

	private final Map<NoiseKind, Double> weights;
	private final double blocksPerLoudness;
	private final double maxRadius;

	/**
	 * Builds a model with the shipped 8 blocks-per-loudness and 128 ceiling.
	 *
	 * @param weights one weight per {@link NoiseKind}, finite and {@code > 0}
	 * @throws IllegalArgumentException when a kind has no weight or its weight is
	 *                                  not a finite positive number
	 */
	public WeightedNoiseModel(Map<NoiseKind, Double> weights) {
		this(weights, BLOCKS_PER_LOUDNESS, MAX_RADIUS);
	}

	/**
	 * Builds a configured model.
	 *
	 * @param weights          one weight per {@link NoiseKind}, finite and {@code > 0}
	 * @param blocksPerLoudness finite and {@code > 0}
	 * @param maxRadius         finite, {@code > 0} and at most {@link #MAX_RADIUS}
	 * @throws IllegalArgumentException when any of the three breaks its contract
	 */
	public WeightedNoiseModel(Map<NoiseKind, Double> weights, double blocksPerLoudness,
			double maxRadius) {
		Objects.requireNonNull(weights, "a model needs weights");
		Map<NoiseKind, Double> validated = new EnumMap<>(NoiseKind.class);
		for (NoiseKind kind : NoiseKind.values()) {
			Double weight = weights.get(kind);
			if (weight == null) {
				throw new IllegalArgumentException("noise model has no weight for " + kind
						+ "; every kind needs one so a new kind cannot fall through to a default");
			}
			if (!Double.isFinite(weight) || weight <= 0.0) {
				throw new IllegalArgumentException("noise weight for " + kind + " is " + weight
						+ ", must be finite and > 0");
			}
			validated.put(kind, weight);
		}
		if (!Double.isFinite(blocksPerLoudness) || blocksPerLoudness <= 0.0) {
			throw new IllegalArgumentException("noise blocksPerLoudness must be finite and > 0, was "
					+ blocksPerLoudness);
		}
		if (!Double.isFinite(maxRadius) || maxRadius <= 0.0 || maxRadius > MAX_RADIUS) {
			throw new IllegalArgumentException("noise maxRadius must be finite, > 0 and <= "
					+ MAX_RADIUS + ", was " + maxRadius);
		}
		this.weights = Map.copyOf(validated);
		this.blocksPerLoudness = blocksPerLoudness;
		this.maxRadius = maxRadius;
	}

	/** The weight this model gives {@code kind}. */
	public double weight(NoiseKind kind) {
		Objects.requireNonNull(kind, "kind");
		return weights.get(kind);
	}

	/** Blocks per unit of loudness in this model. */
	public double blocksPerLoudness() {
		return blocksPerLoudness;
	}

	/** The hard radius ceiling in blocks for this model. */
	public double maxRadius() {
		return maxRadius;
	}

	/**
	 * {@code base x factor}. The factor is exactly {@code 1.0} for a gun with no
	 * muzzle attachment and IEEE-754 multiplication by {@code 1.0} is exact, so an
	 * unattached shot resolves to the same loudness it had before S4 existed.
	 */
	@Override
	public double loudness(NoiseEvent event) {
		return event.baseLoudness() * event.multiplier();
	}

	@Override
	public double radius(NoiseEvent event) {
		double scaled = loudness(event) * weight(event.kind()) * blocksPerLoudness;
		// `Math.min` also turns an infinite product into the ceiling, which is the
		// point: the bound must survive a legal-but-absurd loudness.
		return Math.min(maxRadius, scaled);
	}
}
