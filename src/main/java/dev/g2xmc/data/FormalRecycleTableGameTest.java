package dev.g2xmc.data;

import java.util.HashSet;
import java.util.Set;

import com.google.gson.JsonParser;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** D136/D137: formal raw recycle table counts, decoded samples, strict parsing and fixture isolation. */
public final class FormalRecycleTableGameTest {
	@GameTest(maxTicks = 40)
	public void formalRecycleTableMatchesDecodedPositiveRows(GameTestHelper helper) {
		FormalRecycleTable table = FormalRecycleTable.current();
		helper.assertTrue(table.size() == 515,
				"formal recycle table must contain 515 decoded positive rows, got " + table.size());
		helper.assertTrue(table.totalRows() == 1516,
				"formal recycle table must track all 1516 decoded rows, got " + table.totalRows());
		helper.assertTrue(table.count("equipment") == 304 && table.count("use") == 0
						&& table.count("misc") == 173 && table.count("upgrade_mods") == 38,
				"section counts must be 304/0/173/38, got " + table.counts());
		helper.assertTrue(table.count("equipment") + table.count("use") + table.count("misc")
						+ table.count("upgrade_mods") == table.size(),
				"declared section counts must sum to 515");

		FormalRecycleTable.Entry equipment = table.entry("equipment:1");
		helper.assertTrue(equipment != null
						&& equipment.raw() == 2.0 && equipment.field().equals("bullet_rate")
						&& "eq_0001".equals(equipment.catalogueId())
						&& "NewEnumerator4".equals(equipment.qualityEnum()),
				"equipment:1 must keep decoded bullet_rate 2.0, eq_0001 and NewEnumerator4, got " + equipment);
		FormalRecycleTable.Entry second = table.entry("equipment:2");
		helper.assertTrue(second != null && Math.abs(second.raw() - 0.20000000298023224) < 1e-12
						&& second.globalId() == 2 && "NewEnumerator5".equals(second.qualityEnum()),
				"equipment:2 must keep its decoded bullet_rate and NewEnumerator5, got " + second);
		FormalRecycleTable.Entry mismatch = table.entry("equipment:144");
		helper.assertTrue(mismatch != null
						&& Math.abs(mismatch.raw() - 1.2000000476837158) < 1e-12
						&& "eq_0144".equals(mismatch.catalogueId())
						&& "NewEnumerator6".equals(mismatch.qualityEnum()),
				"equipment:144 must preserve original quality enum NewEnumerator6, got " + mismatch);
		helper.assertTrue(table.entry("equipment:26") == null,
				"zero-rate equipment row 26 must be omitted from the formal resource");
		helper.assertTrue(table.entry("equipment:395") == null,
				"zero-rate equipment row 395 must be a no-output control in source data");

		FormalRecycleTable.Entry misc = table.entry("misc:771");
		helper.assertTrue(misc != null && misc.raw() == 450.0
						&& misc.field().equals("price_bullet") && misc.catalogueId() == null
						&& misc.qualityEnum() == null,
				"misc:771 must keep decoded price_bullet 450.0 and no equipment quality enum, got " + misc);
		FormalRecycleTable.Entry upgrade = table.entry("upgrade_mods:1440");
		helper.assertTrue(upgrade != null && upgrade.raw() == 120.0
						&& upgrade.field().equals("price_bullet"),
				"upgrade_mods:1440 must keep decoded price_bullet 120.0, got " + upgrade);
		FormalRecycleTable.Entry upgradeLast = table.entry("upgrade_mods:1477");
		helper.assertTrue(upgradeLast != null && upgradeLast.raw() == 240.0,
				"upgrade_mods:1477 must keep decoded price_bullet 240.0, got " + upgradeLast);
		helper.assertTrue(table.entry("use:667") == null,
				"use rows have no positive recycle field and must be absent");

		Set<String> keys = new HashSet<>();
		for (FormalRecycleTable.Entry entry : table.entries()) {
			helper.assertTrue(keys.add(entry.key()), "recycle keys must be unique: " + entry.key());
			helper.assertTrue(Double.isFinite(entry.raw()) && entry.raw() > 0.0,
					"formal recycle entries must all be positive finite raw values: " + entry);
			helper.assertTrue(entry.catalogueId() == null || entry.section().equals("equipment"),
					"only equipment rows may carry a catalogue id: " + entry);
			if (entry.section().equals("equipment")) {
				helper.assertTrue(entry.qualityEnum() != null
								&& FormalRecycleTable.EQUIPMENT_QUALITY_ENUMS.contains(entry.qualityEnum()),
						"equipment rows must preserve an original quality enum: " + entry);
			} else {
				helper.assertTrue(entry.qualityEnum() == null,
						"non-equipment rows must not carry a quality enum: " + entry);
			}
		}
		helper.assertTrue(keys.size() == 515, "all 515 recycle keys must be unique");
		helper.assertTrue(table.entry("test_fixture:1") == null,
				"test fixtures must not be added to the formal recycle table");
		helper.succeed();
	}

