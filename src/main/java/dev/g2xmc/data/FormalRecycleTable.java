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

	public record Entry(String key, String section, int globalId, String catalogueId,
			String field, double raw) {
		public Entry {
			if (key == null || key.isBlank()) {
				throw new IllegalArgumentException("recycle entry key must not be blank");
			}
			if (section == null || section.isBlank()) {
				throw new IllegalArgumentException("recycle entry section must not be blank");
			}
			if (globalId < 1) {
				throw new IllegalArgumentException("recycle global id must be >= 1, was " + globalId);
			}
			if (field == null || field.isBlank()) {
				throw new IllegalArgumentException("recycle field must not be blank");
			}
			if (!Double.isFinite(raw) || raw <= 0.0) {
				throw new IllegalArgumentException("formal recycle raw must be finite and > 0, was " + raw);
			}
			if (!key.equals(section + ":" + globalId)) {
				throw new IllegalArgumentException(
						"recycle key " + key + " does not match " + section + ":" + globalId);
			}
			if (section.equals("equipment") && EQUIPMENT_FIELD.equals(field)
					&& (catalogueId == null || catalogueId.isBlank())) {
				throw new IllegalArgumentException("equipment recycle entry needs a catalogue id");
			}
		}

		public boolean recyclable() {
			return raw > 0.0;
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
		if (!root.has("schema") || root.get("schema").getAsInt() != 1) {
			throw new IllegalStateException("unsupported recycle table schema");
		}
		int totalRows = root.get("total_rows").getAsInt();
		if (totalRows < 1) {
			throw new IllegalStateException("recycle total_rows must be >= 1, was " + totalRows);
		}

		Map<String, Integer> declaredCounts = new LinkedHashMap<>();
		JsonObject countsObject = root.getAsJsonObject("counts");
		if (countsObject != null) {
			for (Map.Entry<String, JsonElement> entry : countsObject.entrySet()) {
				declaredCounts.put(entry.getKey(), entry.getValue().getAsInt());
			}
		}

		Map<String, Entry> entries = new LinkedHashMap<>();
		List<Entry> ordered = new ArrayList<>();
		Map<String, Integer> actualCounts = new LinkedHashMap<>();
		JsonArray array = root.getAsJsonArray("entries");
		if (array == null) {
			throw new IllegalStateException("recycle table entries must be an array");
		}
		for (JsonElement element : array) {
			JsonObject row = element.getAsJsonObject();
			String section = requiredString(row, "section");
			String field = requiredString(row, "field");
			String expectedField = section.equals("equipment") ? EQUIPMENT_FIELD : OTHER_FIELD;
			if (!field.equals(expectedField)) {
				throw new IllegalStateException(
						"recycle field " + field + " does not match section " + section);
			}
			String catalogueId = row.has("catalogue_id") && !row.get("catalogue_id").isJsonNull()
					? row.get("catalogue_id").getAsString() : null;
			Entry entry = new Entry(
					requiredString(row, "key"),
					section,
					row.get("global_id").getAsInt(),
					catalogueId,
					field,
					row.get("raw").getAsDouble());
			if (entries.put(entry.key(), entry) != null) {
				throw new IllegalStateException("duplicate recycle key " + entry.key());
			}
			ordered.add(entry);
			actualCounts.merge(section, 1, Integer::sum);
		}
		if (entries.isEmpty()) {
			throw new IllegalStateException("formal recycle table must not be empty");
		}
		for (Map.Entry<String, Integer> declared : declaredCounts.entrySet()) {
			int actual = actualCounts.getOrDefault(declared.getKey(), 0);
			if (actual != declared.getValue().intValue()) {
				throw new IllegalStateException("recycle count mismatch for section " + declared.getKey()
						+ ": declared " + declared.getValue() + ", actual " + actual);
			}
		}
		return new FormalRecycleTable(entries, actualCounts, ordered, totalRows);
	}

	private static String requiredString(JsonObject row, String key) {
		if (!row.has(key) || row.get(key).isJsonNull()) {
			throw new IllegalStateException("recycle row is missing " + key);
		}
		return row.get(key).getAsString();
	}
}
