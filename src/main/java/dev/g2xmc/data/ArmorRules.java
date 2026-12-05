package dev.g2xmc.data;

/**
 * The MC to G2 armour conversion parameters, read from {@code armor.json}.
 *
 * <p>Two independent quantities come out of the vanilla armour values, and the
 * design keeps them apart on purpose:
 * <ul>
 *   <li><b>coverage</b> — the fraction of an incoming hit the armour plate is
 *       asked to take, interpolated from vanilla armour points
 *       ({@code 详细设计-属性与装备-v0.1.md} §7.1, anchor leather 7 -> netherite 20);</li>
 *   <li><b>capacity</b> — the independent pool the plate spends, so armour can be
 *       worn down and repaired without the item ever breaking.</li>
 * </ul>
 *
 * <p>No decoded G2 row carries an armour capacity number, so
 * {@code capacity.per_armor_point} is a documented tuning parameter, not a
 * restored original value. The two anchors (leather ≈ 0.35 / 1.0, netherite
 * ≈ 1.0 / 1.6) <em>are</em> the values the owner accepted in the plan, and the
 * unit tests lock them.
 */
public record ArmorRules(
		/** Armour points that map to full coverage (a full netherite set is 20). */
		double armorPointsFull,
		/** Upper bound of the coverage ratio, so a future set can be capped below 1. */
		double coverageMax,
		/** Efficiency gained per toughness point against ranged damage. */
		double toughnessPerRanged,
		/** Efficiency gained per toughness point against melee damage. */
		double toughnessPerMelee,
		/** Efficiency gained per toughness point against magic damage. */
		double toughnessPerMagic,
		/** Multiplier applied to the layer that specialises in the incoming type. */
		double specialtyBonus,
		/** Armour pool units granted per vanilla armour point. */
		double capacityPerArmorPoint,
		/** Floor of the armour pool, so a bare player still has a (zero) pool. */
		double capacityMinimum,
		/** Half-angle of the frontal arc a dodge can trigger in, in degrees. */
		double dodgeArcDegrees) {

	public ArmorRules {
		if (armorPointsFull <= 0) {
			throw new IllegalArgumentException("armor_points_full must be positive");
		}
		if (coverageMax <= 0 || coverageMax > 1) {
			throw new IllegalArgumentException("coverage max must be in (0, 1]");
		}
		if (toughnessPerRanged < 0 || toughnessPerMelee < 0 || toughnessPerMagic < 0) {
			throw new IllegalArgumentException("toughness efficiency must not be negative");
		}
		if (specialtyBonus < 1) {
			throw new IllegalArgumentException("specialty bonus must be >= 1 (it may only help)");
		}
		if (capacityPerArmorPoint < 0 || capacityMinimum < 0) {
			throw new IllegalArgumentException("armour capacity must not be negative");
		}
		if (dodgeArcDegrees <= 0 || dodgeArcDegrees > 360) {
			throw new IllegalArgumentException("dodge arc must be in (0, 360]");
		}
	}
}