	private static final String VALID_ROW_PARSER_JSON = """
			{
			  "schema": 1,
			  "total_rows": 3,
			  "counts": {"equipment": 1, "use": 0, "misc": 0, "upgrade_mods": 0},
			  "entries": [
			    {"key": "equipment:1", "section": "equipment", "global_id": 1,
			     "catalogue_id": "eq_0001", "quality_enum": "NewEnumerator4",
			     "field": "bullet_rate", "raw": 2.0}
			  ]
			}
			""";

	private static final String MISC_WITH_CATALOGUE_JSON = """
			{
			  "schema": 1,
			  "total_rows": 3,
			  "counts": {"equipment": 0, "use": 0, "misc": 1, "upgrade_mods": 0},
			  "entries": [
			    {"key": "misc:771", "section": "misc", "global_id": 771,
			     "catalogue_id": "eq_0001", "field": "price_bullet", "raw": 450.0}
			  ]
			}
			""";

	private static void expectRejected(GameTestHelper helper, String json, String needle) {
		boolean rejected = false;
		String message = "";
		try {
			FormalRecycleTable.parse(JsonParser.parseString(json).getAsJsonObject());
		} catch (RuntimeException expectedFailure) {
			rejected = true;
			message = expectedFailure.getMessage() == null ? "" : expectedFailure.getMessage();
		}
		helper.assertTrue(rejected, "malformed recycle table must be rejected: " + needle);
		helper.assertTrue(message.contains(needle),
				"rejection should mention '" + needle + "', got: " + message);
	}

	@GameTest(maxTicks = 40)
	public void formalRecycleTableParserRejectsMalformedRows(GameTestHelper helper) {
		FormalRecycleTable valid = FormalRecycleTable.parse(
				JsonParser.parseString(VALID_ROW_PARSER_JSON).getAsJsonObject());
		helper.assertTrue(valid.size() == 1 && valid.totalRows() == 3
						&& valid.count("equipment") == 1,
				"a valid minimal formal table must parse");

		expectRejected(helper,
				VALID_ROW_PARSER_JSON.replace("\"global_id\": 1,", ""),
				"recycle row is missing numeric global_id");
		expectRejected(helper,
				VALID_ROW_PARSER_JSON.replace("\"raw\": 2.0", "\"raw\": 0.0"),
				"formal recycle raw must be finite and > 0");
		expectRejected(helper,
				VALID_ROW_PARSER_JSON.replace("\"section\": \"equipment\"", "\"section\": \"boss\""),
				"unknown recycle section boss");
		expectRejected(helper,
				VALID_ROW_PARSER_JSON.replace("\"equipment\": 1", "\"equipment\": 2"),
				"recycle count mismatch for section equipment");
		expectRejected(helper,
				VALID_ROW_PARSER_JSON.replace(
						"\"equipment\": 1, \"use\": 0, \"misc\": 0, \"upgrade_mods\": 0",
						"\"equipment\": 1"),
				"recycle table is missing count for section use");
		expectRejected(helper,
				VALID_ROW_PARSER_JSON.replace("\"total_rows\": 3", "\"total_rows\": 0"),
				"recycle total_rows must be >= 1");
		expectRejected(helper, MISC_WITH_CATALOGUE_JSON,
				"non-equipment recycle entry must not carry a catalogue id");
		expectRejected(helper,
				VALID_ROW_PARSER_JSON.replace("\"quality_enum\": \"NewEnumerator4\",", ""),
				"equipment recycle entry needs a quality enum");
		expectRejected(helper,
				VALID_ROW_PARSER_JSON.replace("\"NewEnumerator4\"", "\"NewEnumerator1\""),
				"equipment recycle entry has unknown quality enum NewEnumerator1");
		helper.succeed();
	}
}
