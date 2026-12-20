package dev.g2xmc.data;

import java.util.HashSet;
import java.util.Set;

import com.google.gson.JsonParser;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** D146: formal S08 food candidate list matches the original 11 ids and rejects bad rows. */
public final class FormalS08FoodTableGameTest {
	@GameTest(maxTicks = 40)
	public void formalS08FoodTableMatchesOriginalListAndRejectsMalformed(GameTestHelper helper) {
		FormalS08FoodTable table = FormalS08FoodTable.current();
		helper.assertTrue(table.size() == 11,
				"S08 food table must contain exactly 11 foods, got " + table.size());
		helper.assertTrue(table.globalIds().equals(FormalS08FoodTable.EXPECTED_GLOBAL_IDS),
				"S08 food ids must keep original order, got " + table.globalIds());
		helper.assertFalse(table.contains(667), "S08 food table must exclude global id 667");
		FormalS08FoodTable.Entry food668 = table.entry(668);
		helper.assertTrue(food668 != null && !food668.name().isBlank()
						&& "NewEnumerator3".equals(food668.kindEnum())
						&& "NewEnumerator4".equals(food668.rarityEnum())
						&& food668.priceMoney() == 30.0
						&& food668.priceBullet() == 0.0
						&& !food668.typeText().isBlank()
						&& food668.typeText().contains("{X}")
						&& !food668.flavour().isBlank()
						&& food668.icon() == -122,
				"S08 food 668 must carry decoded name/kind/rarity, price 30/0, type_text with {X}, flavour and icon -122");
		helper.assertTrue(table.entry(714) != null && !table.entry(714).name().isBlank()
						&& table.entry(714).icon() == -210,
				"S08 food 714 must be present with original icon -210");
		helper.assertTrue(table.entry(672) != null
						&& "NewEnumerator3".equals(table.entry(672).rarityEnum())
						&& table.entry(672).priceMoney() == 30.0,
				"S08 food 672 must keep decoded rarity NewEnumerator3 and price_money 30");
		helper.assertTrue(table.entry(1) == null && table.entry(9999) == null,
				"non-S08 items must not appear in the food table");

		Set<Integer> ids = new HashSet<>();
		for (FormalS08FoodTable.Entry entry : table.entries()) {
			helper.assertTrue(ids.add(entry.globalId()),
					"S08 food ids must be unique: " + entry.globalId());
			helper.assertTrue(entry.globalId() != 667, "667 must never enter the S08 food table");
			helper.assertTrue(!entry.name().isBlank() && !entry.kindEnum().isBlank()
							&& !entry.rarityEnum().isBlank()
							&& entry.priceMoney() > 0.0 && entry.priceBullet() >= 0.0
							&& !entry.typeText().isBlank() && entry.typeText().contains("{X}")
							&& !entry.flavour().isBlank() && entry.icon() < 0,
					"S08 food rows must carry non-blank decoded strings, {X} placeholder, valid prices and original icon: " + entry);
		}
		helper.assertTrue(ids.size() == 11, "all 11 S08 food ids must be unique");
		helper.assertTrue(table.entry(690) == null,
				"test fixtures must not be added to the formal S08 food table");

		String valid = "{\"schema\": 1, \"foods\": [" + row(668, "a") + ", " + row(672, "b")
				+ ", " + row(674, "c") + ", " + row(675, "d") + ", " + row(676, "e")
				+ ", " + row(680, "f") + ", " + row(681, "g") + ", " + row(682, "h")
				+ ", " + row(691, "i") + ", " + row(692, "j") + ", " + row(714, "k") + "]}";
		helper.assertTrue(FormalS08FoodTable.parse(
				JsonParser.parseString(valid).getAsJsonObject()).size() == 11,
				"a structurally valid 11-row list parses");
		expectRejected(helper, "unsupported S08 food table schema",
				valid.replace("\"schema\": 1", "\"schema\": 2"));
		expectRejected(helper, "S08 food table must contain exactly 11 entries",
				valid.replace(", " + row(714, "k"), ""));
		expectRejected(helper, "duplicate S08 food global id 668",
				valid.replace("\"global_id\": 672", "\"global_id\": 668"));
		expectRejected(helper, "S08 food list must not include 667",
				valid.replace("\"global_id\": 714", "\"global_id\": 667"));
		expectRejected(helper, "S08 food name must not be blank",
				valid.replace("\"name\": \"a\"", "\"name\": \" \""));
		expectRejected(helper, "S08 food row is missing string kind_enum",
				valid.replace(row(668, "a"), row(668, "a").replace(
						", \"kind_enum\": \"NewEnumerator3\"", "")));
		expectRejected(helper, "S08 food order must match original list at index 0",
				valid.replace("\"global_id\": 668", "\"global_id\": 715"));
		expectRejected(helper, "S08 food row is missing string rarity_enum",
				valid.replace(", \"rarity_enum\": \"NewEnumerator4\"", ""));
		expectRejected(helper, "S08 food price_money must be finite and > 0",
				valid.replace("\"price_money\": 30.0", "\"price_money\": 0.0"));
		expectRejected(helper, "S08 food price_bullet must be finite and >= 0",
				valid.replace("\"price_bullet\": 0.0", "\"price_bullet\": -1.0"));
		expectRejected(helper, "S08 food row is missing numeric price_money",
				valid.replace("\"price_money\": 30.0", "\"price_money\": \"30\""));
		expectRejected(helper, "S08 food row is missing string type_text",
				valid.replace(row(668, "a"), row(668, "a").replace(
						", \"type_text\": \"restore {X} food\"", "")));
		expectRejected(helper, "S08 food type_text must not be blank",
				valid.replace("\"type_text\": \"restore {X} food\"", "\"type_text\": \" \""));
		expectRejected(helper, "S08 food type_text must retain the literal {X} placeholder",
				valid.replace("\"type_text\": \"restore {X} food\"", "\"type_text\": \"restore food\""));
		expectRejected(helper, "S08 food row is missing string flavour",
				valid.replace(row(668, "a"), row(668, "a").replace(
						", \"flavour\": \"fixture flavour\"", "")));
		expectRejected(helper, "S08 food flavour must not be blank",
				valid.replace("\"flavour\": \"fixture flavour\"", "\"flavour\": \" \""));
		expectRejected(helper, "S08 food row is missing numeric icon",
				valid.replace(", \"icon\": -1", ""));
		expectRejected(helper, "S08 food row has invalid integer icon",
				valid.replace("\"icon\": -1", "\"icon\": -1.5"));
		helper.succeed();
	}

	private static String row(int globalId, String name) {
		return "{\"global_id\": " + globalId + ", \"name\": \"" + name
				+ "\", \"kind_enum\": \"NewEnumerator3\", \"rarity_enum\": \"NewEnumerator4\", "
				+ "\"price_money\": 30.0, \"price_bullet\": 0.0, "
				+ "\"type_text\": \"restore {X} food\", \"flavour\": \"fixture flavour\", \"icon\": -1}";
	}

	private static void expectRejected(GameTestHelper helper, String needle, String json) {
		boolean rejected = false;
		String message = "";
		try {
			FormalS08FoodTable.parse(JsonParser.parseString(json).getAsJsonObject());
		} catch (RuntimeException expectedFailure) {
			rejected = true;
			message = expectedFailure.getMessage() == null ? "" : expectedFailure.getMessage();
		}
		helper.assertTrue(rejected, "malformed S08 food table must be rejected: " + needle);
		helper.assertTrue(message.contains(needle),
				"rejection should mention '" + needle + "', got: " + message);
	}
}
