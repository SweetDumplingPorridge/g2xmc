package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

import org.junit.jupiter.api.Test;

import dev.g2xmc.data.Catalogue;
import dev.g2xmc.data.CatalogueItem;
import dev.g2xmc.data.CataloguePricing;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;

/**
 * The item catalogue, imported from the extraction workbook.
 *
 * <p>The workbook supplies a real per-item price range, description, icon path
 * and suit membership, so these tests check that the import kept every row and
 * that its invariants hold — not that a particular generated value appeared.
 */
class CatalogueTest {
	@Test
	void theCatalogueHoldsEveryEquipmentRow() {
		Catalogue catalogue = GameplayData.catalogue();
		assertEquals(666, catalogue.items().size(),
				"table_EQ_info has 666 equipment rows; the import must keep all of them");
		assertEquals(75, catalogue.suits().size(),
				"the workbook has 75 suits");
	}

	@Test
	void everyItemHasANameSlotQualityAndDescription() {
		for (CatalogueItem item : GameplayData.catalogue().items().values()) {
			assertFalse(item.name().isBlank(), item.id() + " has no name");
			assertNotNull(item.slot(), item.id() + " has no slot");
			assertTrue(item.quality() >= 1 && item.quality() <= 6,
					item.id() + " quality " + item.quality() + " is outside the six tiers");
			assertTrue(item.sourceRow() > 0, item.id() + " lost its source row");
			// The original leaves item_text_13 null; the workbook filled it in.
			assertFalse(item.description().isBlank(),
					item.id() + " (" + item.name() + ") has no flavour text");
		}
	}

	@Test
	void everyItemsPriceSitsInsideItsOwnRange() {
		for (CatalogueItem item : GameplayData.catalogue().items().values()) {
			CatalogueItem.Price price = item.price();
			assertTrue(price.sellRange().contains(price.sell()),
					item.id() + " sell " + price.sell() + " is outside " + price.sellRange());
			assertTrue(price.dismantleRange().contains(price.dismantle()),
					item.id() + " dismantle " + price.dismantle()
							+ " is outside " + price.dismantleRange());
			assertTrue(price.sell() >= 0 && price.dismantle() >= 0);
			// The stored value is the midpoint of the range, not a random draw: the
			// table records what the item is worth, and a roll happens at payout.
			assertEquals(price.sellRange().midpoint(), price.sell(), 0.11,
					item.id() + " sell is not the range midpoint");
		}
	}

	@Test
	void everyItemCarriesItsIconPath() {
		// The workbook names the texture each piece should get, which is what the
		// artwork pass will key off. A missing path would leave an item untextured.
		for (CatalogueItem item : GameplayData.catalogue().items().values()) {
			assertNotNull(item.icon(), item.id() + " has no icon path");
			assertTrue(item.icon().endsWith(".png"),
					item.id() + " icon is not a png: " + item.icon());
			assertTrue(item.icon().contains(item.name().replace("/", "")),
					item.id() + " icon path does not name the item: " + item.icon());
		}
	}

