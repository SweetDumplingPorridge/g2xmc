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
 * <p>WP3 C1 static evidence: original {@code USE_check_can_use_food?}
 * (Export 3112) ORs {@code ragdoll_stop_input}, {@code Is_death?},
 * {@code Is_down/GetUp_anim}, {@code resistence_anim} and {@code Is_using?}
 * in that order, then negates the result to produce {@code can_use?}.
 * {@link #canUseFood(UseGate)} models that pure boolean gate; the real source
 * and runtime meaning of the five inputs remain UNVERIFIED/NOT RUN. The
 * existing overload delegates with all five inputs false, preserving its old
 * behavior, while the {@link UseGate} overload evaluates the gate before food
 * selection and returns the rejected preview without consuming or healing.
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

	/** Five original inputs ORed, in order, by {@code USE_check_can_use_food?}. */
	public record UseGate(boolean ragdollStopInput, boolean isDeath,
			boolean isDownGetUpAnim, boolean resistanceAnim, boolean isUsing) {
	}

	private FoodUsePreview() {
	}

	public static boolean canUseFood(UseGate gate) {
		if (gate == null) {
			throw new IllegalArgumentException("gate must not be null");
		}
		return !(gate.ragdollStopInput() || gate.isDeath() || gate.isDownGetUpAnim()
				|| gate.resistanceAnim() || gate.isUsing());
	}

	public static Preview previewUse(List<FoodBackpackSelection.Candidate> backpack,
			double currentHp, double hpMax, double foodHealSkillGain, double foodHealEquipmentGain,
			double bandageHealSuitGain, boolean s3On, boolean locallyControlled, boolean isDown,
			boolean isDownGetUpAnim, boolean tenDownSkillStart) {
		return previewUse(backpack, currentHp, hpMax, foodHealSkillGain, foodHealEquipmentGain,
				bandageHealSuitGain, s3On, locallyControlled, isDown, isDownGetUpAnim,
				tenDownSkillStart, new UseGate(false, false, false, false, false));
	}

	public static Preview previewUse(List<FoodBackpackSelection.Candidate> backpack,
			double currentHp, double hpMax, double foodHealSkillGain, double foodHealEquipmentGain,
			double bandageHealSuitGain, boolean s3On, boolean locallyControlled, boolean isDown,
			boolean isDownGetUpAnim, boolean tenDownSkillStart, UseGate gate) {
		requireFinite("currentHp", currentHp);
		requireFinite("hpMax", hpMax);
		requireFinite("food_Heal_skill_gain%", foodHealSkillGain);
		requireFinite("food_Heal_equipment_gain%", foodHealEquipmentGain);
		requireFinite("bandge_Heal_EQ_suit_gain%", bandageHealSuitGain);
		if (hpMax < 0.0) {
			throw new IllegalArgumentException("hpMax must be >= 0, was " + hpMax);
		}
		if (!canUseFood(gate)) {
			return rejected(currentHp);
		}
		if (!locallyControlled) {
			return rejected(currentHp);
		}
		int backpackIndex = FoodBackpackSelection.firstConsumableFoodIndex(backpack);
		if (backpackIndex < 0) {
			return rejected(currentHp);
		}
		double healAmount = S08FoodHeal.amount(
				hpMax, foodHealSkillGain, foodHealEquipmentGain, bandageHealSuitGain, s3On);
		S08FoodHeal.ResetResult application = S08FoodHeal.applyFoodHeal(
				currentHp, hpMax, healAmount, locallyControlled, isDown, isDownGetUpAnim, tenDownSkillStart);
		int displayedPercent = S08FoodHeal.displayPercent(
				foodHealSkillGain, foodHealEquipmentGain, bandageHealSuitGain, s3On);
		return new Preview(true, backpackIndex, healAmount, application, displayedPercent);
	}

	private static Preview rejected(double currentHp) {
		return new Preview(false, -1, 0.0,
				new S08FoodHeal.ResetResult(false, currentHp), 0);
	}

	private static void requireFinite(String name, double value) {
		if (!Double.isFinite(value)) {
			throw new IllegalArgumentException(name + " must be finite, was " + value);
		}
	}
}
