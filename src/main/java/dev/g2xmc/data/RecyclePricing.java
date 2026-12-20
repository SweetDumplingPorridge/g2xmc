package dev.g2xmc.data;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

/**
 * Deterministic MC recycle pricing adaptation over the formal raw recycle table
 * (D136/D144/D150).
 *
 * <p>{@link #defaultAmount(FormalRecycleTable.Entry)} is the startup/registration
 * policy: it rounds the D150 candidate (equipment original quality enum ->
 * bullet base x raw x 1.05; non-equipment direct raw) half-up to a positive long
 * with a minimum of 1. The original tables do not define integer output or a
 * rounding rule, so this quantization and nonzero floor are an authored MC
 * adaptation, not decoded original behaviour.
 *
 * <p>{@link #quote(FormalRecycleTable.Entry, double)} maps a caller-supplied
 * deterministic unit sample in [0, 1] over the configured random window for
 * later workstation settlement. The resource separates the original-derived
 * formula ({@code source_formula}) from the configurable MC policy
 * ({@code mc_adaptation}); {@link Quote#sourceDeviation()} reports whether the
 * active formula knobs differ from source evidence, while half-up rounding and
 * the nonzero minimum are always the authored default policy. Non-equipment
 * rows use factor 1.0 by default so the random-window midpoint stays the D150
 * direct raw candidate (for example misc 771 = 450); the export workbook script
 * applies 1.05 to every disassembly band, so choosing that factor here is an
 * explicit configured deviation. Registration uses the configured base value.
 * The quote API remains separate from settlement.
 */
public final class RecyclePricing {
	public static final String RESOURCE = "data/g2xmc/gameplay/recycle_pricing.json";
	public static final double SOURCE_RANDOM_MIN = 0.8;
	public static final double SOURCE_RANDOM_MAX = 1.2;
	public static final double SOURCE_EQUIPMENT_FACTOR = 1.05;
	public static final double SOURCE_NON_EQUIPMENT_FACTOR = 1.0;
	public static final String ROUNDING_HALF_UP = "half_up";
	public static final long DEFAULT_MINIMUM_AMOUNT = 1L;
	/** Integers above this are not exactly representable as doubles. */
	public static final long MAX_EXACT_AMOUNT = 9_007_199_254_740_991L;

	private static final Set<String> ROOT_KEYS = Set.of(
			"schema", "source", "note", "source_formula", "mc_adaptation");
	private static final Set<String> SOURCE_FORMULA_KEYS = Set.of(
			"random_min", "random_max", "equipment_factor", "non_equipment_factor");
	private static final Set<String> ADAPTATION_KEYS = Set.of(
			"rounding", "minimum_amount",
			"random_min", "random_max", "equipment_factor", "non_equipment_factor");

	/**
	 * Validated active pricing policy. Formula knobs are compared against the
	 * decoded/source-derived constants; rounding and the minimum amount are the
	 * authored MC adaptation policy.
	 */
	public record Policy(
			double randomMin,
			double randomMax,
			double equipmentFactor,
			double nonEquipmentFactor,
			String rounding,
			long minimumAmount) {
		public Policy {
			requirePositiveFinite(randomMin, "random_min");
			requirePositiveFinite(randomMax, "random_max");
			if (randomMin > randomMax) {
				throw new IllegalArgumentException(
						"random_min must be <= random_max, was " + randomMin + " > " + randomMax);
			}
			requirePositiveFinite(equipmentFactor, "equipment_factor");
			requirePositiveFinite(nonEquipmentFactor, "non_equipment_factor");
			if (!ROUNDING_HALF_UP.equals(rounding)) {
				throw new IllegalArgumentException("unsupported recycle rounding " + rounding);
			}
			if (minimumAmount < 1L) {
				throw new IllegalArgumentException(
						"minimum_amount must be >= 1, was " + minimumAmount);
			}
			if (minimumAmount > MAX_EXACT_AMOUNT) {
				throw new IllegalArgumentException(
						"minimum_amount overflows safe integer range, was " + minimumAmount);
			}
		}

		/**
		 * True when any configured formula knob differs from the source-derived
		 * values. Rounding and the nonzero minimum are default policy, not source
		 * deviation.
		 */
		public boolean deviatesFromSource() {
			return Double.compare(randomMin, SOURCE_RANDOM_MIN) != 0
					|| Double.compare(randomMax, SOURCE_RANDOM_MAX) != 0
					|| Double.compare(equipmentFactor, SOURCE_EQUIPMENT_FACTOR) != 0
					|| Double.compare(nonEquipmentFactor, SOURCE_NON_EQUIPMENT_FACTOR) != 0;
		}
	}

