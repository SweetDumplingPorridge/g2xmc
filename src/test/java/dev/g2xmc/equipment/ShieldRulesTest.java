package dev.g2xmc.equipment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ShieldRulesTest {
	@Test
	void realGeneratorsDefaultToBreakProtectionAndDoNotDesignateARechargeCandidate() {
		for (int id = 296; id <= 301; id++) {
			ShieldRules.Rule rule = ShieldRules.ruleForId(id);
			assertTrue(rule.breakProtection(), "generator " + id + " must keep break protection on");
			assertNull(rule.rechargeDelaySeconds(),
					"generator " + id + " must follow the configured base delay, not a chosen candidate");
		}
	}

	@Test
	void breakProtectionAndRechargeDelayAreIndependentAndValidated() {
		ShieldRules.Rule zeroWithProtection = new ShieldRules.Rule(true, 0.0);
		ShieldRules.Rule delayedWithoutProtection = new ShieldRules.Rule(false, 5.0);
		assertTrue(zeroWithProtection.breakProtection());
		assertEquals(0.0, zeroWithProtection.rechargeDelaySeconds());
		assertFalse(delayedWithoutProtection.breakProtection());
		assertEquals(5.0, delayedWithoutProtection.rechargeDelaySeconds());
		assertThrows(IllegalArgumentException.class, () -> new ShieldRules.Rule(true, -0.1));
		assertThrows(IllegalArgumentException.class, () -> new ShieldRules.Rule(true, Double.NaN));
	}
}
