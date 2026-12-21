package dev.g2xmc.skill;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The dash refusal rule is a pure predicate so it can be tested without a level. */
class SkillDashGuardTest {
	@Test
	void groundStandingPlayerMayDash() {
		assertTrue(SkillExecutor.mayTravel(false, false));
	}

	@Test
	void riderMayNotDash() {
		assertFalse(SkillExecutor.mayTravel(true, false));
	}

	@Test
	void sleepingPlayerMayNotDash() {
		assertFalse(SkillExecutor.mayTravel(false, true));
	}

	@Test
	void riderThatIsAlsoSleepingIsStillRefused() {
		assertFalse(SkillExecutor.mayTravel(true, true));
	}
}
