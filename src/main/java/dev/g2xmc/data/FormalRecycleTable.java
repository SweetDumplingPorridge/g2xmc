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
 * Formal raw recycle data loaded from {@code data/g2xmc/gameplay/recycle_table.json}
 * (D136).
 *
 * <p>The resource contains the 515 decoded rows whose raw ammo-material field is
 * non-zero: equipment {@code bullet_rate}, misc/use {@code price_bullet}, and
 * upgrade mods {@code price_bullet}. Values are kept exactly as decoded; no
 * rounding, output derivation, component stamping or item registration is done
 * here. Test fixtures must not be added to this table.
 */
public final class FormalRecycleTable {
	public static final String RESOURCE = "data/g2xmc/gameplay/recycle_table.json";
	public static final String EQUIPMENT_FIELD = "bullet_rate";
	public static final String OTHER_FIELD = "price_bullet";
	public static final List<String> SECTIONS =
			List.of("equipment", "use", "misc", "upgrade_mods");
	/** Original decoded {@code item_type_1_Equip_LV_Enum} raw entry names. */
	public static final List<String> EQUIPMENT_QUALITY_ENUMS = List.of(
			"NewEnumerator0", "NewEnumerator3", "NewEnumerator4",
			"NewEnumerator5", "NewEnumerator6", "NewEnumerator7");

	public record Entry(String key, String section, int globalId, String catalogueId,
			String qualityEnum, String field, double raw) {
		public Entry {
			if (key == null || key.isBlank()) {
				throw new IllegalArgumentException("recycle entry key must not be blank");
			}
			if (section == null || !SECTIONS.contains(section)) {
				throw new IllegalArgumentException("unknown recycle section " + section);
			}
			if (globalId < 1) {
				throw new IllegalArgumentException("recycle global id must be >= 1, was " + globalId);
			}
			String expectedField = section.equals("equipment") ? EQUIPMENT_FIELD : OTHER_FIELD;
			if (!expectedField.equals(field)) {
				throw new IllegalArgumentException(
						"recycle field " + field + " does not match section " + section);
			}
			if (!Double.isFinite(raw) || raw <= 0.0) {
				throw new IllegalArgumentException("formal recycle raw must be finite and > 0, was " + raw);
			}
			if (!key.equals(section + ":" + globalId)) {
				throw new IllegalArgumentException(
						"recycle key " + key + " does not match " + section + ":" + globalId);
			}
			if (section.equals("equipment")) {
				if (catalogueId == null || catalogueId.isBlank()) {
					throw new IllegalArgumentException("equipment recycle entry needs a catalogue id");
				}
				if (qualityEnum == null || qualityEnum.isBlank()) {
					throw new IllegalArgumentException("equipment recycle entry needs a quality enum");
				}
				if (!EQUIPMENT_QUALITY_ENUMS.contains(qualityEnum)) {
					throw new IllegalArgumentException(
							"equipment recycle entry has unknown quality enum " + qualityEnum);
				}
			} else {
				if (catalogueId != null) {
					throw new IllegalArgumentException("non-equipment recycle entry must not carry a catalogue id");
				}
				if (qualityEnum != null) {
					throw new IllegalArgumentException(
							"non-equipment recycle entry must not carry a quality enum");
				}
			}
		}
	}

	private static final FormalRecycleTable DEFAULT = loadResource();

	private final Map<String, Entry> entries;
	private final Map<String, Integer> counts;
	private final List<Entry> ordered;
	private final int totalRows;

	private FormalRecycleTable(Map<String, Entry> entries, Map<String, Integer> counts,
			List<Entry> ordered, int totalRows) {
		this.entries = Collections.unmodifiableMap(new LinkedHashMap<>(entries));
		this.counts = Collections.unmodifiableMap(new LinkedHashMap<>(counts));
		this.ordered = List.copyOf(ordered);
		this.totalRows = totalRows;
	}

	public static FormalRecycleTable current() {
		return DEFAULT;
	}

	public int size() {
		return entries.size();
	}

	public int totalRows() {
		return totalRows;
	}

	public Entry entry(String key) {
		return entries.get(key);
	}

	public List<Entry> entries() {
		return ordered;
	}

	public Map<String, Integer> counts() {
		return counts;
	}

	public int count(String section) {
		return counts.getOrDefault(section, 0);
	}

