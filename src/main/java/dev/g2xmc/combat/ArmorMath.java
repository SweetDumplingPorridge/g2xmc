package dev.g2xmc.combat;

import dev.g2xmc.data.ArmorRules;

/**
 * Pure arithmetic behind {@code armor.json}: coverage and per-layer efficiency.
 *
 * <p>Kept free of entity types so the whole conversion is unit-testable without a
 * game bootstrap; {@link G2Armor} only supplies the live armour points and
 * toughness.
 *
 * <p>Efficiency is {@code 1 + toughness * toughness_per_point[type]}, multiplied
 * by the specialty bonus when the layer specialises in the incoming type. A
 * higher efficiency means the same damage costs the layer fewer points, which is
 * how "护甲擅长近战、血肉擅长法术、护盾擅长远程" is expressed without a second
 * table.
 */
public final class ArmorMath {
	private ArmorMath() {
	}

	/** The damage type each layer defends best against. */
	public static DamageKind specialty(DamageLayer layer) {
		return switch (layer) {
			case SHIELD -> DamageKind.RANGED;
			case ARMOR -> DamageKind.MELEE;
			case FLESH -> DamageKind.MAGIC;
		};
	}

	/**
	 * Fraction of a hit the armour plate is asked to absorb.
	 *
	 * <p>Linear in vanilla armour points: 0 points -> 0, 7 (leather) -> 0.35,
	 * 20 (netherite) -> 1.0, then capped by {@code coverage.max}.
	 */
	public static double coverage(ArmorRules rules, double armorPoints) {
		if (rules.armorPointsFull() <= 0) {
			return 0.0;
		}
		double ratio = armorPoints / rules.armorPointsFull();
		double clamped = Math.max(0.0, Math.min(1.0, ratio));
		return clamped * Math.max(0.0, Math.min(1.0, rules.coverageMax()));
	}

	private static double toughnessPerPoint(ArmorRules rules, DamageKind kind) {
		return switch (kind) {
			case RANGED -> rules.toughnessPerRanged();
			case MELEE -> rules.toughnessPerMelee();
			case MAGIC -> rules.toughnessPerMagic();
		};
	}

	/**
	 * Defence efficiency of a layer against a damage type; always {@code >= 0.1}
	 * so the divisor can never be zero.
	 *
	 * @param toughness vanilla armour toughness, only meaningful for {@link DamageLayer#ARMOR}
	 */
	public static double efficiency(ArmorRules rules, DamageLayer layer, DamageKind kind, double toughness) {
		double base = 1.0;
		if (layer == DamageLayer.ARMOR) {
			base += Math.max(0.0, toughness) * toughnessPerPoint(rules, kind);
		}
		if (specialty(layer) == kind) {
			base *= rules.specialtyBonus();
		}
		return Math.max(0.1, base);
	}
}
