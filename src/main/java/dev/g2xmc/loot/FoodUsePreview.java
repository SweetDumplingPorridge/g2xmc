package dev.g2xmc.loot;

import java.util.List;

/**
 * Unattached read-only preview composing the decoded original v1.0.52 food-use
 * sequence.
 *
 * <p>Static evidence order: the menu path calls
 * {@code item_use_and_destroy_food} (D167 filter/removal: first backpack
 * candidate with main/use ordinals 1 and not in the special exclusion list);
 * if it returns {@code get_food? = true}, {@code use_food_self} (D162) computes
 * the HP amount and calls {@code reset_HP_step(amount, false, false)} (D163
 * gates and clamps); the item tooltip's UI percent branch is D164. If no food
 * candidate exists, this preview returns consumed=false with no heal,
 * application=false and percent 0. This class does not mutate the backpack,
 * remove/consume items, update UI, change HP or register items; actual hook
 * order, state and runtime behavior remain UNVERIFIED/NOT RUN.
 * <p>D169 fidelity fix: {@code item_use_and_destroy_food} checks
 * {@code IsLocallyControlled} at statements 4-5 before scanning/removing
 * backpack rows, so non-local calls return consumed=false with no heal,
 * application or displayed percent. Inputs are validated before any early
 * return, and {@link Preview} enforces index/null invariants.
 */
public final class FoodUsePreview {
	public record Preview(boolean consumed, int backpackIndex, double healAmount,
			S08FoodHeal.ResetResult application, int displayedPercent) {
		public Preview {
			if (application == null) {
				throw new IllegalArgumentException("application must not be null");
			}
			if (consumed && backpackIndex < 0) {
				throw new IllegalArgumentException("consumed=true requires backpackIndex >= 0");
			}
			if (!consumed && backpackIndex != -1) {
				throw new IllegalArgumentException("consumed=false requires backpackIndex == -1");
			}
		}
	}

	private FoodUsePreview() {
	}

	public static Preview previewUse(List<FoodBackpackSelection.Candidate> backpack,
			double currentHp, double hpMax, double foodHealSkillGain, double foodHealEquipmentGain,
			double bandageHealSuitGain, boolean s3On, boolean locallyControlled, boolean isDown,
			boolean isDownGetUpAnim, boolean tenDownSkillStart) {
		requireFinite("currentHp", currentHp);
		requireFinite("hpMax", hpMax);
		requireFinite("food_Heal_skill_gain%", foodHealSkillGain);
		requireFinite("food_Heal_equipment_gain%", foodHealEquipmentGain);
		requireFinite("bandge_Heal_EQ_suit_gain%", bandageHealSuitGain);
		if (hpMax < 0.0) {
			throw new IllegalArgumentException("hpMax must be >= 0, was " + hpMax);
		}
		if (!locallyControlled) {
			return new Preview(false, -1, 0.0,
					new S08FoodHeal.ResetResult(false, currentHp), 0);
		}
		int backpackIndex = FoodBackpackSelection.firstConsumableFoodIndex(backpack);
		if (backpackIndex < 0) {
			return new Preview(false, -1, 0.0,
					new S08FoodHeal.ResetResult(false, currentHp), 0);
		}
		double healAmount = S08FoodHeal.amount(
				hpMax, foodHealSkillGain, foodHealEquipmentGain, bandageHealSuitGain, s3On);
		S08FoodHeal.ResetResult application = S08FoodHeal.applyFoodHeal(
				currentHp, hpMax, healAmount, locallyControlled, isDown, isDownGetUpAnim, tenDownSkillStart);
		int displayedPercent = S08FoodHeal.displayPercent(
				foodHealSkillGain, foodHealEquipmentGain, bandageHealSuitGain, s3On);
		return new Preview(true, backpackIndex, healAmount, application, displayedPercent);
	}

	private static void requireFinite(String name, double value) {
		if (!Double.isFinite(value)) {
			throw new IllegalArgumentException(name + " must be finite, was " + value);
		}
	}
}
