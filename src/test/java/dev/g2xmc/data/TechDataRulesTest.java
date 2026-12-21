package dev.g2xmc.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TechDataRulesTest {
	@Test
	void rawMiscValuesMatchBothSourceLocalesByGlobalId() {
		int[] points = {
			2500, 400, 600, 250, 2500, 2500, 1500, 250, 2500, 600,
			400, 1000, 400, 2500, 400, 500, 400, 600, 600, 600,
			1500, 1000, 1000, 2500, 400, 2500, 1500, 1000, 1500, 1000,
			1000, 600, 1000, 250, 2500, 2500, 250, 250, 400, 400, 400, 250, 250,
			3000, 3000, 3000, 3000, 3000, 3000, 3000, 3000, 3000, 3000
		};
		assertEquals(53, points.length);
		for (int i = 0; i < points.length; i++) {
			assertEquals(points[i], TechDataRules.points(1387 + i), "item " + (1387 + i));
		}
		assertEquals(0, TechDataRules.points(1386));
		assertEquals(0, TechDataRules.points(1440));
	}
}
