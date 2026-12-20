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
 * Formal S08 food candidate list from
 * {@code data/g2xmc/gameplay/s08_food_table.json} (D146).
 *
 * <p>The 11 global ids come from the original v1.0.52
 * {@code LT_EX_drop_food_S08_random_array} list and are cross-checked against
 * decoded {@code item_tables.use}. The decoded name, kind/rarity enums, raw
 * money/bullet prices, and raw type_text/flavour/icon are stored; type_text
 * retains the original literal {@code {X}} placeholder. The original
 * UI_item_hovered display branch replaces {@code {X}} with a rounded heal
 * percent (previewed by {@code S08FoodHeal} D164); no icon mapping, item
 * definition, registration, random draw algorithm or kill-drop hook is
 * implied here.
 */
public final class FormalS08FoodTable {
	public static final String RESOURCE = "data/g2xmc/gameplay/s08_food_table.json";
	public static final int EXPECTED_SIZE = 11;
	public static final List<Integer> EXPECTED_GLOBAL_IDS = List.of(
			668, 672, 674, 675, 676, 680, 681, 682, 691, 692, 714);
	public static final int EXCLUDED_GLOBAL_ID = 667;

	public record Entry(int globalId, String name, String kindEnum, String rarityEnum,
			double priceMoney, double priceBullet, String typeText, String flavour, int icon) {
		public Entry {
			if (globalId < 1) {
				throw new IllegalArgumentException("S08 food global id must be >= 1, was " + globalId);
			}
			if (globalId == EXCLUDED_GLOBAL_ID) {
				throw new IllegalArgumentException("S08 food list must not include 667");
			}
			if (name == null || name.isBlank()) {
				throw new IllegalArgumentException("S08 food name must not be blank");
			}
			if (kindEnum == null || kindEnum.isBlank()) {
				throw new IllegalArgumentException("S08 food kind_enum must not be blank");
			}
			if (rarityEnum == null || rarityEnum.isBlank()) {
				throw new IllegalArgumentException("S08 food rarity_enum must not be blank");
			}
			if (!Double.isFinite(priceMoney) || priceMoney <= 0.0) {
				throw new IllegalArgumentException(
						"S08 food price_money must be finite and > 0, was " + priceMoney);
			}
			if (!Double.isFinite(priceBullet) || priceBullet < 0.0) {
				throw new IllegalArgumentException(
						"S08 food price_bullet must be finite and >= 0, was " + priceBullet);
			}
			if (typeText == null || typeText.isBlank()) {
				throw new IllegalArgumentException("S08 food type_text must not be blank");
			}
			if (!typeText.contains("{X}")) {
				throw new IllegalArgumentException(
						"S08 food type_text must retain the literal {X} placeholder");
			}
			if (flavour == null || flavour.isBlank()) {
				throw new IllegalArgumentException("S08 food flavour must not be blank");
			}
		}
	}

	private static final FormalS08FoodTable DEFAULT = loadResource();

	private final List<Entry> ordered;
	private final Map<Integer, Entry> byId;

	private FormalS08FoodTable(List<Entry> ordered) {
		this.ordered = List.copyOf(ordered);
		Map<Integer, Entry> index = new LinkedHashMap<>();
		for (Entry entry : ordered) {
			index.put(entry.globalId(), entry);
		}
		this.byId = Collections.unmodifiableMap(index);
	}

	public static FormalS08FoodTable current() {
		return DEFAULT;
	}

	public int size() {
		return ordered.size();
	}

	public List<Entry> entries() {
		return ordered;
	}

	public Entry entry(int globalId) {
		return byId.get(globalId);
	}

	public boolean contains(int globalId) {
		return byId.containsKey(globalId);
	}

	public List<Integer> globalIds() {
		List<Integer> ids = new ArrayList<>(ordered.size());
		for (Entry entry : ordered) {
			ids.add(entry.globalId());
		}
		return List.copyOf(ids);
	}

	private static FormalS08FoodTable loadResource() {
		InputStream stream = FormalS08FoodTable.class.getClassLoader().getResourceAsStream(RESOURCE);
		if (stream == null) {
			throw new IllegalStateException("missing formal S08 food resource " + RESOURCE);
		}
		try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
			return parse(JsonParser.parseReader(reader).getAsJsonObject());
		} catch (IOException failure) {
			throw new IllegalStateException("cannot read formal S08 food resource " + RESOURCE, failure);
		}
	}

	/** Strict parser: 11 unique entries, no 667, non-blank decoded name/kind/rarity/type_text(containing literal {X})/flavour, integer icon, finite price_money > 0 and price_bullet >= 0. */
	public static FormalS08FoodTable parse(JsonObject root) {
		Objects.requireNonNull(root, "root");
		int schema = requiredInt(root, "schema", "S08 food table");
		if (schema != 1) {
			throw new IllegalStateException("unsupported S08 food table schema");
		}
		if (!root.has("foods") || !root.get("foods").isJsonArray()) {
			throw new IllegalStateException("S08 food table foods must be an array");
		}
		JsonArray array = root.getAsJsonArray("foods");
		if (array.size() != EXPECTED_SIZE) {
			throw new IllegalStateException(
					"S08 food table must contain exactly 11 entries, got " + array.size());
		}
		Map<Integer, Entry> seen = new LinkedHashMap<>();
		List<Entry> ordered = new ArrayList<>();
		for (JsonElement element : array) {
			if (!element.isJsonObject()) {
				throw new IllegalStateException("S08 food entry must be an object");
			}
			JsonObject row = element.getAsJsonObject();
			Entry entry = new Entry(
					requiredInt(row, "global_id", "S08 food row"),
					requiredString(row, "name"),
					requiredString(row, "kind_enum"),
					requiredString(row, "rarity_enum"),
					requiredDouble(row, "price_money"),
					requiredDouble(row, "price_bullet"),
					requiredString(row, "type_text"),
					requiredString(row, "flavour"),
					requiredInt(row, "icon", "S08 food row"));
			if (seen.put(entry.globalId(), entry) != null) {
				throw new IllegalStateException("duplicate S08 food global id " + entry.globalId());
			}
			ordered.add(entry);
		}
		for (int index = 0; index < EXPECTED_GLOBAL_IDS.size(); index++) {
			if (ordered.get(index).globalId() != EXPECTED_GLOBAL_IDS.get(index)) {
				throw new IllegalStateException(
						"S08 food order must match original list at index " + index
								+ ", got " + ordered.get(index).globalId());
			}
		}
		return new FormalS08FoodTable(ordered);
	}

	private static String requiredString(JsonObject row, String key) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive() || !row.get(key).getAsJsonPrimitive().isString()) {
			throw new IllegalStateException("S08 food row is missing string " + key);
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
			throw new IllegalStateException("S08 food row is missing numeric " + key);
		}
		return row.get(key).getAsDouble();
	}
}
