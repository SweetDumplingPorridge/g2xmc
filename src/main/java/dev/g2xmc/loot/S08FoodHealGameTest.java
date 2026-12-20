package dev.g2xmc.loot;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** D162: static original use_food_self HP restore formula preview. */
public final class S08FoodHealGameTest {
	@GameTest(maxTicks = 40)
	public void s08FoodHealMatchesOriginalUseFoodSelfFormula(GameTestHelper helper) {
		helper.assertTrue(close(S08FoodHeal.amount(100.0, 0.0, 0.0, 0.0, false), 5.0),
				"default food heal must be HP_max * 0.05");
		helper.assertTrue(close(S08FoodHeal.amount(100.0, 0.0, 0.0, 0.0, true), 7.0),
				"S3_on must add the original 0.02 factor; expected HP_max * 0.07");
		helper.assertTrue(close(S08FoodHeal.amount(200.0, 0.1, 0.05, 0.05, false), 12.0),
				"original additive bonus multiplier must be 1 + skill + equipment + suit");
		helper.assertTrue(close(S08FoodHeal.amount(200.0, 0.1, 0.05, 0.05, true), 16.8),
				"S3_on must combine with additive bonuses");
		helper.assertTrue(close(S08FoodHeal.amount(100.0, -2.0, 0.0, 0.0, false), 0.0),
				"negative product must clamp to the original lower bound 0");
		helper.assertTrue(close(S08FoodHeal.amount(200.0, 1_000_000.0, 0.0, 0.0, false), 2_000_000.0),
				"large product must clamp to the original upper bound 10000 before HP_max");
		helper.assertTrue(close(S08FoodHeal.amount(0.0, 0.0, 0.0, 0.0, true), 0.0),
				"zero HP_max must produce zero heal");
		expectRejected(helper, "hpMax must be finite", () ->
				S08FoodHeal.amount(Double.NaN, 0.0, 0.0, 0.0, false));
		expectRejected(helper, "food_Heal_skill_gain% must be finite", () ->
				S08FoodHeal.amount(100.0, Double.POSITIVE_INFINITY, 0.0, 0.0, false));
		expectRejected(helper, "food_Heal_equipment_gain% must be finite", () ->
				S08FoodHeal.amount(100.0, 0.0, Double.NEGATIVE_INFINITY, 0.0, false));
		expectRejected(helper, "bandge_Heal_EQ_suit_gain% must be finite", () ->
				S08FoodHeal.amount(100.0, 0.0, 0.0, Double.NaN, false));
		expectRejected(helper, "hpMax must be >= 0", () ->
				S08FoodHeal.amount(-1.0, 0.0, 0.0, 0.0, false));
		helper.succeed();
	}

	private static boolean close(double actual, double expected) {
		return Math.abs(actual - expected) < 1e-9;
	}

	private static void expectRejected(GameTestHelper helper, String needle, Runnable action) {
		boolean rejected = false;
		String message = "";
		try {
			action.run();
		} catch (IllegalArgumentException expectedFailure) {
			rejected = true;
			message = expectedFailure.getMessage() == null ? "" : expectedFailure.getMessage();
		}
		helper.assertTrue(rejected, "invalid S08 food heal input must be rejected: " + needle);
		helper.assertTrue(message.contains(needle),
				"rejection should mention '" + needle + "', got: " + message);
	}
}
