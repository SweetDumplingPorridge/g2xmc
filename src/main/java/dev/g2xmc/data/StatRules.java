package dev.g2xmc.data;

/**
 * The numeric contract for the stat system, loaded from {@code stats.json}.
 *
 * <p>Plain data so balance can be retuned without code, and so the graduation
 * targets are testable instead of living in a comment.
 *
 * <p>The per-stat cap is 282, derived from the original game's ceiling:
 * 12 equipment slots x 16 (best single-stat roll on red gear) = 192,
 * plus 42 assignable points (40 from levels + 2 starting),
 * plus upgrades: 12 slots x 2 upgrades x 2 points = 48.
 */
public record StatRules(Budget budget, Caps caps, GraduationTargets graduationTargets, Baseline baseline) {

	public record Budget(int levelPoints, int equipmentPointsMax, int graduationPoints) {
	}

	public record Caps(int perStat, double armor, double dodgeChance, double critChance) {
	}

	/** Vanilla-plus-mod reference values the targets are relative to. */
	public record Baseline(
			double maxHealth,
			double armor,
			double meleeDamage,
			double movementSpeed,
			double stamina,
			double shield,
			double critDamageMultiplier) {
	}

	/** The value of each dimension when the whole budget is spent on its stat. */
	public record GraduationTargets(
			double maxHealth,
			double armor,
			double meleeDamageMultiplier,
			double gunDamageMultiplier,
			double skillDamageMultiplier,
			double reloadTimeMultiplier,
			double movementSpeedBonus,
			double noiseMultiplier,
			double dodgeChance,
			double critChance) {
	}
}
