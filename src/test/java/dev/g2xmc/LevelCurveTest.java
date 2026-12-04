package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.g2xmc.player.CharacterState;
import dev.g2xmc.progression.LevelCurve;
import org.junit.jupiter.api.Test;

class LevelCurveTest {
	@Test
	void firstLevelNeeds400Exp() {
		assertEquals(400.0, LevelCurve.expToNext(1));
	}

	@Test
	void curveGrowsWithLevel() {
		assertTrue(LevelCurve.expToNext(10) > LevelCurve.expToNext(1));
		assertTrue(LevelCurve.expToNext(50) > LevelCurve.expToNext(10));
	}

	@Test
	void oneLevelGrantsOneSkillPoint() {
		CharacterState state = new CharacterState();
		int gained = LevelCurve.addExp(state, 400);
		assertEquals(1, gained);
		assertEquals(2, state.level);
		assertEquals(1, state.skillPoints);
	}

	@Test
	void everyFiveLevelsGrantsTwoStatePoints() {
		CharacterState state = new CharacterState();
		state.level = 4;
		state.exp = 0;
		double needed = LevelCurve.expToNext(4);
		LevelCurve.addExp(state, needed);
		assertEquals(5, state.level);
		assertEquals(2, state.statePoints);
	}

	@Test
	void rebirthOnlyAtMaxLevel() {
		CharacterState state = new CharacterState();
		state.level = 99;
		assertTrue(!LevelCurve.rebirth(state));
		state.level = 100;
		assertTrue(LevelCurve.rebirth(state));
		assertEquals(1, state.level);
	}

	@Test
	void expIsNotLostWhenBelowThreshold() {
		CharacterState state = new CharacterState();
		LevelCurve.addExp(state, 100);
		assertEquals(1, state.level);
		assertEquals(100.0, state.exp);
	}
}
