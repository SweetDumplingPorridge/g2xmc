package dev.g2xmc.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Strict loader for {@code data/g2xmc/gameplay/items.json} (WP2).
 *
 * <p>Pure JDK + Gson, no Minecraft types. The table must contain exactly 1516
 * rows covering every global id 1..1516 in its fixed section ranges.
 */
public final class ItemDefinitions {
	public static final int EXPECTED_SIZE = 1516;
	public static final int MAX_GLOBAL_ID = 1516;

	private static final Set<String> SECTIONS =
			Set.of("equipment", "use", "misc", "upgrade_mods");
	private static final Set<String> RARITY_ENUMS = Set.of(
			"NewEnumerator0", "NewEnumerator3", "NewEnumerator4",
			"NewEnumerator5", "NewEnumerator6", "NewEnumerator7");

	public record Entry(String id, int globalId, String section, String name,
			String rarityEnum, String kindEnum, int levelNeed, int suitId,
			double money, double bullet) {
		public int quality() {
			return switch (rarityEnum) {
				case "NewEnumerator0" -> 1;
				case "NewEnumerator3" -> 2;
				case "NewEnumerator4" -> 3;
				case "NewEnumerator5" -> 4;
				case "NewEnumerator6" -> 5;
				case "NewEnumerator7" -> 6;
				default -> throw new IllegalArgumentException(
						"unknown item rarity_enum " + rarityEnum);
			};
		}
	}

	private final Map<Integer, Entry> entries;

	private ItemDefinitions(List<Entry> ordered) {
		List<Entry> sorted = new ArrayList<>(ordered);
		sorted.sort(Comparator.comparingInt(Entry::globalId));
		Map<Integer, Entry> index = new LinkedHashMap<>();
		for (Entry entry : sorted) {
			index.put(entry.globalId(), entry);
		}
		this.entries = Collections.unmodifiableMap(index);
	}

	public static ItemDefinitions parse(JsonObject root) {
		Objects.requireNonNull(root, "root");
		int schema = requiredInt(root, "schema", "items table");
		if (schema != 1) {
			throw new IllegalStateException("unsupported items table schema " + schema);
		}
		if (!root.has("items") || !root.get("items").isJsonArray()) {
			throw new IllegalStateException("items table items must be an array");
		}
		JsonArray array = root.getAsJsonArray("items");
		if (array.size() != EXPECTED_SIZE) {
			throw new IllegalStateException(
					"items table must contain exactly " + EXPECTED_SIZE
							+ " entries, got " + array.size());
		}

		Map<Integer, Entry> seenGlobalIds = new LinkedHashMap<>();
		Map<String, Entry> seenIds = new LinkedHashMap<>();
		boolean[] covered = new boolean[MAX_GLOBAL_ID + 1];
		List<Entry> ordered = new ArrayList<>(EXPECTED_SIZE);

		for (JsonElement element : array) {
			if (!element.isJsonObject()) {
				throw new IllegalStateException("items table entry must be an object");
			}
			JsonObject row = element.getAsJsonObject();

			String section = requiredString(row, "section", "item row");
			if (!SECTIONS.contains(section)) {
				throw new IllegalStateException("unknown item section " + section);
			}
			int globalId = requiredInt(row, "global_id", "item row");
			requireGlobalIdForSection(section, globalId);

			String id = requiredString(row, "id", "item row");
			String expectedId = idPrefix(section) + "_"
					+ String.format(Locale.ROOT, "%04d", globalId);
			if (!id.equals(expectedId)) {
				throw new IllegalStateException(
						"item id " + id + " does not match " + expectedId);
			}

			String name = requiredString(row, "name", "item row");
			if (name.isBlank()) {
				throw new IllegalStateException("item name must not be blank");
			}

			String rarityEnum = requiredString(row, "rarity_enum", "item row");
			if (!RARITY_ENUMS.contains(rarityEnum)) {
				throw new IllegalStateException("unknown item rarity_enum " + rarityEnum);
			}

			String kindEnum = requiredString(row, "kind_enum", "item row");
			if (kindEnum.isBlank()) {
				throw new IllegalStateException("item kind_enum must not be blank");
			}

			int levelNeed = requiredInt(row, "level_need", "item row");
			int suitId = requiredInt(row, "suit_id", "item row");
			if (!section.equals("equipment")) {
				if (levelNeed != 0) {
					throw new IllegalStateException(
							"non-equipment item " + id + " must have level_need 0");
				}
				if (suitId != 0) {
					throw new IllegalStateException(
							"non-equipment item " + id + " must have suit_id 0");
				}
			} else {
				if (levelNeed < 0) {
					throw new IllegalStateException(
							"equipment item " + id + " has negative level_need " + levelNeed);
				}
				if (suitId < 0 || suitId > 75) {
					throw new IllegalStateException(
							"equipment item " + id + " has out-of-range suit_id " + suitId);
				}
			}

			double money = requiredNonNegativeDouble(row, "money", "item row");
			double bullet = requiredNonNegativeDouble(row, "bullet", "item row");

			Entry entry = new Entry(id, globalId, section, name, rarityEnum, kindEnum,
					levelNeed, suitId, money, bullet);
			if (seenGlobalIds.put(globalId, entry) != null) {
				throw new IllegalStateException("duplicate item global_id " + globalId);
			}
			if (seenIds.put(id, entry) != null) {
				throw new IllegalStateException("duplicate item id " + id);
			}
			covered[globalId] = true;
			ordered.add(entry);
		}

		for (int globalId = 1; globalId <= MAX_GLOBAL_ID; globalId++) {
			if (!covered[globalId]) {
				throw new IllegalStateException("missing item global_id " + globalId);
			}
		}
		return new ItemDefinitions(ordered);
	}

