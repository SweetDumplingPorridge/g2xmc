package dev.g2xmc.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

class ShopPricingTest {
	@Test
	void equipmentUsesRarityMoneyBaseTimesMoneyRate() {
		ItemDefinitions.Entry entry = GameplayData.items().get(1);
		assertNotNull(entry);
		assertEquals("equipment", entry.section());
		double base = 175.0 * entry.money();
		assertEquals(base, ShopPricing.basePrice(entry), 1e-9);
		assertEquals((long) Math.ceil(base * 4.0),
				ShopPricing.buyPrice(entry, 4.0));
		assertEquals((long) Math.floor(base * 0.7 + 0.5),
				ShopPricing.sellPrice(entry, 0.7, 1L));
	}

	@Test
	void nonEquipmentUsesTablePrice() {
		ItemDefinitions.Entry sample = null;
		for (ItemDefinitions.Entry entry : GameplayData.items().entries().values()) {
			if (!"equipment".equals(entry.section()) && entry.money() > 0.0) {
				sample = entry;
				break;
			}
		}
		assertNotNull(sample);
		assertEquals(sample.money(), ShopPricing.basePrice(sample), 1e-9);
		assertEquals((long) Math.ceil(sample.money() * 4.0),
				ShopPricing.buyPrice(sample, 4.0));
		assertEquals(Math.max(1L, (long) Math.floor(sample.money() * 0.7 + 0.5)),
				ShopPricing.sellPrice(sample, 0.7, 1L));
	}

	@Test
	void unsellableAndMinimumRulesAreExplicit() {
		ItemDefinitions.Entry zero = new ItemDefinitions.Entry(
				"misc_test", 1, "misc", "test", "NewEnumerator0", "none", 0, -1,
				0.0, 0.0);
		assertEquals(0.0, ShopPricing.basePrice(zero), 1e-9);
		assertEquals(0L, ShopPricing.buyPrice(zero, 4.0));
		assertEquals(0L, ShopPricing.sellPrice(zero, 0.7, 1L));

		ItemDefinitions.Entry low = new ItemDefinitions.Entry(
				"use_test", 1, "use", "test", "NewEnumerator0", "none", 0, -1,
				1.0, 0.0);
		assertEquals(1L, ShopPricing.buyPrice(low, 0.1));
		assertEquals(5L, ShopPricing.sellPrice(low, 0.7, 5L));
	}
}
