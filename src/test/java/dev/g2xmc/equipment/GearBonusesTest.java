package dev.g2xmc.equipment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Independent checks for the formal set bonus core. Fixture cases exercise the
 * counting/tier/merge rules without the real table; resource cases verify the
 * committed 75-set / 230-item table and the real 2/3/4-piece behaviour.
 */
class GearBonusesTest {
	private static final String RESOURCE = "/data/g2xmc/gameplay/set_rules.json";

	private static final String FIXTURE = """
			{
			  "schema": 1,
			  "counts": {"sets": 2, "items": 5},
			  "sets": [
			    {
			      "id": 1,
			      "name": "A",
			      "items": [1, 2, 3],
			      "tiers": [
			        {"pieces": 2, "level": 1, "gains": [{"id": 13, "value": 0.5}]},
			        {"pieces": 3, "level": 2,
			         "gains": [{"id": 13, "value": 0.5}, {"id": 42, "value": 0.25}]}
			      ]
			    },
			    {
			      "id": 2,
			      "name": "B",
			      "items": [4, 5],
			      "tiers": [
			        {"pieces": 2, "level": 1, "gains": [{"id": 13, "value": 0.1}]}
			      ]
			    }
			  ]
			}
			""";

	private static JsonObject readResource() throws IOException {
		try (InputStream in = GearBonusesTest.class.getResourceAsStream(RESOURCE)) {
			assertNotNull(in, "missing classpath resource " + RESOURCE);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
					.getAsJsonObject();
		}
	}

	private static JsonObject fixture(String json) {
		return JsonParser.parseString(json).getAsJsonObject();
	}

	private static Map<Integer, Double> gains(JsonObject tier) {
		Map<Integer, Double> gains = new TreeMap<>();
		for (JsonElement element : tier.getAsJsonArray("gains")) {
			JsonObject row = element.getAsJsonObject();
			gains.put(row.get("id").getAsInt(), row.get("value").getAsDouble());
		}
		return gains;
	}

	private static Map<Integer, Double> expectedTier(JsonObject set, int pieceCount) {
		Map<Integer, Double> expected = Map.of();
		for (JsonElement element : set.getAsJsonArray("tiers")) {
			JsonObject tier = element.getAsJsonObject();
			if (tier.get("pieces").getAsInt() <= pieceCount) {
				expected = gains(tier);
			}
		}
		return expected;
	}

	private static List<Integer> items(JsonObject set) {
		List<Integer> items = new ArrayList<>();
		for (JsonElement element : set.getAsJsonArray("items")) {
			items.add(element.getAsInt());
		}
		return items;
	}

	@Test
	void fixturePicksTheHighestTierOnceAndAddsAcrossSets() {
		GearBonuses.Data data = GearBonuses.parse(fixture(FIXTURE));

		assertEquals(Map.of(), GearBonuses.active(data, List.of()));
		assertEquals(Map.of(), GearBonuses.active(data, List.of(1)));
		assertEquals(Map.of(13, 0.5), GearBonuses.active(data, List.of(1, 2)));
		assertEquals(Map.of(13, 0.5, 42, 0.25), GearBonuses.active(data, List.of(1, 2, 3)));
		assertEquals(Map.of(), GearBonuses.active(data, List.of(1, 4)));
		assertEquals(Map.of(13, 0.6), GearBonuses.active(data, List.of(1, 2, 4, 5)));
		assertEquals(Map.of(13, 0.6, 42, 0.25),
				GearBonuses.active(data, List.of(1, 2, 3, 4, 5)));

		Map<Integer, Double> naiveSum = Map.of(13, 1.0, 42, 0.25);
		assertNotEquals(naiveSum, GearBonuses.active(data, List.of(1, 2, 3)),
				"cumulative tiers must not be summed");
	}

