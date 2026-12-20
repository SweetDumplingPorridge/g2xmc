package dev.g2xmc.data;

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

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

class RecyclePricingTest {
	private static final String RESOURCE = "/data/g2xmc/gameplay/recycle_pricing.json";

	private static final String VALID_CONFIG = """
			{
			  "schema": 1,
			  "source": {"note": "test"},
			  "note": "test",
			  "source_formula": {
			    "random_min": 0.8,
			    "random_max": 1.2,
			    "equipment_factor": 1.05,
			    "non_equipment_factor": 1.0
			  },
			  "mc_adaptation": {
			    "rounding": "half_up",
			    "minimum_amount": 1,
			    "random_min": 0.8,
			    "random_max": 1.2,
			    "equipment_factor": 1.05,
			    "non_equipment_factor": 1.0
			  }
			}
			""";

	private static JsonObject readResource() {
		try (InputStream in = RecyclePricingTest.class.getResourceAsStream(RESOURCE)) {
			assertNotNull(in, "missing classpath resource " + RESOURCE);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
					.getAsJsonObject();
		} catch (IOException e) {
			throw new AssertionError("could not read " + RESOURCE, e);
		}
	}

	private static JsonObject valid() {
		return JsonParser.parseString(VALID_CONFIG).getAsJsonObject();
	}

	private static FormalRecycleTable.Entry miscEntry(int id, double raw) {
		return new FormalRecycleTable.Entry("misc:" + id, "misc", id, null, null,
				"price_bullet", raw);
	}

	@Test
	void defaultAmountMatchesD150AnchorsAndNonZeroFloor() {
		FormalRecycleTable table = FormalRecycleTable.current();
		FormalRecycleTable.Entry eq144 = table.entry("equipment:144");
		assertNotNull(eq144);
		assertEquals(340.2, RecycleMidpoint.candidate(eq144), 0.001);
		assertEquals(340L, RecyclePricing.defaultAmount(eq144));
		assertEquals(340L, RecyclePricing.defaultAmount(eq144));

		FormalRecycleTable.Entry eq2 = table.entry("equipment:2");
		assertNotNull(eq2);
		assertEquals(37.8, RecycleMidpoint.candidate(eq2), 0.001);
		assertTrue(eq2.raw() > 0.0 && (int) eq2.raw() == 0,
				"equipment 2 raw must stay fractional");
		assertEquals(38L, RecyclePricing.defaultAmount(eq2),
				"37.8 must round half-up to 38, not truncate to 0");

		FormalRecycleTable.Entry misc771 = table.entry("misc:771");
		assertNotNull(misc771);
		assertEquals(450.0, RecycleMidpoint.candidate(misc771));
		assertEquals(450L, RecyclePricing.defaultAmount(misc771));

		assertNull(table.entry("equipment:395"), "zero-rate equipment 395 stays absent");
		assertThrows(NullPointerException.class, () -> RecyclePricing.defaultAmount(null));

		assertEquals(3L, RecyclePricing.defaultAmount(miscEntry(10, 2.5)),
				"2.5 rounds half-up to 3");
		assertEquals(2L, RecyclePricing.defaultAmount(miscEntry(11, 2.49)),
				"2.49 rounds down to 2");
		assertEquals(1L, RecyclePricing.defaultAmount(miscEntry(12, 0.01)),
				"tiny positive stays min 1");
		assertEquals(1L, RecyclePricing.defaultAmount(
				new FormalRecycleTable.Entry("equipment:900001", "equipment", 900001,
						"eq_test", "NewEnumerator0", "bullet_rate", 1e-9)),
				"tiny equipment candidate stays min 1");
	}

	@Test
	void defaultAmountCoversAll515RowsAndRejectsOverflow() {
		FormalRecycleTable table = FormalRecycleTable.current();
		assertEquals(515, table.size());
		for (FormalRecycleTable.Entry entry : table.entries()) {
			long first = RecyclePricing.defaultAmount(entry);
			long second = RecyclePricing.defaultAmount(entry);
			assertTrue(first >= 1L,
					entry.key() + " default amount must be >= 1, was " + first);
			assertEquals(first, second,
					entry.key() + " default amount must be deterministic");
		}
		assertThrows(IllegalStateException.class,
				() -> RecyclePricing.defaultAmount(miscEntry(13, Double.MAX_VALUE)));
		assertThrows(IllegalStateException.class,
				() -> RecyclePricing.defaultAmount(
						new FormalRecycleTable.Entry("equipment:900002", "equipment", 900002,
								"eq_test", "NewEnumerator7", "bullet_rate", Double.MAX_VALUE)));
	}

