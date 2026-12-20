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
 * This class is not wired to eating, items, drops or player HP.
 */
public final class S08FoodHeal {
	public static final double BASE_FRACTION = 0.05;
	public static final double S3_ON_BONUS = 0.02;
	public static final double MAX_FRACTION = 10000.0;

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
		double bonus = 1.0 + foodHealSkillGain + foodHealEquipmentGain + bandageHealSuitGain;
		double base = BASE_FRACTION + (s3On ? S3_ON_BONUS : 0.0);
		double fraction = Math.max(0.0, Math.min(MAX_FRACTION, bonus * base));
		return hpMax * fraction;
	}

	private static void requireFinite(String name, double value) {
		if (!Double.isFinite(value)) {
			throw new IllegalArgumentException(name + " must be finite, was " + value);
		}
	}
}