	private static FormalRecycleTable loadResource() {
		InputStream stream = FormalRecycleTable.class.getClassLoader().getResourceAsStream(RESOURCE);
		if (stream == null) {
			throw new IllegalStateException("missing formal recycle resource " + RESOURCE);
		}
		try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
			JsonElement root = JsonParser.parseReader(reader);
			return parse(root.getAsJsonObject());
		} catch (IOException failure) {
			throw new IllegalStateException("cannot read formal recycle resource " + RESOURCE, failure);
		}
	}

	/**
	 * Parses a decoded formal table object; known sections/fields and positive
	 * finite raw values are enforced strictly so fixture or corrupted rows fail
	 * loudly instead of silently entering formal data.
	 */
	public static FormalRecycleTable parse(JsonObject root) {
		Objects.requireNonNull(root, "root");
		if (!root.has("schema") || !root.get("schema").isJsonPrimitive()
				|| !root.get("schema").getAsJsonPrimitive().isNumber()
				|| root.get("schema").getAsInt() != 1) {
			throw new IllegalStateException("unsupported recycle table schema");
		}
		int totalRows = requiredInt(root, "total_rows", "recycle table");
		if (totalRows < 1) {
			throw new IllegalStateException("recycle total_rows must be >= 1, was " + totalRows);
		}

		JsonObject countsObject = root.getAsJsonObject("counts");
		if (countsObject == null) {
			throw new IllegalStateException("recycle table is missing counts");
		}
		Map<String, Integer> declaredCounts = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> entry : countsObject.entrySet()) {
			if (!SECTIONS.contains(entry.getKey())) {
				throw new IllegalStateException("unknown recycle count section " + entry.getKey());
			}
			if (!entry.getValue().isJsonPrimitive()
					|| !entry.getValue().getAsJsonPrimitive().isNumber()) {
				throw new IllegalStateException(
						"recycle count must be numeric for section " + entry.getKey());
			}
			declaredCounts.put(entry.getKey(), entry.getValue().getAsInt());
		}
		for (String section : SECTIONS) {
			if (!declaredCounts.containsKey(section)) {
				throw new IllegalStateException("recycle table is missing count for section " + section);
			}
		}

		JsonArray array = root.getAsJsonArray("entries");
		if (array == null) {
			throw new IllegalStateException("recycle table entries must be an array");
		}
		Map<String, Entry> entries = new LinkedHashMap<>();
		List<Entry> ordered = new ArrayList<>();
		Map<String, Integer> actualCounts = new LinkedHashMap<>();
		for (JsonElement element : array) {
			if (!element.isJsonObject()) {
				throw new IllegalStateException("recycle entry must be an object");
			}
			JsonObject row = element.getAsJsonObject();
			String section = requiredString(row, "section");
			String field = requiredString(row, "field");
			String catalogueId = null;
			if (row.has("catalogue_id") && !row.get("catalogue_id").isJsonNull()) {
				if (!row.get("catalogue_id").isJsonPrimitive()
						|| !row.get("catalogue_id").getAsJsonPrimitive().isString()) {
					throw new IllegalStateException("recycle catalogue id must be a string");
				}
				catalogueId = row.get("catalogue_id").getAsString();
			}
			String qualityEnum = null;
			if (row.has("quality_enum") && !row.get("quality_enum").isJsonNull()) {
				if (!row.get("quality_enum").isJsonPrimitive()
						|| !row.get("quality_enum").getAsJsonPrimitive().isString()) {
					throw new IllegalStateException("recycle quality enum must be a string");
				}
				qualityEnum = row.get("quality_enum").getAsString();
			}
			Entry entry = new Entry(
					requiredString(row, "key"),
					section,
					requiredInt(row, "global_id", "recycle row"),
					catalogueId,
					qualityEnum,
					field,
					requiredDouble(row, "raw", "recycle row"));
			if (entries.put(entry.key(), entry) != null) {
				throw new IllegalStateException("duplicate recycle key " + entry.key());
			}
			ordered.add(entry);
			actualCounts.merge(section, 1, Integer::sum);
		}
		if (entries.isEmpty()) {
			throw new IllegalStateException("formal recycle table must not be empty");
		}
		if (totalRows < entries.size()) {
			throw new IllegalStateException("recycle total_rows must cover all entries: " + totalRows
					+ " < " + entries.size());
		}
		for (String section : SECTIONS) {
			int actual = actualCounts.getOrDefault(section, 0);
			int declared = declaredCounts.get(section);
			if (actual != declared) {
				throw new IllegalStateException("recycle count mismatch for section " + section
						+ ": declared " + declared + ", actual " + actual);
			}
		}
		return new FormalRecycleTable(entries, actualCounts, ordered, totalRows);
	}

	private static String requiredString(JsonObject row, String key) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive() || !row.get(key).getAsJsonPrimitive().isString()) {
			throw new IllegalStateException("recycle row is missing string " + key);
		}
		return row.get(key).getAsString();
	}

	private static int requiredInt(JsonObject row, String key, String owner) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive() || !row.get(key).getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(owner + " is missing numeric " + key);
		}
		try {
			return row.get(key).getAsInt();
		} catch (NumberFormatException failure) {
			throw new IllegalStateException(owner + " has invalid integer " + key, failure);
		}
	}

	private static double requiredDouble(JsonObject row, String key, String owner) {
		if (!row.has(key) || row.get(key).isJsonNull()
				|| !row.get(key).isJsonPrimitive() || !row.get(key).getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(owner + " is missing numeric " + key);
		}
		return row.get(key).getAsDouble();
	}
}