	@Test
	void shippedPolicySeparatesSourceFormulaFromDefaultAdaptation() {
		JsonObject root = readResource();
		assertEquals(1, root.get("schema").getAsInt());
		JsonObject source = root.getAsJsonObject("source_formula");
		assertEquals(0.8, source.get("random_min").getAsDouble());
		assertEquals(1.2, source.get("random_max").getAsDouble());
		assertEquals(1.05, source.get("equipment_factor").getAsDouble());
		assertEquals(1.0, source.get("non_equipment_factor").getAsDouble());

		RecyclePricing.Policy parsed = RecyclePricing.parse(root);
		assertEquals(RecyclePricing.policy(), parsed);
		RecyclePricing.Policy policy = RecyclePricing.policy();
		assertEquals(0.8, policy.randomMin());
		assertEquals(1.2, policy.randomMax());
		assertEquals(1.05, policy.equipmentFactor());
		assertEquals(1.0, policy.nonEquipmentFactor());
		assertEquals("half_up", policy.rounding());
		assertEquals(1L, policy.minimumAmount());
		assertFalse(policy.deviatesFromSource(),
				"shipped formula must match source_formula evidence");
	}

	@Test
	void quoteMatchesAnchorRangesAndSamples() {
		FormalRecycleTable table = FormalRecycleTable.current();
		FormalRecycleTable.Entry eq144 = table.entry("equipment:144");
		RecyclePricing.Quote q144 = RecyclePricing.quote(eq144, 0.5);
		assertFalse(q144.sourceDeviation());
		assertEquals(272.1600108, q144.rawMin(), 0.001);
		assertEquals(408.2400162, q144.rawMax(), 0.001);
		assertEquals(272L, q144.min());
		assertEquals(408L, q144.max());
		assertEquals(340L, q144.amount());
		assertEquals(272L, RecyclePricing.quote(eq144, 0.0).amount());
		assertEquals(340L, RecyclePricing.quote(eq144, 0.5).amount());
		assertEquals(408L, RecyclePricing.quote(eq144, 1.0).amount());

		FormalRecycleTable.Entry eq2 = table.entry("equipment:2");
		RecyclePricing.Quote q2 = RecyclePricing.quote(eq2, 0.5);
		assertEquals(30L, q2.min());
		assertEquals(45L, q2.max());
		assertEquals(38L, q2.amount());
		assertEquals(30L, RecyclePricing.quote(eq2, 0.0).amount());
		assertEquals(45L, RecyclePricing.quote(eq2, 1.0).amount());

		FormalRecycleTable.Entry misc771 = table.entry("misc:771");
		RecyclePricing.Quote q771 = RecyclePricing.quote(misc771, 0.5);
		assertEquals(360.0, q771.rawMin());
		assertEquals(540.0, q771.rawMax());
		assertEquals(360L, q771.min());
		assertEquals(540L, q771.max());
		assertEquals(450L, q771.amount());
		assertFalse(q771.sourceDeviation());

		assertNull(table.entry("equipment:395"));

		RecyclePricing.Quote tiny = RecyclePricing.quote(miscEntry(14, 0.001), 0.75);
		assertEquals(1L, tiny.min());
		assertEquals(1L, tiny.max());
		assertEquals(1L, tiny.amount());
		assertEquals(RecyclePricing.quote(eq144, 0.5), RecyclePricing.quote(eq144, 0.5));
	}

	@Test
	void quoteSeparatesConfiguredSourceDeviationFromDefaultPolicy() {
		FormalRecycleTable.Entry misc771 = FormalRecycleTable.current().entry("misc:771");
		FormalRecycleTable.Entry eq144 = FormalRecycleTable.current().entry("equipment:144");

		RecyclePricing.Policy sameFormulaHigherFloor = new RecyclePricing.Policy(
				0.8, 1.2, 1.05, 1.0, "half_up", 5L);
		assertFalse(sameFormulaHigherFloor.deviatesFromSource());
		RecyclePricing.Quote floorOnly = RecyclePricing.quote(
				miscEntry(15, 0.01), sameFormulaHigherFloor, 0.5);
		assertFalse(floorOnly.sourceDeviation());
		assertEquals(5L, floorOnly.min());
		assertEquals(5L, floorOnly.max());
		assertEquals(5L, floorOnly.amount());

		RecyclePricing.Policy deviated = new RecyclePricing.Policy(
				0.5, 1.5, 1.0, 2.0, "half_up", 7L);
		assertTrue(deviated.deviatesFromSource());
		RecyclePricing.Quote q771 = RecyclePricing.quote(misc771, deviated, 0.0);
		assertTrue(q771.sourceDeviation());
		assertEquals(450.0, q771.rawMin());
		assertEquals(1350.0, q771.rawMax());
		assertEquals(450L, q771.min());
		assertEquals(1350L, q771.max());
		assertEquals(450L, q771.amount());

		RecyclePricing.Quote q144 = RecyclePricing.quote(eq144, deviated, 0.5);
		assertTrue(q144.sourceDeviation());
		assertEquals(162.0000064, q144.rawMin(), 0.001);
		assertEquals(486.0000193, q144.rawMax(), 0.001);
		assertEquals(162L, q144.min());
		assertEquals(486L, q144.max());
		assertEquals(324L, q144.amount());
	}

