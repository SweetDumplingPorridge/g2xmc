package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.random.RandomGenerator;

import org.junit.jupiter.api.Test;

import dev.g2xmc.data.Catalogue;
import dev.g2xmc.data.CatalogueItem;
import dev.g2xmc.data.CataloguePricing;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;

/**
 * The item catalogue and the loot tiers.
 *
 * <p>The catalogue is generated, so these tests are not "is this the original
 * value" — they check that the generator produced a well-formed table (every
 * price inside its own range, 666 equipment rows, 75 suits) and that the pricing
 * distribution behaves the way the owner asked (centred on the tier value, never
 * leaving the window).
 */
class CatalogueTest {
	@Test
	void theCatalogueHoldsEveryEquipmentRow() {
		Catalogue catalogue = GameplayData.catalogue();
		assertEquals(666, catalogue.items().size(),
				"table_EQ_info has 666 equipment rows; the generator must emit all of them");
		assertEquals(75, catalogue.suits().size(),
				"table_EQ_suit_info has 75 suits");
	}

	@Test
	void everyItemHasANameSlotAndQuality() {
		for (CatalogueItem item : GameplayData.catalogue().items().values()) {
			assertFalse(item.name().isBlank(), item.id() + " has no name");
			assertNotNull(item.slot(), item.id() + " has no slot");
			assertTrue(item.quality() >= 1 && item.quality() <= 6,
					item.id() + " quality " + item.quality() + " is outside LV_1..LV_6");
			assertTrue(item.sourceRow() > 0, item.id() + " lost its source row");
		}
	}

	@Test
	void everyPriceSitsInsideItsOwnWindow() {
		// A generated price outside its declared range would mean the window and the
		// draw disagree, which is exactly what a later data edit must not introduce.
		for (CatalogueItem item : GameplayData.catalogue().items().values()) {
			CatalogueItem.Price price = item.price();
			assertTrue(price.sellRange().contains(price.sell()),
					item.id() + " sell " + price.sell() + " is outside " + price.sellRange());
			assertTrue(price.dismantleRange().contains(price.dismantle()),
					item.id() + " dismantle " + price.dismantle()
							+ " is outside " + price.dismantleRange());
			assertTrue(price.sell() >= 0 && price.dismantle() >= 0);
		}
	}

	@Test
	void theQualityOneTierMatchesTheDecodedHistogram() {
		// EQUIPMENT-REPORT.md section 5 counts 186 LV_1 pieces; a mismatch means the
		// 0-based enum / 1-based display-name mapping drifted.
		long lv1 = GameplayData.catalogue().items().values().stream()
				.filter(item -> item.quality() == 1).count();
		assertEquals(186, lv1, "the LV_1 cohort must match the decoded histogram");
	}

	@Test
	void suitsCarryTheirNameFlavourAndStagedBonuses() {
		var suit = GameplayData.catalogue().suit("suit_001");
		assertNotNull(suit, "suit 1 must exist");
		assertEquals("幻想超限书屋", suit.name());
		assertFalse(suit.flavour().isBlank(), "suit 1 has a decoded flavour line");
		assertEquals(3, suit.tiers().size(), "suit 1 has three staged bonuses");
		assertEquals("暴击率+6%", suit.tiers().get(0).text());
		assertEquals(2, suit.tiers().get(0).pieces(), "the first tier activates at 2 pieces");
		assertEquals(4, suit.tiers().get(2).pieces());
	}

	@Test
	void standalonePiecesHaveNoSuit() {
		// The decoded table leaves item_suit_type_162 at -1 for most rows; the
		// generator must turn that into null rather than a fake suit id.
		long standalone = GameplayData.catalogue().items().values().stream()
				.filter(item -> item.suit() == null).count();
		assertTrue(standalone > 0, "most pieces are standalone; none being so means a mapping bug");
		for (CatalogueItem item : GameplayData.catalogue().items().values()) {
			if (item.suit() != null) {
				assertNotNull(GameplayData.catalogue().suit(item.suit()),
						item.id() + " points at unknown suit " + item.suit());
			}
		}
	}

