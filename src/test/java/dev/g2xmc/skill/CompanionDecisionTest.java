package dev.g2xmc.skill;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class CompanionDecisionTest {
	@Test void dangerIsAWeightAndLowHealthNeverStartsACombat() {
		assertEquals(0, CompanionDecision.weight(0,8,.1,.1,false));
		assertEquals(.90, CompanionDecision.weight(6,8,.4,.2,false), 1e-8);
		assertEquals(.575, CompanionDecision.weight(6,12,.4,.2,true), 1e-8);
		assertEquals(.75, CompanionDecision.weight(6,10,.4,.2,false), 1e-8);
		assertEquals(.675, CompanionDecision.weight(6,10,.4,.2,true), 1e-8);
		assertEquals(.825, CompanionDecision.weight(6,8,.4,.2,true), 1e-8);
		assertEquals(.80, CompanionDecision.weight(6,8,.5,.25,false), 1e-8);
		assertEquals(1, CompanionDecision.weight(99,8,.5,.25,false));
	}

	@Test void soleReadySlotOrEmergencyWinsAndBothMayFail() {
		assertEquals(0, CompanionDecision.choose(false,.1,.1,.3,.4));
		assertEquals(1, CompanionDecision.choose(true,.5,.6,.4,.3));
		assertEquals(2, CompanionDecision.choose(false,.5,.6,.4,.3));
		assertEquals(2, CompanionDecision.choose(true,0,.6,0,.3));
		assertEquals(1, CompanionDecision.choose(false,.1,0,.05,0));
	}
}
