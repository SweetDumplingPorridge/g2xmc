package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import dev.g2xmc.data.ItemDefinitions;

class ItemDefinitionsTest {
	private static final String RESOURCE = "/data/g2xmc/gameplay/items.json";

	private static JsonObject realRoot() {
		try (InputStream in = ItemDefinitionsTest.class.getResourceAsStream(RESOURCE)) {
			assertNotNull(in, "missing classpath resource " + RESOURCE);
			return JsonParser.parseReader(
					new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException failure) {
			throw new AssertionError("could not read " + RESOURCE, failure);
		}
	}

	private static JsonObject mutateReal() {
		return realRoot().deepCopy();
	}

	private static JsonArray items(JsonObject root) {
		return root.getAsJsonArray("items");
	}

	private static JsonObject row(JsonObject root, int index) {
		return items(root).get(index).getAsJsonObject();
	}

	private static void assertRejected(JsonObject root) {
		assertThrows(IllegalStateException.class, () -> ItemDefinitions.parse(root));
	}

	@Test
	void realTableLoadsAll1516RowsInGlobalIdOrder() {
		ItemDefinitions definitions = ItemDefinitions.parse(realRoot());
		Map<Integer, ItemDefinitions.Entry> entries = definitions.entries();

		assertEquals(1516, entries.size());
		assertEquals(1516, entries.keySet().stream().distinct().count());
		List<Integer> keys = new ArrayList<>(entries.keySet());
		for (int index = 0; index < 1516; index++) {
			assertEquals(index + 1, keys.get(index));
		}
		assertNull(definitions.get(0));
		assertNull(definitions.get(1517));

		for (int globalId = 1; globalId <= 1516; globalId++) {
			ItemDefinitions.Entry entry = definitions.get(globalId);
			assertNotNull(entry, "missing global id " + globalId);
			assertEquals(entry, entries.get(globalId));
			assertEquals(globalId, entry.globalId());

			String section;
			String prefix;
			if (globalId <= 666) {
				section = "equipment";
				prefix = "eq";
			} else if (globalId <= 770 || globalId == 1516) {
				section = "use";
				prefix = "use";
			} else if (globalId <= 1439) {
				section = "misc";
				prefix = "misc";
			} else {
				section = "upgrade_mods";
				prefix = "upgrade";
			}
			assertEquals(section, entry.section(), "section at " + globalId);
			assertEquals(prefix + "_" + String.format("%04d", globalId), entry.id());
			assertFalse(entry.name().isBlank());
			assertFalse(entry.kindEnum().isBlank());
			assertTrue(entry.rarityEnum().startsWith("NewEnumerator"));
			assertTrue(entry.quality() >= 1 && entry.quality() <= 6);
			assertTrue(Double.isFinite(entry.money()) && entry.money() >= 0.0);
			assertTrue(Double.isFinite(entry.bullet()) && entry.bullet() >= 0.0);
			if (section.equals("equipment")) {
				assertTrue(entry.levelNeed() >= 0);
				assertTrue(entry.suitId() >= 0);
			} else {
				assertEquals(0, entry.levelNeed());
				assertEquals(0, entry.suitId());
			}
		}
		assertEquals("eq_0001", definitions.get(1).id());
		assertEquals("use_0667", definitions.get(667).id());
		assertEquals("use_1516", definitions.get(1516).id());
		assertEquals("misc_0771", definitions.get(771).id());
		assertEquals("upgrade_1440", definitions.get(1440).id());
	}

	@Test
	void entriesMapIsImmutable() {
		ItemDefinitions definitions = ItemDefinitions.parse(realRoot());
		Map<Integer, ItemDefinitions.Entry> entries = definitions.entries();
		ItemDefinitions.Entry existing = definitions.get(1);
		assertThrows(UnsupportedOperationException.class, () -> entries.put(0, existing));
		assertThrows(UnsupportedOperationException.class, entries::clear);
		assertThrows(UnsupportedOperationException.class, () -> entries.remove(1));
		assertEquals(1516, definitions.entries().size());
	}

	@Test
	void qualityMapsSparseRarityEnumsToTierOneThroughSix() {
		String[] rarity = {
				"NewEnumerator0", "NewEnumerator3", "NewEnumerator4",
				"NewEnumerator5", "NewEnumerator6", "NewEnumerator7"};
		for (int index = 0; index < rarity.length; index++) {
			ItemDefinitions.Entry entry = new ItemDefinitions.Entry(
					"eq_0001", 1, "equipment", "name", rarity[index], "NewEnumerator0",
					0, 0, 0.0, 0.0);
			assertEquals(index + 1, entry.quality());
		}
		ItemDefinitions.Entry bad = new ItemDefinitions.Entry(
				"eq_0001", 1, "equipment", "name", "NewEnumerator1", "NewEnumerator0",
				0, 0, 0.0, 0.0);
		assertThrows(IllegalArgumentException.class, bad::quality);
	}

	@Test
	void rejectsBadSchemaAndContainerShape() {
		JsonObject wrongSchema = mutateReal();
		wrongSchema.addProperty("schema", 2);
		assertRejected(wrongSchema);

		JsonObject stringSchema = mutateReal();
		stringSchema.addProperty("schema", "1");
		assertRejected(stringSchema);

		JsonObject missingSchema = mutateReal();
		missingSchema.remove("schema");
		assertRejected(missingSchema);

		JsonObject missingItems = mutateReal();
		missingItems.remove("items");
		assertRejected(missingItems);

		JsonObject objectItems = mutateReal();
		objectItems.add("items", new JsonObject());
		assertRejected(objectItems);

		JsonObject nonObjectRow = mutateReal();
		items(nonObjectRow).set(0, new JsonPrimitive("row"));
		assertRejected(nonObjectRow);

		JsonObject tooShort = mutateReal();
		items(tooShort).remove(1515);
		assertRejected(tooShort);

		JsonObject tooLong = mutateReal();
		items(tooLong).add(items(tooLong).get(0).deepCopy());
		assertRejected(tooLong);
	}

	@Test
	void rejectsMissingFields() {
		String[] fields = {
				"id", "global_id", "section", "name", "rarity_enum",
				"kind_enum", "level_need", "suit_id", "money", "bullet"};
		for (String field : fields) {
			JsonObject root = mutateReal();
			row(root, 0).remove(field);
			assertRejected(root);
		}
	}

	@Test
	void rejectsWrongJsonTypes() {
		assertFieldTypeRejected("id", new JsonPrimitive(1));
		assertFieldTypeRejected("global_id", new JsonPrimitive("1"));
		assertFieldTypeRejected("global_id", new JsonPrimitive(1.5));
		assertFieldTypeRejected("global_id", new JsonPrimitive(true));
		assertFieldTypeRejected("section", new JsonPrimitive(1));
		assertFieldTypeRejected("name", JsonNull.INSTANCE);
		assertFieldTypeRejected("rarity_enum", new JsonPrimitive(4));
		assertFieldTypeRejected("kind_enum", new JsonPrimitive(0));
		assertFieldTypeRejected("level_need", new JsonPrimitive("0"));
		assertFieldTypeRejected("level_need", new JsonPrimitive(0.5));
		assertFieldTypeRejected("suit_id", new JsonPrimitive("0"));
		assertFieldTypeRejected("suit_id", new JsonPrimitive(0.5));
		assertFieldTypeRejected("money", new JsonPrimitive("0"));
		assertFieldTypeRejected("money", new JsonPrimitive(true));
		assertFieldTypeRejected("bullet", new JsonPrimitive("0"));
		assertFieldTypeRejected("bullet", new JsonPrimitive(false));

		JsonObject nullMoney = mutateReal();
		row(nullMoney, 0).add("money", JsonNull.INSTANCE);
		assertRejected(nullMoney);
	}

	private static void assertFieldTypeRejected(String field, JsonElement value) {
		JsonObject root = mutateReal();
		row(root, 0).add(field, value);
		assertRejected(root);
	}

	@Test
	void rejectsUnknownEnumsAndValues() {
		JsonObject badSection = mutateReal();
		row(badSection, 0).addProperty("section", "other");
		assertRejected(badSection);

		JsonObject badRarity = mutateReal();
		row(badRarity, 0).addProperty("rarity_enum", "NewEnumerator1");
		assertRejected(badRarity);

		JsonObject blankName = mutateReal();
		row(blankName, 0).addProperty("name", "  ");
		assertRejected(blankName);

		JsonObject blankKind = mutateReal();
		row(blankKind, 0).addProperty("kind_enum", "");
		assertRejected(blankKind);

		JsonObject badId = mutateReal();
		row(badId, 0).addProperty("id", "eq_1");
		assertRejected(badId);

		JsonObject wrongPrefix = mutateReal();
		row(wrongPrefix, 0).addProperty("id", "use_0001");
		assertRejected(wrongPrefix);
	}

	@Test
	void rejectsSectionRangeViolations() {
		JsonObject equipmentTooHigh = mutateReal();
		row(equipmentTooHigh, 0).addProperty("global_id", 667);
		row(equipmentTooHigh, 0).addProperty("id", "eq_0667");
		assertRejected(equipmentTooHigh);

		JsonObject useTooLow = mutateReal();
		row(useTooLow, 666).addProperty("global_id", 666);
		row(useTooLow, 666).addProperty("id", "use_0666");
		assertRejected(useTooLow);

		JsonObject useGap = mutateReal();
		row(useGap, 770).addProperty("section", "use");
		row(useGap, 770).addProperty("id", "use_0771");
		assertRejected(useGap);

		JsonObject miscTooLow = mutateReal();
		row(miscTooLow, 770).addProperty("global_id", 770);
		row(miscTooLow, 770).addProperty("id", "misc_0770");
		assertRejected(miscTooLow);

		JsonObject miscTooHigh = mutateReal();
		row(miscTooHigh, 1438).addProperty("global_id", 1440);
		row(miscTooHigh, 1438).addProperty("id", "misc_1440");
		assertRejected(miscTooHigh);

		JsonObject upgradeTooLow = mutateReal();
		row(upgradeTooLow, 1514).addProperty("global_id", 1439);
		row(upgradeTooLow, 1514).addProperty("id", "upgrade_1439");
		assertRejected(upgradeTooLow);

		JsonObject upgradeTooHigh = mutateReal();
		row(upgradeTooHigh, 1514).addProperty("global_id", 1516);
		row(upgradeTooHigh, 1514).addProperty("id", "upgrade_1516");
		assertRejected(upgradeTooHigh);

		JsonObject negativeId = mutateReal();
		row(negativeId, 0).addProperty("global_id", -1);
		assertRejected(negativeId);

		JsonObject zeroId = mutateReal();
		row(zeroId, 0).addProperty("global_id", 0);
		assertRejected(zeroId);
	}

	@Test
	void rejectsFieldRangeViolations() {
		JsonObject negativeMoney = mutateReal();
		row(negativeMoney, 0).addProperty("money", -0.1);
		assertRejected(negativeMoney);

		JsonObject negativeBullet = mutateReal();
		row(negativeBullet, 0).addProperty("bullet", -0.1);
		assertRejected(negativeBullet);

		JsonObject nonEquipmentLevel = mutateReal();
		row(nonEquipmentLevel, 666).addProperty("level_need", 1);
		assertRejected(nonEquipmentLevel);

		JsonObject nonEquipmentSuit = mutateReal();
		row(nonEquipmentSuit, 666).addProperty("suit_id", 1);
		assertRejected(nonEquipmentSuit);

		JsonObject negativeEquipmentLevel = mutateReal();
		row(negativeEquipmentLevel, 0).addProperty("level_need", -1);
		assertRejected(negativeEquipmentLevel);

		JsonObject negativeEquipmentSuit = mutateReal();
		row(negativeEquipmentSuit, 0).addProperty("suit_id", -1);
		assertRejected(negativeEquipmentSuit);

		JsonObject unknownSet = mutateReal();
		row(unknownSet, 0).addProperty("suit_id", 76);
		assertRejected(unknownSet);

		JsonObject nanMoney = mutateReal();
		row(nanMoney, 0).add("money", new JsonPrimitive(Double.NaN));
		assertRejected(nanMoney);

		JsonObject infiniteBullet = mutateReal();
		row(infiniteBullet, 0).add("bullet", new JsonPrimitive(Double.POSITIVE_INFINITY));
		assertRejected(infiniteBullet);
	}

	@Test
	void rejectsDuplicateGlobalIds() {
		JsonObject duplicate = mutateReal();
		row(duplicate, 1).addProperty("global_id", 1);
		row(duplicate, 1).addProperty("id", "eq_0001");
		assertRejected(duplicate);

		JsonObject duplicateUse = mutateReal();
		row(duplicateUse, 104).addProperty("global_id", 667);
		row(duplicateUse, 104).addProperty("id", "use_0667");
		assertRejected(duplicateUse);
	}

	@Test
	void rejectsMissingGlobalIdsEvenWhenArraySizeMatches() {
		JsonObject swapped = mutateReal();
		row(swapped, 0).addProperty("global_id", 2);
		row(swapped, 0).addProperty("id", "eq_0002");
		assertRejected(swapped);
	}
}
