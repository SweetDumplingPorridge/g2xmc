package dev.g2xmc.loot;

/**
 * Unattached read-only preview of the original v1.0.52 Player_BP_Child
 * {@code use_food_self} HP restore calculation (static evidence: Ubergraph
 * entry point 718758, bytecode block 27019-27033 in the decoded asset).
 *
 * <p>Original formula:
 * {@code amount = HP_max * clamp((1 + food_Heal_skill_gain% +
 * food_Heal_equipment_gain% + bandge_Heal_EQ_suit_gain%) * (0.05 +
 * (S3_on ? 0.02 : 0)), 0, 10000)}, followed by
 * {@code reset_HP_step(amount, false, false)}. Input names mirror the original
 * float variables; units, actual HP_max, the source of S3_on, the {@code {X}}
 * description substitution and real runtime healing are UNVERIFIED/NOT RUN.
 * <p>D163 static evidence: the original {@code reset_HP_step(amount, false, false)}
 * implementation (entry 533120, Ubergraph block 20434-20454) requires local
 * control and, because down_reset is false, rejects {@code Is_down?},
 * {@code Is_down/GetUp_anim} and {@code CC_TEN_down_skill_start}; check_gain
 * false multiplies the argument by 1.0, then clamps
 * {@code HP_current + amount} into [0, HP_max] and calls {@code set_HP_current}
 * and {@code OFL_HP_check}. This class is not wired to eating, items, drops or
 * player HP.
 * <p>D164 static evidence: original {@code UI_item_hovered.update_block_4}
 * splits {@code type_text} at the literal {@code {X}}; for
 * {@code item_class_main} ordinal 1 and {@code item_class_use} ordinal 1
 * (all 11 S08 rows have main {@code NewEnumerator1}=1 and use
 * {@code NewEnumerator3}=1) it displays left + {@code Round(fraction * 100)} +
 * {@code "%"} + right, using the same food bonus fraction as D162.
 * Unlike the use_food_self HP amount, that UI branch has no FClamp, so D165
 * keeps {@link #displayPercent} unclamped while {@link #amount} keeps the
 * original [0, 10000] clamp. {@link #formatTypeText} previews only that
 * branch; actual widget rendering and other branches remain UNVERIFIED.
 */
public final class S08FoodHeal {
	public static boolean isHealingFood(int id) {
		return id >= 668 && id <= 770;
	}

	public static final String FOOD_HEALING_TALENT_KEY = "S19_food_healing_gain%";
	public static final double BASE_FRACTION = 0.05;
	public static final double S3_ON_BONUS = 0.02;
	public static final double MAX_FRACTION = 10000.0;

	public record ResetResult(boolean applied, double hp) {
	}

	private S08FoodHeal() {
	}

	public static double amount(double hpMax, double foodHealSkillGain, double foodHealEquipmentGain,
			double bandageHealSuitGain, boolean s3On) {
		requireFinite("hpMax", hpMax);
		requireFinite("food_Heal_skill_gain%", foodHealSkillGain);
		requireFinite("food_Heal_equipment_gain%", foodHealEquipmentGain);
		requireFinite("bandge_Heal_EQ_suit_gain%", bandageHealSuitGain);
		if (hpMax < 0.0) {
			throw new IllegalArgumentException("hpMax must be >= 0, was " + hpMax);
		}
		double fraction = Math.max(0.0, Math.min(MAX_FRACTION,
				rawFraction(foodHealSkillGain, foodHealEquipmentGain, bandageHealSuitGain, s3On)));
		return hpMax * fraction;
	}

	private static double rawFraction(double foodHealSkillGain, double foodHealEquipmentGain,
			double bandageHealSuitGain, boolean s3On) {
		double bonus = 1.0 + foodHealSkillGain + foodHealEquipmentGain + bandageHealSuitGain;
		double base = BASE_FRACTION + (s3On ? S3_ON_BONUS : 0.0);
		return bonus * base;
	}

	public static ResetResult applyFoodHeal(double currentHp, double hpMax, double healAmount,
			boolean locallyControlled, boolean isDown, boolean isDownGetUpAnim, boolean tenDownSkillStart) {
		requireFinite("currentHp", currentHp);
		requireFinite("hpMax", hpMax);
		requireFinite("healAmount", healAmount);
		if (hpMax < 0.0) {
			throw new IllegalArgumentException("hpMax must be >= 0, was " + hpMax);
		}
		if (!locallyControlled || isDown || isDownGetUpAnim || tenDownSkillStart) {
			return new ResetResult(false, currentHp);
		}
		double next = Math.max(0.0, Math.min(hpMax, currentHp + healAmount));
		return new ResetResult(true, next);
	}

	public static int displayPercent(double foodHealSkillGain, double foodHealEquipmentGain,
			double bandageHealSuitGain, boolean s3On) {
		requireFinite("food_Heal_skill_gain%", foodHealSkillGain);
		requireFinite("food_Heal_equipment_gain%", foodHealEquipmentGain);
		requireFinite("bandge_Heal_EQ_suit_gain%", bandageHealSuitGain);
		double fraction = rawFraction(foodHealSkillGain, foodHealEquipmentGain, bandageHealSuitGain, s3On);
		return (int) Math.round(fraction * 100.0);
	}

	public static String formatTypeText(String typeText, double foodHealSkillGain,
			double foodHealEquipmentGain, double bandageHealSuitGain, boolean s3On) {
		if (typeText == null || typeText.isBlank()) {
			throw new IllegalArgumentException("S08 food type_text must not be blank");
		}
		int index = typeText.indexOf("{X}");
		if (index < 0) {
			throw new IllegalArgumentException(
					"S08 food type_text must contain the literal {X} placeholder");
		}
		String percent = displayPercent(
				foodHealSkillGain, foodHealEquipmentGain, bandageHealSuitGain, s3On) + "%";
		return typeText.substring(0, index) + percent + typeText.substring(index + 3);
	}

	private static void requireFinite(String name, double value) {
		if (!Double.isFinite(value)) {
			throw new IllegalArgumentException(name + " must be finite, was " + value);
		}
	}
}