	/**
	 * Pure range quote for later settlement.
	 *
	 * @param min            adapted lower bound (half-up rounded, nonzero minimum)
	 * @param max            adapted upper bound (half-up rounded, nonzero minimum)
	 * @param amount         adapted amount selected by the unit sample
	 * @param rawMin         unrounded lower bound from the configured formula
	 * @param rawMax         unrounded upper bound from the configured formula
	 * @param sourceDeviation whether the configured formula knobs differ from
	 *                        source evidence (default policy rounding/minimum is
	 *                        separate and always applied)
	 */
	public record Quote(long min, long max, long amount,
			double rawMin, double rawMax, boolean sourceDeviation) {
		public Quote {
			if (!Double.isFinite(rawMin) || !Double.isFinite(rawMax)
					|| rawMin <= 0.0 || rawMin > rawMax) {
				throw new IllegalArgumentException(
						"invalid raw recycle quote range " + rawMin + ".." + rawMax);
			}
			if (min < 1L || max < min) {
				throw new IllegalArgumentException(
						"invalid adapted recycle quote range " + min + ".." + max);
			}
			if (amount < min || amount > max) {
				throw new IllegalArgumentException(
						"recycle quote amount " + amount + " is outside " + min + ".." + max);
			}
		}
	}

	private static final Policy CURRENT = loadResource();

	private RecyclePricing() {
	}

	/** The shipped validated pricing policy. */
	public static Policy policy() {
		return CURRENT;
	}

	/**
	 * Deterministic startup/registration amount: D150 candidate rounded half-up
	 * to a positive long with a minimum of 1. This is an explicit MC adaptation
	 * for missing original integer/rounding evidence; it does not roll random
	 * values and does not touch the workstation.
	 */
	public static long defaultAmount(FormalRecycleTable.Entry entry) {
		Objects.requireNonNull(entry, "entry");
		double candidate = baseValue(entry, CURRENT);
		return adaptAmount(candidate, CURRENT.minimumAmount(),
				"default recycle amount for " + entry.key());
	}

	/** Quotes with the shipped policy. */
	public static Quote quote(FormalRecycleTable.Entry entry, double unitSample) {
		return quote(entry, CURRENT, unitSample);
	}

	/**
	 * Pure interval quote for a deterministic unit sample in [0, 1]. The sample
	 * is supplied by the caller (for example from a seeded settlement roll); no
	 * RNG, player, world or workstation state is read or mutated here.
	 */
	public static Quote quote(FormalRecycleTable.Entry entry, Policy policy, double unitSample) {
		Objects.requireNonNull(entry, "entry");
		Objects.requireNonNull(policy, "policy");
		if (!Double.isFinite(unitSample) || unitSample < 0.0 || unitSample > 1.0) {
			throw new IllegalArgumentException(
					"recycle unit sample must be finite and in [0, 1], was " + unitSample);
		}
		double base = baseValue(entry, policy);
		double rawMin = finiteProduct(base, policy.randomMin(), "recycle raw minimum");
		double rawMax = finiteProduct(base, policy.randomMax(), "recycle raw maximum");
		if (rawMin > rawMax) {
			throw new IllegalStateException(
					"recycle raw range is inverted: " + rawMin + " > " + rawMax);
		}
		long min = adaptAmount(rawMin, policy.minimumAmount(),
				"recycle quote minimum for " + entry.key());
		long max = adaptAmount(rawMax, policy.minimumAmount(),
				"recycle quote maximum for " + entry.key());
		double sampled;
		if (unitSample == 0.0) {
			sampled = rawMin;
		} else if (unitSample == 1.0) {
			sampled = rawMax;
		} else {
			sampled = rawMin + (rawMax - rawMin) * unitSample;
		}
		if (!Double.isFinite(sampled)) {
			throw new IllegalStateException(
					"recycle sampled value is non-finite (overflow), was " + sampled);
		}
		long amount = adaptAmount(sampled, policy.minimumAmount(),
				"recycle quote amount for " + entry.key());
		return new Quote(min, max, amount, rawMin, rawMax, policy.deviatesFromSource());
	}