	@Test
	void duplicateItemIdsCountOnce() {
		GearBonuses.Data data = GearBonuses.parse(fixture(FIXTURE));
		assertEquals(Map.of(13, 0.5), GearBonuses.active(data, List.of(1, 1, 2)));
		assertEquals(Map.of(13, 0.5, 42, 0.25),
				GearBonuses.active(data, List.of(1, 2, 3, 3, 3)));
	}

	@Test
	void unknownIdsAreIgnoredAndNullsAreRejected() {
		GearBonuses.Data data = GearBonuses.parse(fixture(FIXTURE));
		assertEquals(Map.of(), GearBonuses.active(data, List.of(-1, 0, 999)));
		assertThrows(NullPointerException.class, () -> GearBonuses.active(null));
		assertThrows(NullPointerException.class, () -> GearBonuses.active(data, null));
		assertThrows(NullPointerException.class,
				() -> GearBonuses.active(data, Arrays.asList(1, null)));
	}

	@Test
	void parserRejectsInconsistentData() {
		for (String invalid : List.of("2.9", "4294967298")) {
			String bad = FIXTURE.replace("\"pieces\": 2", "\"pieces\": " + invalid);
			assertThrows(IllegalStateException.class, () -> GearBonuses.parse(fixture(bad)));
		}
		assertThrows(IllegalStateException.class,
				() -> GearBonuses.parse(fixture(FIXTURE.replace("\"level\": 1", "\"level\": 2"))));
		assertThrows(IllegalStateException.class, () -> GearBonuses.parse(fixture("""
				{"schema": 2, "sets": []}
				""")));

		assertThrows(IllegalStateException.class, () -> GearBonuses.parse(fixture("""
				{"schema": 1, "sets": []}
				""")));

		assertThrows(IllegalStateException.class, () -> GearBonuses.parse(fixture("""
				{"schema": 1, "counts": {"sets": 2, "items": 2},
				 "sets": [{"id": 1, "name": "A", "items": [1, 2],
				           "tiers": [{"pieces": 2, "level": 1,
				                      "gains": [{"id": 13, "value": 0.5}]}]}]}
				""")));

		assertThrows(IllegalStateException.class, () -> GearBonuses.parse(fixture("""
				{"schema": 1, "sets": [
				  {"id": 1, "name": "A", "items": [1, 2],
				   "tiers": [{"pieces": 2, "level": 1,
				              "gains": [{"id": 13, "value": 0.5}]}]},
				  {"id": 2, "name": "B", "items": [2, 3],
				   "tiers": [{"pieces": 2, "level": 1,
				              "gains": [{"id": 42, "value": 0.1}]}]}]}
				""")));

		assertThrows(IllegalStateException.class, () -> GearBonuses.parse(fixture("""
				{"schema": 1, "sets": [
				  {"id": 1, "name": "A", "items": [1, 2],
				   "tiers": [{"pieces": 2, "level": 1,
				              "gains": [{"id": 56, "value": 0.5}]}]}]}
				""")));

		assertThrows(IllegalStateException.class, () -> GearBonuses.parse(fixture("""
				{"schema": 1, "sets": [
				  {"id": 1, "name": "A", "items": [1, 2],
				   "tiers": [
				     {"pieces": 2, "level": 1, "gains": [{"id": 13, "value": 0.5}]},
				     {"pieces": 2, "level": 2, "gains": [{"id": 13, "value": 0.5}]}
				   ]}]}
				""")));

		assertThrows(IllegalStateException.class, () -> GearBonuses.parse(fixture("""
				{"schema": 1, "sets": [
				  {"id": 1, "name": "A", "items": [1],
				   "tiers": [{"pieces": 2, "level": 1,
				              "gains": [{"id": 13, "value": 0.5}]}]}]}
				""")));
	}

