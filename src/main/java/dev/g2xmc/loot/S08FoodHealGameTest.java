package dev.g2xmc.loot;

import dev.g2xmc.data.FormalS08FoodTable;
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

	@GameTest(maxTicks = 40)
	public void s08FoodHealAppliesResetHpStepWithClampAndDownGate(GameTestHelper helper) {
		double heal = S08FoodHeal.amount(100.0, 0.0, 0.0, 0.0, false);
		S08FoodHeal.ResetResult normal = S08FoodHeal.applyFoodHeal(
				90.0, 100.0, heal, true, false, false, false);
		helper.assertTrue(normal.applied() && close(normal.hp(), 95.0),
				"food reset_HP_step must add the heal amount normally");
		S08FoodHeal.ResetResult capped = S08FoodHeal.applyFoodHeal(
				98.0, 100.0, heal, true, false, false, false);
		helper.assertTrue(capped.applied() && close(capped.hp(), 100.0),
				"food reset_HP_step must clamp current HP to HP_max");
		S08FoodHeal.ResetResult floored = S08FoodHeal.applyFoodHeal(
				2.0, 100.0, -5.0, true, false, false, false);
		helper.assertTrue(floored.applied() && close(floored.hp(), 0.0),
				"reset_HP_step must clamp the sum to the original lower bound 0");
		S08FoodHeal.ResetResult zeroMax = S08FoodHeal.applyFoodHeal(
				5.0, 0.0, heal, true, false, false, false);
		helper.assertTrue(zeroMax.applied() && close(zeroMax.hp(), 0.0),
				"zero HP_max must clamp the resulting HP to 0");

		assertBlocked(helper, "not locally controlled",
				S08FoodHeal.applyFoodHeal(90.0, 100.0, heal, false, false, false, false), 90.0);
		assertBlocked(helper, "Is_down?",
				S08FoodHeal.applyFoodHeal(90.0, 100.0, heal, true, true, false, false), 90.0);
		assertBlocked(helper, "Is_down/GetUp_anim",
				S08FoodHeal.applyFoodHeal(90.0, 100.0, heal, true, false, true, false), 90.0);
		assertBlocked(helper, "CC_TEN_down_skill_start",
				S08FoodHeal.applyFoodHeal(90.0, 100.0, heal, true, false, false, true), 90.0);

		expectRejected(helper, "currentHp must be finite", () ->
				S08FoodHeal.applyFoodHeal(Double.NaN, 100.0, heal, true, false, false, false));
		expectRejected(helper, "hpMax must be finite", () ->
				S08FoodHeal.applyFoodHeal(90.0, Double.POSITIVE_INFINITY, heal, true, false, false, false));
		expectRejected(helper, "healAmount must be finite", () ->
				S08FoodHeal.applyFoodHeal(90.0, 100.0, Double.NEGATIVE_INFINITY, true, false, false, false));
		expectRejected(helper, "hpMax must be >= 0", () ->
				S08FoodHeal.applyFoodHeal(90.0, -1.0, heal, true, false, false, false));
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void s08FoodHealFormatsTypeTextWithRoundedPercent(GameTestHelper helper) {
		helper.assertTrue(S08FoodHeal.displayPercent(0.0, 0.0, 0.0, false) == 5,
				"default UI food heal percent must be 5");
		helper.assertTrue(S08FoodHeal.displayPercent(0.0, 0.0, 0.0, true) == 7,
				"S3_on UI food heal percent must be 7");
		helper.assertTrue(S08FoodHeal.displayPercent(0.1, 0.05, 0.05, false) == 6,
				"additive bonuses must produce rounded 6% for default food");
		helper.assertTrue(S08FoodHeal.displayPercent(0.1, 0.05, 0.05, true) == 8,
				"additive bonuses plus S3_on must round 8.4 to 8");
		helper.assertTrue(S08FoodHeal.displayPercent(0.01, 0.0, 0.0, false) == 5,
				"5.05 must round to 5");
		helper.assertTrue(S08FoodHeal.displayPercent(0.19, 0.0, 0.0, false) == 6,
				"5.95 must round to 6");
		helper.assertTrue(S08FoodHeal.displayPercent(-2.0, 0.0, 0.0, false) == -5,
				"UI percent branch has no FClamp; negative bonus must stay -5");
		helper.assertTrue(S08FoodHeal.displayPercent(2_000_000.0, 0.0, 0.0, false) == 10_000_005,
				"UI percent branch has no upper FClamp; huge bonus must produce 10000005");
		helper.assertTrue(close(S08FoodHeal.amount(100.0, -2.0, 0.0, 0.0, false), 0.0),
				"HP amount must still clamp negative product to 0");
		helper.assertTrue(close(S08FoodHeal.amount(100.0, 2_000_000.0, 0.0, 0.0, false), 1_000_000.0),
				"HP amount must still clamp large product to 10000 * HP_max");

		String sample = "\u6d88\u8017\u4ee5\u6062\u590d{X}\u751f\u547d\u503c";
		helper.assertTrue(sample.replace("{X}", "5%").equals(
						S08FoodHeal.formatTypeText(sample, 0.0, 0.0, 0.0, false)),
				"formatted type_text must replace {X} with 5% at default");
		helper.assertTrue(sample.replace("{X}", "7%").equals(
						S08FoodHeal.formatTypeText(sample, 0.0, 0.0, 0.0, true)),
				"formatted type_text must replace {X} with 7% when S3_on");
		helper.assertTrue(sample.replace("{X}", "8%").equals(
						S08FoodHeal.formatTypeText(sample, 0.1, 0.05, 0.05, true)),
				"formatted type_text must replace {X} with rounded 8% under bonuses");
		String actual = FormalS08FoodTable.current().entry(668).typeText();
		String formatted = S08FoodHeal.formatTypeText(actual, 0.0, 0.0, 0.0, false);
		helper.assertTrue(!formatted.contains("{X}") && formatted.contains("5%"),
				"original 668 type_text must preview with {X} replaced by 5%");
		expectRejected(helper, "S08 food type_text must not be blank", () ->
				S08FoodHeal.formatTypeText(" ", 0.0, 0.0, 0.0, false));
		expectRejected(helper, "S08 food type_text must not be blank", () ->
				S08FoodHeal.formatTypeText(null, 0.0, 0.0, 0.0, false));
		expectRejected(helper, "S08 food type_text must contain the literal {X} placeholder", () ->
				S08FoodHeal.formatTypeText("no placeholder", 0.0, 0.0, 0.0, false));
		expectRejected(helper, "food_Heal_skill_gain% must be finite", () ->
				S08FoodHeal.displayPercent(Double.NaN, 0.0, 0.0, false));
		expectRejected(helper, "food_Heal_equipment_gain% must be finite", () ->
				S08FoodHeal.displayPercent(0.0, Double.POSITIVE_INFINITY, 0.0, false));
		expectRejected(helper, "bandge_Heal_EQ_suit_gain% must be finite", () ->
				S08FoodHeal.displayPercent(0.0, 0.0, Double.NEGATIVE_INFINITY, false));
		helper.succeed();
	}

	private static void assertBlocked(GameTestHelper helper, String gate, S08FoodHeal.ResetResult result,
			double expectedHp) {
		helper.assertTrue(!result.applied() && close(result.hp(), expectedHp),
				"reset_HP_step gate must leave HP unchanged and unapplied for " + gate);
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