	public Map<Integer, Entry> entries() {
		return entries;
	}

	public Entry get(int globalId) {
		return entries.get(globalId);
	}

	private static String idPrefix(String section) {
		return switch (section) {
			case "equipment" -> "eq";
			case "use" -> "use";
			case "misc" -> "misc";
			case "upgrade_mods" -> "upgrade";
			default -> throw new IllegalStateException("unknown item section " + section);
		};
	}

	private static void requireGlobalIdForSection(String section, int globalId) {
		boolean valid = switch (section) {
			case "equipment" -> globalId >= 1 && globalId <= 666;
			case "use" -> (globalId >= 667 && globalId <= 770) || globalId == 1516;
			case "misc" -> globalId >= 771 && globalId <= 1439;
			case "upgrade_mods" -> globalId >= 1440 && globalId <= 1515;
			default -> false;
		};
		if (!valid) {
			throw new IllegalStateException(
					"global_id " + globalId + " is not valid for section " + section);
		}
	}

	private static String requiredString(JsonObject row, String key, String owner) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive()
				|| !row.get(key).getAsJsonPrimitive().isString()) {
			throw new IllegalStateException(owner + " is missing string " + key);
		}
		return row.get(key).getAsString();
	}

	private static int requiredInt(JsonObject row, String key, String owner) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive()
				|| !row.get(key).getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(owner + " is missing integer " + key);
		}
		try {
			return row.get(key).getAsJsonPrimitive().getAsBigDecimal().intValueExact();
		} catch (ArithmeticException | NumberFormatException failure) {
			throw new IllegalStateException(owner + " has invalid integer " + key, failure);
		}
	}

	private static double requiredNonNegativeDouble(JsonObject row, String key, String owner) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive()
				|| !row.get(key).getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(owner + " is missing number " + key);
		}
		double value;
		try {
			value = row.get(key).getAsJsonPrimitive().getAsBigDecimal().doubleValue();
		} catch (NumberFormatException failure) {
			throw new IllegalStateException(owner + " has invalid number " + key, failure);
		}
		if (!Double.isFinite(value) || value < 0.0) {
			throw new IllegalStateException(
					owner + " has negative or non-finite " + key + ": " + value);
		}
		return value;
	}
}
