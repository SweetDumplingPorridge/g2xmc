package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.g2xmc.combat.CombatSession;
import org.junit.jupiter.api.Test;

/**
 * Locks the hunger-to-stamina conversion.
 *
 * <p>The stamina cap is {@code statCap × (0.10 + 0.90 × hunger/20)}: an empty bar
 * still leaves 10%, a full bar leaves 100%, linear in between. Kept as a pure
 * function so the curve is testable without a player.
 */
class CombatSessionTest {

	@Test
	void emptyHungerStillLeavesTenPercent() {
		assertEquals(0.10, CombatSession.hungerMultiplier(0.0), 1e-9);
	}

	@Test
	void fullHungerLeavesTheWholeCap() {
		assertEquals(1.0, CombatSession.hungerMultiplier(1.0), 1e-9);
		assertEquals(1.0, CombatSession.hungerMultiplier(20.0 / 20.0), 1e-9);
	}

	@Test
	void halfwayHungerLandsMidwayBetweenTenAndHundred() {
		// 0.10 + 0.90 * 0.5 = 0.55
		assertEquals(0.55, CombatSession.hungerMultiplier(0.5), 1e-9);
	}

	@Test
	void theCurveIsLinearAcrossTheWholeRange() {
		for (int hunger = 0; hunger <= 20; hunger++) {
			double expected = 0.10 + 0.90 * (hunger / 20.0);
			assertEquals(expected, CombatSession.hungerMultiplier(hunger / 20.0), 1e-9,
					"hunger " + hunger + " should map to " + expected);
		}
	}

	@Test
	void outOfRangeInputsAreClamped() {
		assertEquals(0.10, CombatSession.hungerMultiplier(-3.0), 1e-9);
		assertEquals(1.0, CombatSession.hungerMultiplier(5.0), 1e-9);
	}

	@Test
	void theMultiplierOnlyEverShrinksTheCap() {
		for (int hunger = 0; hunger <= 20; hunger++) {
			double multiplier = CombatSession.hungerMultiplier(hunger / 20.0);
			assertTrue(multiplier >= 0.10 && multiplier <= 1.0,
					"hunger " + hunger + " produced an out-of-range multiplier " + multiplier);
		}
	}
}
