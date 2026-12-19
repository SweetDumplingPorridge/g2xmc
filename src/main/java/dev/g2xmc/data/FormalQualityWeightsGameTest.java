package dev.g2xmc.data;

import com.google.gson.JsonParser;

import dev.g2xmc.equipment.EquipmentQuality;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** D138: decoded quality weights, strict parsing and fixed-seed draw prototype. */
public final class FormalQualityWeightsGameTest {
	@GameTest(maxTicks = 40)
	public void formalQualityWeightsMatchDecodedTableAndRollSeeded(GameTestHelper helper) {
		FormalQualityWeights table = FormalQualityWeights.current();
		helper.assertTrue(table.weights().size() == 6,
				"formal quality weights must contain six tiers, got " + table.weights().size());
		double[] expected = {
				0.36893999576568604, 0.30847999453544617, 0.22924000024795532,
				0.0646200031042099, 0.021539999172091484, 0.007180000189691782};
		String[] sourceIds = {
				"LV_1_bad", "LV_2_nomal", "LV_3_good", "LV_4_very_good", "LV_5_epic", "LV_6_forget"};
		for (int code = 0; code < expected.length; code++) {
			EquipmentQuality quality = EquipmentQuality.byCode(code);
			FormalQualityWeights.Weight weight = table.weight(quality);
			helper.assertTrue(weight != null && weight.quality() == quality && weight.code() == code
							&& weight.sourceId().equals(sourceIds[code])
							&& Math.abs(weight.weight() - expected[code]) < 1e-12,
					"decoded weight row " + code + " must match the source, got " + weight);
		}
		helper.assertTrue(Math.abs(table.totalWeight() - 1.0) < FormalQualityWeights.SUM_TOLERANCE,
				"decoded weights must sum to 1, got " + table.totalWeight());

		long[] seeds = {4096L, 608L, 0L, 2048L, 5760L, 5189L};
		EquipmentQuality[] outcomes = {
				EquipmentQuality.BAD, EquipmentQuality.NORMAL, EquipmentQuality.GOOD,
				EquipmentQuality.VERY_GOOD, EquipmentQuality.EPIC, EquipmentQuality.FORGET};
		for (int i = 0; i < seeds.length; i++) {
			helper.assertTrue(table.roll(seeds[i]) == outcomes[i],
					"seed " + seeds[i] + " must draw " + outcomes[i] + ", got "
							+ table.roll(seeds[i]));
			helper.assertTrue(table.roll(seeds[i]) == table.roll(seeds[i]),
					"the fixed-seed draw must be deterministic");
		}
		helper.assertTrue(table.roll(42L) == table.roll(42L),
				"the fixed-seed draw must be deterministic for any defined seed");

		String valid = """
				{"schema": 1, "weights": [
				  {"quality": "bad", "code": 0, "source_id": "q0", "weight": 0.1},
				  {"quality": "normal", "code": 1, "source_id": "q1", "weight": 0.1},
				  {"quality": "good", "code": 2, "source_id": "q2", "weight": 0.1},
				  {"quality": "very_good", "code": 3, "source_id": "q3", "weight": 0.1},
				  {"quality": "epic", "code": 4, "source_id": "q4", "weight": 0.1},
				  {"quality": "forget", "code": 5, "source_id": "q5", "weight": 0.5}
				]}
				""";
		helper.assertTrue(FormalQualityWeights.parse(
				JsonParser.parseString(valid).getAsJsonObject()).weights().size() == 6,
				"a valid six-tier table must parse");
		expectRejected(helper, valid.replace("\"quality\": \"bad\"", "\"quality\": \"unknown\""),
				"unknown equipment quality: unknown");
		expectRejected(helper, valid.replace("\"code\": 0", "\"code\": 1"),
				"quality weight code 1 does not match bad (0)");
		expectRejected(helper, valid.replace("\"weight\": 0.5", "\"weight\": 0.0"),
				"quality weight must be finite and > 0");
		expectRejected(helper, valid.replace("\"weight\": 0.5", "\"weight\": 0.9"),
				"quality weights must sum to 1 within 1e-5");
		expectRejected(helper, valid.replace("\"source_id\": \"q0\"", "\"source_id\": \" \""),
				"quality weight source id must not be blank");
		expectRejected(helper, "{\"schema\": 1, \"weights\": []}",
				"quality weights must contain exactly 6 tiers");
		expectRejected(helper, "{\"schema\": 1, \"weights\": {}}",
				"quality weights must be an array");
		expectRejected(helper, valid.replace("\"code\": 0", "\"code\": 0.5"),
				"quality weight row has invalid integer code");
		expectRejected(helper, valid.replace("\"weight\": 0.5", "\"weight\": \"0.5\""),
				"quality weight row is missing numeric weight");
		expectRejected(helper, valid.replace("\"schema\": 1", "\"schema\": \"1\""),
				"quality weights table is missing numeric schema");
		helper.succeed();
	}

	private static void expectRejected(GameTestHelper helper, String json, String needle) {
		boolean rejected = false;
		String message = "";
		try {
			FormalQualityWeights.parse(JsonParser.parseString(json).getAsJsonObject());
		} catch (RuntimeException expectedFailure) {
			rejected = true;
			message = expectedFailure.getMessage() == null ? "" : expectedFailure.getMessage();
		}
		helper.assertTrue(rejected, "malformed quality weights must be rejected: " + needle);
		helper.assertTrue(message.contains(needle),
				"rejection should mention '" + needle + "', got: " + message);
	}
}
