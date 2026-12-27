package dev.g2xmc.combat;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecallRulesTest {
	@Test void penaltiesAreRelativeToBaseAndCapped() {
		assertEquals(.50, RecallRules.lossRate(.5, 0));
		assertEquals(.45, RecallRules.lossRate(.5, -.1), 1e-8);
		assertEquals(0, RecallRules.lossRate(.5, -1));
		assertEquals(0, RecallRules.lossRate(.5, -1.2));
		assertEquals(1, RecallRules.lossRate(.9, .4));
	}

	@Test void protectLeftmostBackpackSlotsWithoutCountingHotbarAsFirstRow() {
		for (int i = 0; i < 36; i++) {
			assertEquals(i >= 9 && i <= 11, RecallRules.protectedSlot(i, 3));
			assertEquals(i == 9, RecallRules.protectedSlot(i, 1));
			assertFalse(RecallRules.protectedSlot(i, 0));
		}
	}

	@Test void countdownRoundsUpAndResetsForHelp() {
		var clock = new RecallRules.Window(1000, 200, false);
		assertEquals(10, clock.seconds(1000));
		assertEquals(10, clock.seconds(1019));
		assertEquals(9, clock.seconds(1020));
		assertEquals(1, clock.seconds(1199));
		assertEquals(0, clock.seconds(1200));
		assertEquals(10, new RecallRules.Window(1000, 200, true).seconds(3000));
		assertEquals(1, new RecallRules.Window(1000, 5, false).seconds(1000));
	}
}