	@Test
	void quoteRejectsInvalidSamplesAndNonFiniteOverflow() {
		FormalRecycleTable.Entry misc771 = FormalRecycleTable.current().entry("misc:771");
		FormalRecycleTable.Entry eq144 = FormalRecycleTable.current().entry("equipment:144");
		assertThrows(NullPointerException.class, () -> RecyclePricing.quote(null, 0.5));
		assertThrows(NullPointerException.class, () -> RecyclePricing.quote(misc771, null, 0.5));
		for (double bad : new double[] { Double.NaN, Double.POSITIVE_INFINITY,
				Double.NEGATIVE_INFINITY, -0.0001, 1.0001 }) {
			IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
					() -> RecyclePricing.quote(misc771, bad), "bad sample " + bad);
			assertTrue(failure.getMessage().contains("unit sample"));
		}
		assertEquals(360L, RecyclePricing.quote(misc771, 0.0).min());
		assertEquals(540L, RecyclePricing.quote(misc771, 1.0).max());

		RecyclePricing.Policy hugeFactor = new RecyclePricing.Policy(
				0.8, 1.2, 1e308, 1.0, "half_up", 1L);
		IllegalStateException overflow = assertThrows(IllegalStateException.class,
				() -> RecyclePricing.quote(eq144, hugeFactor, 0.5));
		assertTrue(overflow.getMessage().contains("non-finite")
						|| overflow.getMessage().contains("overflow"),
				"unexpected overflow message: " + overflow.getMessage());

		RecyclePricing.Policy doubled = new RecyclePricing.Policy(
				0.8, 1.2, 1.05, 2.0, "half_up", 1L);
		assertThrows(IllegalStateException.class,
				() -> RecyclePricing.quote(miscEntry(16, Double.MAX_VALUE), doubled, 0.5));

