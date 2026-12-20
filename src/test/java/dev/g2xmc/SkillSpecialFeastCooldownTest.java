package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.g2xmc.skill.SkillExecutor;
import org.junit.jupiter.api.Test;

class SkillSpecialFeastCooldownTest {
	@Test
	void foodPolicyIsExplicitAndBounded() {
		var policy = dev.g2xmc.data.GameplayData.foodPolicy();
		assertEquals(new dev.g2xmc.data.GameplayData.FoodPolicy(0, 0, true, 1), policy);
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
				() -> new dev.g2xmc.data.GameplayData.FoodPolicy(0, Float.NaN, true, 1));
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
				() -> new dev.g2xmc.data.GameplayData.FoodPolicy(0, 0, true, -1));
	}

	@Test
	void reductionIsOnePercentRoundedToNearestTick() {
		assertEquals(4, SkillExecutor.specialFeastCooldownReduction(400));
		assertEquals(2, SkillExecutor.specialFeastCooldownReduction(200));
		assertEquals(2, SkillExecutor.specialFeastCooldownReduction(160));
		assertEquals(2, SkillExecutor.specialFeastCooldownReduction(150));
		assertEquals(3, SkillExecutor.specialFeastCooldownReduction(250));
		assertEquals(1, SkillExecutor.specialFeastCooldownReduction(149));
		assertEquals(1, SkillExecutor.specialFeastCooldownReduction(120));
		assertEquals(10, SkillExecutor.specialFeastCooldownReduction(1000));
	}

	@Test
	void reductionHasMinimumOneTickAndHandlesNonPositiveBase() {
		assertEquals(1, SkillExecutor.specialFeastCooldownReduction(50));
		assertEquals(1, SkillExecutor.specialFeastCooldownReduction(49));
		assertEquals(1, SkillExecutor.specialFeastCooldownReduction(1));
		assertEquals(0, SkillExecutor.specialFeastCooldownReduction(0));
		assertEquals(0, SkillExecutor.specialFeastCooldownReduction(-100));
		assertEquals(21474836, SkillExecutor.specialFeastCooldownReduction(Integer.MAX_VALUE));
	}

	@Test
	void shorteningCapsAtRemainingAndNeverGoesBelowZero() {
		assertEquals(158L, SkillExecutor.specialFeastShortenedRemaining(160L, 160));
		assertEquals(0L, SkillExecutor.specialFeastShortenedRemaining(2L, 160));
		assertEquals(0L, SkillExecutor.specialFeastShortenedRemaining(1L, 400));
		assertEquals(0L, SkillExecutor.specialFeastShortenedRemaining(4L, 400));
		assertEquals(1L, SkillExecutor.specialFeastShortenedRemaining(3L, 160));
	}

	@Test
	void expiredCooldownStaysAtZeroAndInvalidBaseLeavesRemainingAlone() {
		assertEquals(0L, SkillExecutor.specialFeastShortenedRemaining(0L, 160));
		assertEquals(0L, SkillExecutor.specialFeastShortenedRemaining(-20L, 160));
		assertEquals(100L, SkillExecutor.specialFeastShortenedRemaining(100L, 0));
	}
}