	private static double baseValue(FormalRecycleTable.Entry entry, Policy policy) {
		if (!entry.section().equals("equipment")) {
			return finiteProduct(entry.raw(), policy.nonEquipmentFactor(),
					"non-equipment recycle base for " + entry.key());
		}
		FormalPriceBases.Tier tier = FormalPriceBases.current().tier(entry.qualityEnum());
		if (tier == null) {
			throw new IllegalStateException(
					"no price base for equipment recycle quality enum " + entry.qualityEnum());
		}
		double candidate = finiteProduct(tier.bulletBase(), entry.raw(),
				"equipment recycle candidate for " + entry.key());
		return finiteProduct(candidate, policy.equipmentFactor(),
				"equipment recycle factor for " + entry.key());
	}

	private static long adaptAmount(double value, long minimumAmount, String context) {
		if (!Double.isFinite(value)) {
			throw new IllegalStateException(context + " is non-finite (overflow), was " + value);
		}
		if (value < 0.0) {
			throw new IllegalStateException(context + " must not be negative, was " + value);
		}
		if (value > MAX_EXACT_AMOUNT) {
			throw new IllegalStateException(
					context + " exceeds safe integer range (overflow), was " + value);
		}
		long rounded = Math.round(value);
		return Math.max(minimumAmount, rounded);
	}

	private static double finiteProduct(double left, double right, String context) {
		double product = left * right;
		if (!Double.isFinite(product)) {
			throw new IllegalStateException(context + " is non-finite (overflow), was " + product);
		}
		return product;
	}

	private static double requirePositiveFinite(double value, String field) {
		if (!Double.isFinite(value) || value <= 0.0) {
			throw new IllegalArgumentException(field + " must be finite and > 0, was " + value);
		}
		return value;
	}

