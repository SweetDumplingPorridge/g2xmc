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
		helper.assertTrue(table.entry(668) != null && !table.entry(668).name().isBlank()
						&& "NewEnumerator3".equals(table.entry(668).kindEnum())
						&& "NewEnumerator4".equals(table.entry(668).rarityEnum())
						&& table.entry(668).priceMoney() == 30.0
						&& table.entry(668).priceBullet() == 0.0,
				"S08 food 668 must carry decoded name/kind/rarity and price 30/0");
		helper.assertTrue(table.entry(714) != null && !table.entry(714).name().isBlank(),
				"S08 food 714 must be present");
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
							&& entry.priceMoney() > 0.0 && entry.priceBullet() >= 0.0,
					"S08 food rows must carry non-blank decoded strings and valid raw prices: " + entry);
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
		helper.succeed();
	}

	private static String row(int globalId, String name) {
		return "{\"global_id\": " + globalId + ", \"name\": \"" + name
				+ "\", \"kind_enum\": \"NewEnumerator3\", \"rarity_enum\": \"NewEnumerator4\", "
				+ "\"price_money\": 30.0, \"price_bullet\": 0.0}";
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
