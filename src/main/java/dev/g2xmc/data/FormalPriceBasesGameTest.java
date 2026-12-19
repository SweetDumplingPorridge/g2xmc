package dev.g2xmc.data;

import java.util.HashSet;
import java.util.Set;

import com.google.gson.JsonParser;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** D150: formal six-tier price bases and read-only recycle candidate midpoint checks. */
public final class FormalPriceBasesGameTest {
	@GameTest(maxTicks = 40)
	public void formalPriceBasesAndRecycleMidpointMatchSourceSamples(GameTestHelper helper) {
		FormalPriceBases bases = FormalPriceBases.current();
		helper.assertTrue(bases.tiers().size() == 6, "price bases must contain six tiers");
		Set<String> enums = new HashSet<>();
		for (int index = 0; index < bases.tiers().size(); index++) {
			FormalPriceBases.Tier tier = bases.tiers().get(index);
			helper.assertTrue(tier.code() == index && enums.add(tier.qualityEnum()),
					"price base codes must be 0..5 with unique original enums, got " + tier);
		}
		helper.assertTrue(bases.tiers().get(0).qualityEnum().equals("NewEnumerator0")
						&& bases.tiers().get(0).bulletBase() == 60.0
						&& bases.tiers().get(0).moneyBase() == 100.0,
				"first price base must be NewEnumerator0 60 bullet / 100 money");
		helper.assertTrue(bases.tiers().get(4).qualityEnum().equals("NewEnumerator6")
						&& bases.tiers().get(4).bulletBase() == 270.0
						&& bases.tiers().get(4).moneyBase() == 355.0,
				"NewEnumerator6 price base must be 270 bullet / 355 money");
		helper.assertTrue(bases.tiers().get(5).qualityEnum().equals("NewEnumerator7")
						&& bases.tiers().get(5).bulletBase() == 360.0
						&& bases.tiers().get(5).moneyBase() == 600.0,
				"NewEnumerator7 price base must be 360 bullet / 600 money");

		FormalRecycleTable table = FormalRecycleTable.current();
		FormalRecycleTable.Entry eq144 = table.entry("equipment:144");
		double candidate144 = RecycleMidpoint.candidate(eq144, bases);
		helper.assertTrue(Math.abs(candidate144 - 340.2) < 0.001,
				"equipment 144 candidate must be 340.2, got " + candidate144);
		double wrong144 = bases.bulletBase("NewEnumerator5") * eq144.raw() * 1.05;
		helper.assertTrue(Math.abs(wrong144 - 226.8) < 0.001 && Math.abs(candidate144 - wrong144) > 100.0,
				"using display enum NewEnumerator5 must give 226.8 and not match 144");
		FormalRecycleTable.Entry eq2 = table.entry("equipment:2");
		double candidate2 = RecycleMidpoint.candidate(eq2, bases);
		helper.assertTrue(Math.abs(candidate2 - 37.8) < 0.001 && candidate2 > 0.0,
				"equipment 2 candidate must stay fractional near 37.8, got " + candidate2);
		helper.assertTrue((int) eq2.raw() == 0, "equipment 2 rate must not be truncated to integer 0");
		FormalRecycleTable.Entry misc771 = table.entry("misc:771");
		helper.assertTrue(RecycleMidpoint.candidate(misc771, bases) == 450.0,
				"misc 771 must use direct price_bullet 450.0 without equipment factor");
		helper.assertTrue(table.entry("equipment:395") == null,
				"equipment 395 zero-rate row stays absent from formal recycle entries");

		for (FormalRecycleTable.Entry entry : table.entries()) {
			double candidate = RecycleMidpoint.candidate(entry, bases);
			helper.assertTrue(Double.isFinite(candidate) && candidate > 0.0,
					"every formal recycle candidate must be finite and > 0: " + entry);
			if (!entry.section().equals("equipment")) {
				helper.assertTrue(candidate == entry.raw(),
						"non-equipment candidate must equal direct raw price: " + entry);
			}
		}

		String valid = """
				{"schema": 1, "tiers": [
				 {"code": 0, "quality_enum": "a", "source_id": "s0", "money_base": 1.0, "bullet_base": 2.0},
				 {"code": 1, "quality_enum": "b", "source_id": "s1", "money_base": 1.0, "bullet_base": 2.0},
				 {"code": 2, "quality_enum": "c", "source_id": "s2", "money_base": 1.0, "bullet_base": 2.0},
				 {"code": 3, "quality_enum": "d", "source_id": "s3", "money_base": 1.0, "bullet_base": 2.0},
				 {"code": 4, "quality_enum": "e", "source_id": "s4", "money_base": 1.0, "bullet_base": 2.0},
				 {"code": 5, "quality_enum": "f", "source_id": "s5", "money_base": 1.0, "bullet_base": 2.0}
				]}
				""";
		helper.assertTrue(FormalPriceBases.parse(
				JsonParser.parseString(valid).getAsJsonObject()).tiers().size() == 6,
				"a valid six-tier price base table parses");
		expectRejected(helper, "unsupported price bases schema",
				valid.replace("\"schema\": 1", "\"schema\": 2"));
		expectRejected(helper, "price bases must contain exactly 6 tiers",
				valid.replace("\"tiers\": [",
						"\"tiers\": [{\"code\": 0, \"quality_enum\": \"x\", \"source_id\": \"sx\", "
								+ "\"money_base\": 1.0, \"bullet_base\": 2.0},"));
		expectRejected(helper, "price base order must be code 0..5",
				valid.replace("\"code\": 4, \"quality_enum\": \"e\"", "\"code\": 3, \"quality_enum\": \"e\""));
		expectRejected(helper, "duplicate price base quality enum b",
				valid.replace("\"quality_enum\": \"c\"", "\"quality_enum\": \"b\""));
		expectRejected(helper, "money base must be finite and > 0",
				valid.replace("\"money_base\": 1.0", "\"money_base\": 0.0"));
		expectRejected(helper, "price base row is missing string source_id",
				valid.replace("\"source_id\": \"s0\"", "\"source_id\": 7"));
		helper.succeed();
	}

	private static void expectRejected(GameTestHelper helper, String needle, String json) {
		boolean rejected = false;
		String message = "";
		try {
			FormalPriceBases.parse(JsonParser.parseString(json).getAsJsonObject());
		} catch (RuntimeException expectedFailure) {
			rejected = true;
			message = expectedFailure.getMessage() == null ? "" : expectedFailure.getMessage();
		}
		helper.assertTrue(rejected, "malformed price base table must be rejected: " + needle);
		helper.assertTrue(message.contains(needle),
				"rejection should mention '" + needle + "', got: " + message);
	}
}
