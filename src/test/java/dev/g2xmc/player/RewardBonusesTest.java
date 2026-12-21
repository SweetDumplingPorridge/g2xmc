package dev.g2xmc.player;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RewardBonusesTest {
	@Test
	void multiplierClampsDecodedBonus() {
		assertEquals(1.0, RewardBonuses.multiplierForBonus(0.0), 1e-9);
		assertEquals(1.25, RewardBonuses.multiplierForBonus(0.25), 1e-9);
		assertEquals(0.0, RewardBonuses.multiplierForBonus(-2.0), 1e-9);
		assertEquals(1.0, RewardBonuses.multiplierForBonus(Double.NaN), 1e-9);
		assertEquals(1.0, RewardBonuses.multiplierForBonus(Double.POSITIVE_INFINITY), 1e-9);
	}

	@Test
	void scaledUsesIntegerFloorAndSaturates() {
		assertEquals(0L, RewardBonuses.scaled(10L, 0.0));
		assertEquals(12L, RewardBonuses.scaled(10L, 1.25));
		assertEquals(Long.MAX_VALUE, RewardBonuses.scaled(10L, Double.MAX_VALUE));
		assertEquals(Long.MAX_VALUE, RewardBonuses.scaled(Long.MAX_VALUE, 2.0));
		assertEquals(0L, RewardBonuses.scaled(0L, Double.MAX_VALUE));
		assertEquals(0L, RewardBonuses.scaled(10L, Double.NaN));
	}
}