	// ---- the pricing distribution ----

	@Test
	void everyDrawStaysInsideTheWindow() {
		RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
		CatalogueItem.Range window = CataloguePricing.window(355, 20.0);
		assertEquals(284, window.low());
		assertEquals(426, window.high());
		for (int i = 0; i < 5000; i++) {
			int drawn = CataloguePricing.draw(window, random);
			assertTrue(window.contains(drawn), "draw " + drawn + " escaped " + window);
		}
	}

	@Test
	void theDrawIsCentredOnTheTierValue() {
		// A normal draw must cluster near the middle: if the mean of many draws
		// drifted to an edge, the window would be decorative.
		RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
		CatalogueItem.Range window = CataloguePricing.window(355, 20.0);
		double centre = (window.low() + window.high()) / 2.0;
		long sum = 0;
		int n = 20000;
		for (int i = 0; i < n; i++) {
			sum += CataloguePricing.draw(window, random);
		}
		double mean = (double) sum / n;
		assertTrue(Math.abs(mean - centre) < 5.0,
				"the mean draw " + mean + " is not near the tier value " + centre);
	}

	@Test
	void aZeroWidthWindowReturnsItsOnlyValue() {
		CatalogueItem.Range point = new CatalogueItem.Range(100, 100);
		RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
		for (int i = 0; i < 100; i++) {
			assertEquals(100, CataloguePricing.draw(point, random));
		}
	}

	@Test
	void theWindowIsCentredOnTheTierAndNeverNegative() {
		CatalogueItem.Range window = CataloguePricing.window(100, 20.0);
		assertEquals(80, window.low());
		assertEquals(120, window.high());
		// A huge spread must clamp at zero rather than produce a negative price.
		CatalogueItem.Range clamped = CataloguePricing.window(10, 500.0);
		assertEquals(0, clamped.low());
		assertTrue(clamped.high() >= 10);
	}

	@Test
	void qualityIsOneBasedOverAZeroBasedEnum() {
		// The enum serialises 0..5 but the display names say LV_1..LV_6.
		Map<Integer, Integer> byQuality = CataloguePricing.byQuality(Map.of("0", 100, "5", 600));
		assertEquals(100, byQuality.get(1));
		assertEquals(600, byQuality.get(6));
		assertNull(byQuality.get(0), "quality 0 must not exist");
	}

	// ---- loot tiers ----

	@Test
	void everyLootTierIsConfiguredAndOrdered() {
		EconomyRules.Loot loot = GameplayData.economyRules().loot();
		EconomyRules.LootTier small = loot.forTier(EconomyRules.Tier.SMALL);
		EconomyRules.LootTier elite = loot.forTier(EconomyRules.Tier.ELITE);
		EconomyRules.LootTier boss = loot.forTier(EconomyRules.Tier.BOSS);

		// The decoded table has a clear gradient; the config must keep it.
		assertTrue(small.chance() < elite.chance(),
				"an elite must drop more often than an ordinary necromorph");
		assertTrue(elite.chance() <= boss.chance(),
				"a boss must not drop less often than an elite");
		assertTrue(small.countMax() <= elite.countMax(),
				"an elite must not drop fewer items at most than an ordinary necromorph");
		assertTrue(elite.countMax() <= boss.countMax());
		assertTrue(boss.chance() >= 0.999, "the decoded boss rows all drop at 1.0");
	}

	@Test
	void theLootItemIsTheSameForEveryTier() {
		EconomyRules.Loot loot = GameplayData.economyRules().loot();
		String item = loot.forTier(EconomyRules.Tier.SMALL).item();
		assertEquals(item, loot.forTier(EconomyRules.Tier.ELITE).item());
		assertEquals(item, loot.forTier(EconomyRules.Tier.BOSS).item());
		assertEquals("g2xmc:ammo_recyclable", item);
	}
}
