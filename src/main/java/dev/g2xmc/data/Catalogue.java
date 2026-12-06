package dev.g2xmc.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * The item catalogue ({@code catalogue.json}): every original equipment row plus
 * the generated prices, plus the decoded suit table.
 *
 * <p>Kept out of {@link GameplayData} so the two can grow independently: the
 * gameplay tables are hand-authored and small, while the catalogue is 666 rows
 * produced by {@code tools/gameplay/gen_catalogue.py} and re-generated whenever
 * the owner re-decodes the pak.
 *
 * <p>Pure JDK + Gson, no Minecraft type, so it is unit-testable.
 */
public record Catalogue(
		Map<String, CatalogueItem> items,
		Map<String, CatalogueItem.Suit> suits,
		Map<String, List<String>> itemsBySuit) {

	public Catalogue {
		items = Collections.unmodifiableMap(new LinkedHashMap<>(items));
		suits = Collections.unmodifiableMap(new LinkedHashMap<>(suits));

		// Derive the suit -> members index from the items themselves. Passing it in
		// as a separate map invited a caller to hand over an empty one and silently
		// produce a catalogue where every suit looked memberless.
		Map<String, List<String>> grouped = new LinkedHashMap<>();
		for (CatalogueItem item : items.values()) {
			if (item.suit() == null) {
				continue;
			}
			grouped.computeIfAbsent(item.suit(), key -> new ArrayList<>()).add(item.id());
		}
		Map<String, List<String>> frozen = new LinkedHashMap<>();
		grouped.forEach((suit, ids) -> frozen.put(suit, List.copyOf(ids)));
		itemsBySuit = Collections.unmodifiableMap(frozen);
	}

	public CatalogueItem item(String id) {
		return items.get(id);
	}

	public CatalogueItem.Suit suit(String id) {
		return suits.get(id);
	}

	/** Item ids belonging to a suit, empty for a standalone piece. */
	public List<String> piecesOf(String suitId) {
		return itemsBySuit.getOrDefault(suitId, List.of());
	}

	/**
	 * Reads the catalogue out of a parsed {@code catalogue.json}.
	 *
	 * <p>Validation is deliberately strict: a row missing a name or a slot would
	 * turn into an unbreakable item id later, so loading fails at startup instead
	 * of producing a half-formed catalogue.
	 */
	public static Catalogue parse(JsonObject root) {
		Map<String, CatalogueItem> items = new LinkedHashMap<>();
		for (JsonElement element : array(root, "items")) {
			CatalogueItem item = parseItem(element.getAsJsonObject());
			if (items.put(item.id(), item) != null) {
				throw new IllegalStateException("catalogue.json has a duplicate item id " + item.id());
			}
		}

		Map<String, CatalogueItem.Suit> suits = new LinkedHashMap<>();
		if (root.has("suits")) {
			for (JsonElement element : array(root, "suits")) {
				CatalogueItem.Suit suit = parseSuit(element.getAsJsonObject());
				if (suits.put(suit.id(), suit) != null) {
					throw new IllegalStateException("catalogue.json has a duplicate suit id " + suit.id());
				}
			}
		}

		return new Catalogue(items, suits, Map.of());
	}

	private static CatalogueItem parseItem(JsonObject row) {
		String id = string(row, "id");
		String name = string(row, "name");
		String slotId = string(row, "slot");
		CatalogueItem.Slot slot = CatalogueItem.Slot.byId(slotId);
		if (slot == null) {
			throw new IllegalStateException("item " + id + " has unknown slot '" + slotId + "'");
		}

		Map<String, Integer> stats = new LinkedHashMap<>();
		if (row.has("stats") && row.get("stats").isJsonObject()) {
			row.getAsJsonObject("stats").entrySet()
					.forEach(e -> stats.put(e.getKey(), e.getValue().getAsInt()));
		}

		JsonObject price = row.getAsJsonObject("price");
		CatalogueItem.Price parsedPrice = new CatalogueItem.Price(
				price.get("sell").getAsDouble(),
				price.get("dismantle").getAsDouble(),
				range(price.getAsJsonObject("sell_range")),
				range(price.getAsJsonObject("dismantle_range")));
		if (!parsedPrice.sellRange().contains(parsedPrice.sell())
				|| !parsedPrice.dismantleRange().contains(parsedPrice.dismantle())) {
			throw new IllegalStateException("item " + id + " has a price outside its own range");
		}

		String suit = row.has("suit") && !row.get("suit").isJsonNull()
				? row.get("suit").getAsString() : null;
		String description = row.has("description") && !row.get("description").isJsonNull()
				? row.get("description").getAsString() : "";
		String icon = row.has("icon") && !row.get("icon").isJsonNull()
				? row.get("icon").getAsString() : null;

		return new CatalogueItem(
				id,
				row.get("source_row").getAsInt(),
				name,
				description,
				slot,
				row.get("quality").getAsInt(),
				suit,
				Map.copyOf(stats),
				parsedPrice,
				icon,
				provenance(row));
	}

	private static CatalogueItem.Suit parseSuit(JsonObject row) {
		List<CatalogueItem.Suit.SuiteTier> tiers = new ArrayList<>();
		if (row.has("tiers")) {
			for (JsonElement element : row.getAsJsonArray("tiers")) {
				JsonObject tier = element.getAsJsonObject();
				String channel = tier.has("channel") && !tier.get("channel").isJsonNull()
						? tier.get("channel").getAsString() : "";
				Double value = tier.has("value") && !tier.get("value").isJsonNull()
						? tier.get("value").getAsDouble() : null;
				tiers.add(new CatalogueItem.Suit.SuiteTier(
						tier.get("pieces").getAsInt(), channel, value,
						tier.has("text") && !tier.get("text").isJsonNull()
								? tier.get("text").getAsString() : ""));
			}
		}
		return new CatalogueItem.Suit(
				string(row, "id"), string(row, "name"),
				row.has("flavour") && !row.get("flavour").isJsonNull()
						? row.get("flavour").getAsString() : "",
				tiers);
	}

	private static CatalogueItem.Range range(JsonObject obj) {
		return new CatalogueItem.Range(obj.get("low").getAsDouble(), obj.get("high").getAsDouble());
	}

	private static CatalogueItem.Provenance provenance(JsonObject row) {
		String value = row.has("provenance") ? row.get("provenance").getAsString() : "unverified";
		return switch (value) {
			case "decoded" -> CatalogueItem.Provenance.DECODED;
			case "authored" -> CatalogueItem.Provenance.AUTHORED;
			default -> CatalogueItem.Provenance.UNVERIFIED;
		};
	}

	private static JsonArray array(JsonObject root, String key) {
		if (!root.has(key) || !root.get(key).isJsonArray()) {
			return new JsonArray();
		}
		return root.getAsJsonArray(key);
	}

	private static String string(JsonObject row, String key) {
		if (!row.has(key) || row.get(key).isJsonNull()) {
			throw new IllegalStateException("catalogue.json row is missing " + key + ": " + row);
		}
		return row.get(key).getAsString();
	}
}
