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

/**
 * Formal raw six-tier equipment money/bullet bases from
 * {@code data/g2xmc/gameplay/price_bases.json} (D150).
 *
 * <p>Original quality enum names, source display keys and raw decoded bases are
 * preserved without rounding. This is a read-only lookup for candidate midpoint
 * checks; no formal integer recycle output, rounding rule, machine pricing or
 * drop wiring is defined here.
 */
public final class FormalPriceBases {
	public static final String RESOURCE = "data/g2xmc/gameplay/price_bases.json";
	public static final int EXPECTED_TIERS = 6;

	public record Tier(int code, String qualityEnum, String sourceId,
			double moneyBase, double bulletBase) {
		public Tier {
			if (code < 0 || code >= EXPECTED_TIERS) {
				throw new IllegalArgumentException("price base code must be 0..5, was " + code);
			}
			if (qualityEnum == null || qualityEnum.isBlank()) {
				throw new IllegalArgumentException("price base quality enum must not be blank");
			}
			if (sourceId == null || sourceId.isBlank()) {
				throw new IllegalArgumentException("price base source id must not be blank");
			}
			if (!Double.isFinite(moneyBase) || moneyBase <= 0.0) {
				throw new IllegalArgumentException("money base must be finite and > 0, was " + moneyBase);
			}
			if (!Double.isFinite(bulletBase) || bulletBase <= 0.0) {
				throw new IllegalArgumentException("bullet base must be finite and > 0, was " + bulletBase);
			}
		}
	}

	private static final FormalPriceBases DEFAULT = loadResource();

	private final List<Tier> ordered;
	private final Map<String, Tier> byQualityEnum;

	private FormalPriceBases(List<Tier> ordered) {
		this.ordered = List.copyOf(ordered);
		Map<String, Tier> index = new LinkedHashMap<>();
		for (Tier tier : ordered) {
			index.put(tier.qualityEnum(), tier);
		}
		this.byQualityEnum = Collections.unmodifiableMap(index);
	}

	public static FormalPriceBases current() {
		return DEFAULT;
	}

	public List<Tier> tiers() {
		return ordered;
	}

	public Tier tier(String qualityEnum) {
		return byQualityEnum.get(qualityEnum);
	}

	public double bulletBase(String qualityEnum) {
		Tier tier = byQualityEnum.get(qualityEnum);
		if (tier == null) {
			throw new IllegalArgumentException("no price base for quality enum " + qualityEnum);
		}
		return tier.bulletBase();
	}

	private static FormalPriceBases loadResource() {
		InputStream stream = FormalPriceBases.class.getClassLoader().getResourceAsStream(RESOURCE);
		if (stream == null) {
			throw new IllegalStateException("missing formal price bases resource " + RESOURCE);
		}
		try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
			return parse(JsonParser.parseReader(reader).getAsJsonObject());
		} catch (IOException failure) {
			throw new IllegalStateException("cannot read formal price bases resource " + RESOURCE, failure);
		}
	}

	/** Strict parser: six tiers code 0..5 once each, raw enum strings and positive bases. */
	public static FormalPriceBases parse(JsonObject root) {
		Objects.requireNonNull(root, "root");
		int schema = requiredInt(root, "schema", "price bases table");
		if (schema != 1) {
			throw new IllegalStateException("unsupported price bases schema");
		}
		if (!root.has("tiers") || !root.get("tiers").isJsonArray()) {
			throw new IllegalStateException("price bases tiers must be an array");
		}
		JsonArray array = root.getAsJsonArray("tiers");
		if (array.size() != EXPECTED_TIERS) {
			throw new IllegalStateException(
					"price bases must contain exactly 6 tiers, got " + array.size());
		}
		Map<String, Tier> seenEnums = new LinkedHashMap<>();
		List<Tier> ordered = new ArrayList<>();
		for (int index = 0; index < array.size(); index++) {
			JsonElement element = array.get(index);
			if (!element.isJsonObject()) {
				throw new IllegalStateException("price base tier must be an object");
			}
			JsonObject row = element.getAsJsonObject();
			Tier tier = new Tier(
					requiredInt(row, "code", "price base row"),
					requiredString(row, "quality_enum"),
					requiredString(row, "source_id"),
					requiredDouble(row, "money_base"),
					requiredDouble(row, "bullet_base"));
			if (tier.code() != index) {
				throw new IllegalStateException(
						"price base order must be code 0..5, got code " + tier.code() + " at " + index);
			}
			if (seenEnums.put(tier.qualityEnum(), tier) != null) {
				throw new IllegalStateException("duplicate price base quality enum " + tier.qualityEnum());
			}
			ordered.add(tier);
		}
		return new FormalPriceBases(ordered);
	}

	private static String requiredString(JsonObject row, String key) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive() || !row.get(key).getAsJsonPrimitive().isString()) {
			throw new IllegalStateException("price base row is missing string " + key);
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
			throw new IllegalStateException("price base row is missing numeric " + key);
		}
		double value = row.get(key).getAsDouble();
		if (!Double.isFinite(value)) {
			throw new IllegalStateException("price base " + key + " must be finite, was " + value);
		}
		return value;
	}
}
