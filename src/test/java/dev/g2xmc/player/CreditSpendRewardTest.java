package dev.g2xmc.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CreditSpendRewardTest {
	@Test
	void accumulatesBelowThreshold() {
		CreditSpendReward.Step step = CreditSpendReward.step(0L, 1500L);
		assertEquals(1500L, step.state());
		assertFalse(step.grant());
	}

	@Test
	void crossingThresholdGrantsExactlyOnce() {
		CreditSpendReward.Step first = CreditSpendReward.step(1500L, 600L);
		assertTrue(first.grant());
		assertEquals(-1L, first.state());

		CreditSpendReward.Step second = CreditSpendReward.step(first.state(), 5000L);
		assertFalse(second.grant());
		assertEquals(-1L, second.state());
	}

	@Test
	void exactThresholdAndHugeAmountCannotOverflow() {
		CreditSpendReward.Step exact = CreditSpendReward.step(1999L, 1L);
		assertTrue(exact.grant());
		assertEquals(-1L, exact.state());

		CreditSpendReward.Step huge = CreditSpendReward.step(0L, Long.MAX_VALUE);
		assertTrue(huge.grant());
		assertEquals(-1L, huge.state());
	}

	@Test
	void nonPositiveSpendDoesNothing() {
		assertEquals(new CreditSpendReward.Step(1999L, false),
				CreditSpendReward.step(1999L, 0L));
		assertEquals(new CreditSpendReward.Step(1999L, false),
				CreditSpendReward.step(1999L, -10L));
	}

	@Test
	void impossibleSavedStateNeverGrantsAgain() {
		CreditSpendReward.Step step = CreditSpendReward.step(2500L, 2000L);
		assertFalse(step.grant());
		assertEquals(-1L, step.state());
	}
}
