package dev.g2xmc.data;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.equipment.EquipmentQuality;
import net.minecraft.util.RandomSource;

/**
 * Formal six-tier quality drop weights from
 * {@code data/g2xmc/gameplay/quality_weights.json} (D138).
 *
 * <p>The values are the decoded {@code table_loot_LV_random} rows kept as raw
 * float weights. This class only loads/validates the table and offers a pure
 * fixed-seed draw prototype; no drop table, per-cohort mapping, level gate,
 * pity rule or item generation is wired here.
 */
public final class FormalQualityWeights {
	public static final String RESOURCE = "data/g2xmc/gameplay/quality_weights.json";
	public static final double SUM_TOLERANCE = 1e-5;

	public record Weight(EquipmentQuality quality, int code, String sourceId, double weight) {
		public Weight {
			Objects.requireNonNull(quality, "quality");
			if (code != quality.code()) {
				throw new IllegalArgumentException(
						"quality weight code " + code + " does not match " + quality.id()
								+ " (" + quality.code() + ")");
			}
			if (sourceId == null || sourceId.isBlank()) {
				throw new IllegalArgumentException("quality weight source id must not be blank");
			}
			if (!Double.isFinite(weight) || weight <= 0.0) {
				throw new IllegalArgumentException(
						"quality weight must be finite and > 0, was " + weight);
			}
		}
	}

	private static final FormalQualityWeights DEFAULT = loadResource();

	private final Map<EquipmentQuality, Weight> byQuality;
	private final List<Weight> ordered;
	private final double totalWeight;

	private FormalQualityWeights(Map<EquipmentQuality, Weight> byQuality, List<Weight> ordered,
			double totalWeight) {
		this.byQuality = Collections.unmodifiableMap(new LinkedHashMap<>(byQuality));
		this.ordered = List.copyOf(ordered);
		this.totalWeight = totalWeight;
	}

	public static FormalQualityWeights current() {
		return DEFAULT;
	}

	public List<Weight> weights() {
		return ordered;
	}

	public Weight weight(EquipmentQuality quality) {
		return byQuality.get(Objects.requireNonNull(quality, "quality"));
	}

	public double totalWeight() {
		return totalWeight;
	}

	/** Pure fixed-seed draw from the decoded weights; no item/drop state is touched. */
	public EquipmentQuality roll(long seed) {
		RandomSource random = RandomSource.create(seed);
		double ticket = random.nextDouble() * totalWeight;
		for (Weight weight : ordered) {
			ticket -= weight.weight();
			if (ticket < 0.0) {
				return weight.quality();
			}
		}
		return ordered.get(ordered.size() - 1).quality();
	}

	private static FormalQualityWeights loadResource() {
		InputStream stream = FormalQualityWeights.class.getClassLoader().getResourceAsStream(RESOURCE);
		if (stream == null) {
			throw new IllegalStateException("missing formal quality weights resource " + RESOURCE);
		}
		try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
			return parse(JsonParser.parseReader(reader).getAsJsonObject());
		} catch (IOException failure) {
			throw new IllegalStateException("cannot read formal quality weights resource " + RESOURCE, failure);
		}
	}

	/** Strict parser: all six decoded tiers exactly once, codes 0..5 and weights summing to 1. */
	public static FormalQualityWeights parse(JsonObject root) {
		Objects.requireNonNull(root, "root");
		int schema = requiredInt(root, "schema", "quality weights table");
		if (schema != 1) {
			throw new IllegalStateException("unsupported quality weights schema");
		}
		if (!root.has("weights") || !root.get("weights").isJsonArray()) {
			throw new IllegalStateException("quality weights must be an array");
		}
		JsonArray array = root.getAsJsonArray("weights");
		if (array.size() != EquipmentQuality.values().length) {
			throw new IllegalStateException("quality weights must contain exactly 6 tiers, got " + array.size());
		}
		Map<EquipmentQuality, Weight> byQuality = new LinkedHashMap<>();
		List<Weight> ordered = new ArrayList<>();
		double total = 0.0;
		for (int index = 0; index < array.size(); index++) {
			JsonElement element = array.get(index);
			if (!element.isJsonObject()) {
				throw new IllegalStateException("quality weight entry must be an object");
			}
			JsonObject row = element.getAsJsonObject();
			String qualityId = requiredString(row, "quality");
			EquipmentQuality quality = EquipmentQuality.byId(qualityId);
			if (quality == null) {
				throw new IllegalStateException("unknown equipment quality: " + qualityId);
			}
			if (quality.code() != index) {
				throw new IllegalStateException(
						"quality weight order must be code 0..5, got " + quality.id() + " at " + index);
			}
			Weight weight = new Weight(
					quality,
					requiredInt(row, "code", "quality weight row"),
					requiredString(row, "source_id"),
					requiredDouble(row, "weight"));
			if (byQuality.put(quality, weight) != null) {
				throw new IllegalStateException("duplicate quality weight " + qualityId);
			}
			ordered.add(weight);
			total += weight.weight();
		}
		if (Math.abs(total - 1.0) > SUM_TOLERANCE) {
			throw new IllegalStateException("quality weights must sum to 1 within 1e-5, got " + total);
		}
		return new FormalQualityWeights(byQuality, ordered, total);
	}

	private static String requiredString(JsonObject row, String key) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive() || !row.get(key).getAsJsonPrimitive().isString()) {
			throw new IllegalStateException("quality weight row is missing string " + key);
		}
		return row.get(key).getAsString();
	}

	private static int requiredInt(JsonObject row, String key, String owner) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive() || !row.get(key).getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(owner + " is missing numeric " + key);
		}
		try {
			return row.get(key).getAsJsonPrimitive().getAsBigDecimal().intValueExact();
		} catch (ArithmeticException | NumberFormatException failure) {
			throw new IllegalStateException(owner + " has invalid integer " + key, failure);
		}
	}

	private static double requiredDouble(JsonObject row, String key) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive() || !row.get(key).getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException("quality weight row is missing numeric " + key);
		}
		return row.get(key).getAsDouble();
	}
}