		assertThrows(IllegalArgumentException.class,
				() -> new RecyclePricing.Policy(Double.NaN, 1.2, 1.05, 1.0, "half_up", 1L));
		assertThrows(IllegalArgumentException.class,
				() -> new RecyclePricing.Policy(
						0.8, Double.POSITIVE_INFINITY, 1.05, 1.0, "half_up", 1L));
		assertThrows(IllegalArgumentException.class,
				() -> new RecyclePricing.Policy(0.8, 1.2, 0.0, 1.0, "half_up", 1L));
		assertThrows(IllegalArgumentException.class,
				() -> new RecyclePricing.Policy(0.8, 1.2, 1.05, 1.0, "floor", 1L));
		assertThrows(IllegalArgumentException.class,
				() -> new RecyclePricing.Policy(0.8, 1.2, 1.05, 1.0, "half_up", 0L));
		assertThrows(IllegalArgumentException.class,
				() -> new RecyclePricing.Policy(
						0.8, 1.2, 1.05, 1.0, "half_up", Long.MAX_VALUE));
		assertThrows(IllegalArgumentException.class,
				() -> new RecyclePricing.Policy(1.3, 1.2, 1.05, 1.0, "half_up", 1L));
	}

	private static void expectRejected(JsonObject root, String needle) {
		RuntimeException failure = assertThrows(RuntimeException.class,
				() -> RecyclePricing.parse(root));
		assertNotNull(failure.getMessage());
		assertTrue(failure.getMessage().contains(needle),
				"expected message to contain '" + needle + "', got: " + failure.getMessage());
	}

	@Test
	void configParserStrictlyRejectsMalformedConfig() {
		RecyclePricing.Policy parsed = RecyclePricing.parse(valid());
		assertFalse(parsed.deviatesFromSource());
		assertEquals(1L, parsed.minimumAmount());

		JsonObject wrongSchema = valid();
		wrongSchema.addProperty("schema", 2);
		expectRejected(wrongSchema, "unsupported recycle pricing schema");

		JsonObject noSchema = valid();
		noSchema.remove("schema");
		expectRejected(noSchema, "missing numeric schema");

		JsonObject changedSource = valid();
		changedSource.getAsJsonObject("source_formula").addProperty("equipment_factor", 1.0);
		expectRejected(changedSource,
				"source_formula equipment_factor must match source evidence 1.05");

		JsonObject missingFormula = valid();
		missingFormula.remove("source_formula");
		expectRejected(missingFormula, "is missing object source_formula");

		JsonObject renamedFormula = valid();
		renamedFormula.add("sourceformula", renamedFormula.remove("source_formula"));
		expectRejected(renamedFormula, "has unknown key sourceformula");

		JsonObject boolRandom = valid();
		boolRandom.getAsJsonObject("mc_adaptation").addProperty("random_min", true);
		expectRejected(boolRandom, "is missing numeric random_min");

		JsonObject stringMinimum = valid();
		stringMinimum.getAsJsonObject("mc_adaptation").addProperty("minimum_amount", "1");
		expectRejected(stringMinimum, "is missing numeric minimum_amount");

		JsonObject fractionalMinimum = valid();
		fractionalMinimum.getAsJsonObject("mc_adaptation").addProperty("minimum_amount", 1.5);
		expectRejected(fractionalMinimum, "has invalid integer minimum_amount");

		JsonObject zeroMinimum = valid();
		zeroMinimum.getAsJsonObject("mc_adaptation").addProperty("minimum_amount", 0);
		expectRejected(zeroMinimum, "minimum_amount must be >= 1");

		JsonObject zeroRandom = valid();
		zeroRandom.getAsJsonObject("mc_adaptation").addProperty("random_min", 0.0);
		expectRejected(zeroRandom, "random_min must be finite and > 0");

		JsonObject invertedWindow = valid();
		invertedWindow.getAsJsonObject("mc_adaptation").addProperty("random_max", 0.7);
		expectRejected(invertedWindow, "random_min must be <= random_max");

		JsonObject badRounding = valid();
		badRounding.getAsJsonObject("mc_adaptation").addProperty("rounding", "floor");
		expectRejected(badRounding, "unsupported recycle rounding floor");

		JsonObject numericRounding = valid();
		numericRounding.getAsJsonObject("mc_adaptation").addProperty("rounding", 1);
		expectRejected(numericRounding, "is missing string rounding");

		JsonObject blankRounding = valid();
		blankRounding.getAsJsonObject("mc_adaptation").addProperty("rounding", "");
		expectRejected(blankRounding, "has blank string rounding");

		JsonObject extraKey = valid();
		extraKey.getAsJsonObject("mc_adaptation").addProperty("extra", 1);
		expectRejected(extraKey, "has unknown key extra");

		JsonObject nonFinite = valid();
		nonFinite.getAsJsonObject("mc_adaptation").add("random_min",
				new JsonPrimitive(Double.NaN));
		expectRejected(nonFinite, "random_min must be finite");

		JsonObject nonFiniteSource = valid();
		nonFiniteSource.getAsJsonObject("source_formula").add("equipment_factor",
				new JsonPrimitive(Double.POSITIVE_INFINITY));
		expectRejected(nonFiniteSource, "equipment_factor must be finite");
	}

	@Test
	void all515RowsQuoteFiniteOrderedAndDeterministic() {
		FormalRecycleTable table = FormalRecycleTable.current();
		assertEquals(515, table.size());
		RecyclePricing.Policy policy = RecyclePricing.policy();
		for (FormalRecycleTable.Entry entry : table.entries()) {
			RecyclePricing.Quote zero = RecyclePricing.quote(entry, policy, 0.0);
			RecyclePricing.Quote mid = RecyclePricing.quote(entry, policy, 0.5);
			RecyclePricing.Quote one = RecyclePricing.quote(entry, policy, 1.0);
			for (RecyclePricing.Quote quote : new RecyclePricing.Quote[] { zero, mid, one }) {
				assertTrue(Double.isFinite(quote.rawMin()) && quote.rawMin() > 0.0, entry.key());
				assertTrue(Double.isFinite(quote.rawMax()) && quote.rawMax() >= quote.rawMin(),
						entry.key());
				assertTrue(quote.min() >= 1L && quote.max() >= quote.min(), entry.key());
				assertTrue(quote.amount() >= quote.min() && quote.amount() <= quote.max(),
						entry.key());
				assertFalse(quote.sourceDeviation(), entry.key());
			}
			assertEquals(zero.min(), zero.amount(), entry.key() + " sample 0 must hit min");
			assertEquals(one.max(), one.amount(), entry.key() + " sample 1 must hit max");
			assertTrue(zero.amount() <= mid.amount() && mid.amount() <= one.amount(),
					entry.key() + " quote must be monotonic across samples");
			long fallback = RecyclePricing.defaultAmount(entry);
			assertTrue(fallback >= zero.min() && fallback <= zero.max(),
					entry.key() + " defaultAmount must stay inside the quote range");
			assertEquals(mid, RecyclePricing.quote(entry, policy, 0.5), entry.key());
		}
	}
}