	@Test
	void theQualityHistogramMatchesTheRawDump() {
		// Counted straight from the pak dump, not from the workbook's rarity column
		// (which disagrees on two rows; see the import script's disputes[]).
		Map<Integer, Long> byQuality = new java.util.HashMap<>();
		for (CatalogueItem item : GameplayData.catalogue().items().values()) {
			byQuality.merge(item.quality(), 1L, Long::sum);
		}
		assertEquals(186L, byQuality.get(1), "LV_1 cohort");
		assertEquals(64L, byQuality.get(2), "LV_2 cohort");
		assertEquals(67L, byQuality.get(3), "LV_3 cohort");
		assertEquals(107L, byQuality.get(4), "LV_4 cohort");
		assertEquals(93L, byQuality.get(5), "LV_5 cohort");
		assertEquals(149L, byQuality.get(6), "LV_6 cohort");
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
	void everySuitTierNamesAnEffectChannelAndAValue() {
		// The workbook resolves each tier to a named channel and the original
		// increment, which is what makes the effect wireable later. A tier without
		// them would be a display string and nothing more.
		int tiers = 0;
		for (CatalogueItem.Suit suit : GameplayData.catalogue().suits().values()) {
			assertFalse(suit.name().isBlank(), suit.id() + " has no name");
			assertFalse(suit.flavour().isBlank(), suit.id() + " has no flavour");
			for (CatalogueItem.Suit.SuiteTier tier : suit.tiers()) {
				tiers++;
				assertFalse(tier.channel().isBlank(),
						suit.id() + " tier " + tier.pieces() + " has no effect channel");
				assertNotNull(tier.value(),
						suit.id() + " tier " + tier.pieces() + " has no increment");
				assertFalse(tier.text().isBlank(),
						suit.id() + " tier " + tier.pieces() + " has no display text");
			}
		}
		assertEquals(155, tiers, "the workbook has 155 suit-tier rows");
	}

	@Test
	void suitTierPiecesAreAscending() {
		for (CatalogueItem.Suit suit : GameplayData.catalogue().suits().values()) {
			int previous = 0;
			for (CatalogueItem.Suit.SuiteTier tier : suit.tiers()) {
				assertTrue(tier.pieces() > previous,
						suit.id() + " tiers are not ascending: " + tier.pieces());
				previous = tier.pieces();
			}
		}
	}

	@Test
	void suitMembershipPointsAtRealSuitsAndItems() {
		Catalogue catalogue = GameplayData.catalogue();
		long withSuit = catalogue.items().values().stream()
				.filter(item -> item.suit() != null).count();
		assertEquals(230L, withSuit, "the workbook assigns 230 items to a suit");

		for (CatalogueItem item : catalogue.items().values()) {
			if (item.suit() == null) {
				continue;
			}
			assertNotNull(catalogue.suit(item.suit()),
					item.id() + " points at unknown suit " + item.suit());
		}
		// And the reverse: a suit's members all resolve.
		for (String suitId : catalogue.suits().keySet()) {
			List<String> pieces = catalogue.piecesOf(suitId);
			assertFalse(pieces.isEmpty(), suitId + " has no members");
			for (String id : pieces) {
				assertTrue(catalogue.items().containsKey(id),
						suitId + " lists unknown item " + id);
			}
		}
	}

	// ---- the payout draw ----

	@Test
	void everyDrawStaysInsideTheWindow() {
		RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
		CatalogueItem.Range window = new CatalogueItem.Range(284.0, 426.0);
		for (int i = 0; i < 5000; i++) {
			double drawn = CataloguePricing.draw(window, random);
			assertTrue(window.contains(drawn), "draw " + drawn + " escaped " + window);
		}
	}

	@Test
	void theDrawIsCentredOnTheMidpoint() {
		// A normal draw must cluster near the middle: if the mean drifted to an
		// edge, the window would be decorative.
		RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
		CatalogueItem.Range window = new CatalogueItem.Range(284.0, 426.0);
		double centre = window.midpoint();
		double sum = 0;
		int n = 20000;
		for (int i = 0; i < n; i++) {
			sum += CataloguePricing.draw(window, random);
		}
		double mean = sum / n;
		assertTrue(Math.abs(mean - centre) < 5.0,
				"the mean draw " + mean + " is not near the window midpoint " + centre);
	}

	@Test
	void anEmptyWindowReturnsItsOnlyValue() {
		CatalogueItem.Range point = new CatalogueItem.Range(100.0, 100.0);
		RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
		for (int i = 0; i < 100; i++) {
			assertEquals(100.0, CataloguePricing.draw(point, random));
		}
	}

	@Test
	void theFallbackWindowIsCentredAndNeverNegative() {
		CatalogueItem.Range window = CataloguePricing.window(100.0, 20.0);
		assertEquals(80.0, window.low(), 1e-9);
		assertEquals(120.0, window.high(), 1e-9);
		// A huge spread must clamp at zero rather than produce a negative price.
		CatalogueItem.Range clamped = CataloguePricing.window(10.0, 500.0);
		assertEquals(0.0, clamped.low(), 1e-9);
		assertTrue(clamped.high() >= 10.0);
	}

	@Test
	void qualityIsOneBasedOverASparseEnum() {
		// The raw enum is NE0/NE3/NE4/NE5/NE6/NE7; the display names are LV_1..LV_6.
		Map<Integer, Integer> byQuality = CataloguePricing.byQuality(Map.of("1", 100, "6", 600));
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
	void everyLootTierUsesTheWholeRecoverableJunkPool() {
		var pool = GameplayData.economyRules().loot().salvage();
		assertEquals(173, pool.size());
		assertEquals(GameplayData.items().entries().values().stream()
				.filter(def -> def.section().equals("misc") && def.bullet() > 0)
				.map(def -> def.globalId()).toList(), pool);
		for (var id : pool) {
			var def = GameplayData.items().get(id);
			assertTrue(def.id().startsWith("misc_"));
			assertTrue(def.bullet() > 0);
		}
	}
}