	private static Policy loadResource() {
		InputStream stream = RecyclePricing.class.getClassLoader().getResourceAsStream(RESOURCE);
		if (stream == null) {
			throw new IllegalStateException("missing formal recycle pricing resource " + RESOURCE);
		}
		try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
			JsonElement root = JsonParser.parseReader(reader);
			if (!root.isJsonObject()) {
				throw new IllegalStateException("recycle pricing resource must be an object");
			}
			return parse(root.getAsJsonObject());
		} catch (IOException failure) {
			throw new IllegalStateException(
					"cannot read formal recycle pricing resource " + RESOURCE, failure);
		}
	}

	/**
	 * Strict parser for {@code recycle_pricing.json}: schema 1, source-formula
	 * constants must match evidence, and adaptation values must be finite,
	 * positive/in-range with exact integer types and no unknown policy keys.
	 */
	public static Policy parse(JsonObject root) {
		Objects.requireNonNull(root, "root");
		rejectUnknownKeys(root, "recycle pricing table", ROOT_KEYS);
		if (requiredInt(root, "schema", "recycle pricing table") != 1) {
			throw new IllegalStateException("unsupported recycle pricing schema");
		}

		JsonObject sourceFormula = requiredObject(root, "source_formula", "recycle pricing table");
		rejectUnknownKeys(sourceFormula, "recycle pricing source_formula", SOURCE_FORMULA_KEYS);
		requireSourceConstant(sourceFormula, "random_min", SOURCE_RANDOM_MIN);
		requireSourceConstant(sourceFormula, "random_max", SOURCE_RANDOM_MAX);
		requireSourceConstant(sourceFormula, "equipment_factor", SOURCE_EQUIPMENT_FACTOR);
		requireSourceConstant(sourceFormula, "non_equipment_factor", SOURCE_NON_EQUIPMENT_FACTOR);

		JsonObject adaptation = requiredObject(root, "mc_adaptation", "recycle pricing table");
		rejectUnknownKeys(adaptation, "recycle pricing mc_adaptation", ADAPTATION_KEYS);
		return new Policy(
				requiredFiniteDouble(adaptation, "random_min", "recycle pricing mc_adaptation"),
				requiredFiniteDouble(adaptation, "random_max", "recycle pricing mc_adaptation"),
				requiredFiniteDouble(adaptation, "equipment_factor", "recycle pricing mc_adaptation"),
				requiredFiniteDouble(adaptation, "non_equipment_factor", "recycle pricing mc_adaptation"),
				requiredString(adaptation, "rounding", "recycle pricing mc_adaptation"),
				requiredLong(adaptation, "minimum_amount", "recycle pricing mc_adaptation"));
	}

	private static void requireSourceConstant(JsonObject row, String key, double expected) {
		double actual = requiredFiniteDouble(row, key, "recycle pricing source_formula");
		if (Double.compare(actual, expected) != 0) {
			throw new IllegalStateException("recycle pricing source_formula " + key
					+ " must match source evidence " + expected + ", was " + actual);
		}
	}

	private static void rejectUnknownKeys(JsonObject row, String owner, Set<String> allowed) {
		for (String key : row.keySet()) {
			if (!allowed.contains(key)) {
				throw new IllegalStateException(owner + " has unknown key " + key);
			}
		}
	}

	private static JsonObject requiredObject(JsonObject row, String key, String owner) {
		if (!row.has(key) || row.get(key).isJsonNull() || !row.get(key).isJsonObject()) {
			throw new IllegalStateException(owner + " is missing object " + key);
		}
		return row.getAsJsonObject(key);
	}

	private static String requiredString(JsonObject row, String key, String owner) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive() || !row.get(key).getAsJsonPrimitive().isString()) {
			throw new IllegalStateException(owner + " is missing string " + key);
		}
		String value = row.get(key).getAsString();
		if (value.isBlank()) {
			throw new IllegalStateException(owner + " has blank string " + key);
		}
		return value;
	}

	private static JsonPrimitive requiredNumber(JsonObject row, String key, String owner) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive() || !row.get(key).getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(owner + " is missing numeric " + key);
		}
		return row.get(key).getAsJsonPrimitive();
	}

	private static int requiredInt(JsonObject row, String key, String owner) {
		JsonPrimitive primitive = requiredNumber(row, key, owner);
		try {
			return primitive.getAsBigDecimal().intValueExact();
		} catch (ArithmeticException | NumberFormatException failure) {
			throw new IllegalStateException(owner + " has invalid integer " + key, failure);
		}
	}

	private static long requiredLong(JsonObject row, String key, String owner) {
		JsonPrimitive primitive = requiredNumber(row, key, owner);
		try {
			return primitive.getAsBigDecimal().longValueExact();
		} catch (ArithmeticException | NumberFormatException failure) {
			throw new IllegalStateException(owner + " has invalid integer " + key, failure);
		}
	}

	private static double requiredFiniteDouble(JsonObject row, String key, String owner) {
		double value = requiredNumber(row, key, owner).getAsDouble();
		if (!Double.isFinite(value)) {
			throw new IllegalStateException(owner + " " + key + " must be finite, was " + value);
		}
		return value;
	}
}