	@Test
	void resourceHasAllFormalSetsAndCrossChecksMembership() throws IOException {
		JsonObject root = readResource();
		assertEquals(1, root.get("schema").getAsInt());
		JsonObject counts = root.getAsJsonObject("counts");
		assertEquals(75, counts.get("sets").getAsInt());
		assertEquals(230, counts.get("items").getAsInt());

		JsonArray sets = root.getAsJsonArray("sets");
		assertEquals(75, sets.size());
		Set<Integer> itemIds = new LinkedHashSet<>();
		Map<Integer, Integer> distribution = new TreeMap<>();
		for (JsonElement element : sets) {
			JsonObject set = element.getAsJsonObject();
			List<Integer> members = items(set);
			JsonArray tiers = set.getAsJsonArray("tiers");
			int maxPieces = tiers.get(tiers.size() - 1).getAsJsonObject()
					.get("pieces").getAsInt();
			assertEquals(maxPieces, members.size(),
					"set " + set.get("id") + " membership must match its highest tier");
			distribution.merge(maxPieces, 1, Integer::sum);

			for (int itemId : members) {
				assertTrue(itemIds.add(itemId), "item " + itemId + " appears in two sets");
			}
			for (JsonElement tierElement : tiers) {
				Map<Integer, Double> gains = gains(tierElement.getAsJsonObject());
				assertFalse(gains.isEmpty());
				for (Map.Entry<Integer, Double> gain : gains.entrySet()) {
					assertTrue(gain.getKey() >= 1 && gain.getKey() <= 55);
					assertTrue(Double.isFinite(gain.getValue()));
				}
			}
		}
		assertEquals(230, itemIds.size());
		assertEquals(Map.of(2, 25, 3, 20, 4, 30), distribution);
	}

	@Test
	void resourceActivatesTheHighestTierWithoutStacking() throws IOException {
		JsonObject root = readResource();
		JsonObject fourPiece = null;
		for (JsonElement element : root.getAsJsonArray("sets")) {
			JsonObject set = element.getAsJsonObject();
			if (items(set).size() == 4) {
				fourPiece = set;
				break;
			}
		}
		assertNotNull(fourPiece, "expected at least one four-piece set");
		List<Integer> members = items(fourPiece);
		Map<Integer, Double> expected = expectedTier(fourPiece, 4);

		assertEquals(expected, GearBonuses.active(members));
		assertEquals(expectedTier(fourPiece, 2),
				GearBonuses.active(members.subList(0, 2)));
		assertEquals(expectedTier(fourPiece, 3),
				GearBonuses.active(members.subList(0, 3)));

		Map<Integer, Double> naiveSum = new TreeMap<>();
		for (JsonElement tierElement : fourPiece.getAsJsonArray("tiers")) {
			for (Map.Entry<Integer, Double> gain : gains(tierElement.getAsJsonObject()).entrySet()) {
				naiveSum.merge(gain.getKey(), gain.getValue(), Double::sum);
			}
		}
		assertNotEquals(naiveSum, expected, "cumulative tiers must not be summed");
	}

	@Test
	void resourceAddsBonusesAcrossDifferentSets() throws IOException {
		JsonObject root = readResource();
		List<JsonObject> twoPieceSets = new ArrayList<>();
		for (JsonElement element : root.getAsJsonArray("sets")) {
			JsonObject set = element.getAsJsonObject();
			if (items(set).size() >= 2) {
				twoPieceSets.add(set);
			}
			if (twoPieceSets.size() == 2) {
				break;
			}
		}
		assertEquals(2, twoPieceSets.size());

		List<Integer> equipped = new ArrayList<>();
		equipped.addAll(items(twoPieceSets.get(0)).subList(0, 2));
		equipped.addAll(items(twoPieceSets.get(1)).subList(0, 2));

		Map<Integer, Double> expected = new TreeMap<>();
		for (JsonObject set : twoPieceSets) {
			for (Map.Entry<Integer, Double> gain : expectedTier(set, 2).entrySet()) {
				expected.merge(gain.getKey(), gain.getValue(), Double::sum);
			}
		}
		assertEquals(expected, GearBonuses.active(equipped));
	}
}
