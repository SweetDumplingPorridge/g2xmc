package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.g2xmc.combat.ArmorMath;
import dev.g2xmc.combat.CriticalHit;
import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.combat.DamageLayer;
import dev.g2xmc.combat.DamagePipeline;
import dev.g2xmc.data.ArmorRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The B4 damage order and the armour conversion, as pure arithmetic.
 *
 * <p>{@link DamagePipeline#apply} takes a snapshot ({@code Input}) instead of a
 * player, which is what lets the ordering be asserted exactly: shield before
 * dodge, dodge before the split, plate before flesh, pain last. The anchored
 * numbers (leather 0.35 / 1.0, netherite 1.0 / 1.6) come from the plan the owner
 * accepted (v5 §3.4, v6 §3).
 */
class CombatLayerTest {
	/** The shipped defaults, so a data change shows up here as well. */
	private static final ArmorRules RULES = new ArmorRules(
			20.0, 1.0, 0.05, 0.06, 0.04, 1.25, 4.0, 0.0, 180.0);

	private static final double EPSILON = 1e-9;

	// ---- coverage and efficiency ----

	@Test
	void coverageMatchesTheOwnerAnchors() {
		assertEquals(0.0, ArmorMath.coverage(RULES, 0.0), EPSILON);
		assertEquals(0.35, ArmorMath.coverage(RULES, 7.0), EPSILON, "leather must be 0.35");
		assertEquals(0.5, ArmorMath.coverage(RULES, 10.0), EPSILON);
		assertEquals(1.0, ArmorMath.coverage(RULES, 20.0), EPSILON, "netherite must be 1.0");
		assertEquals(1.0, ArmorMath.coverage(RULES, 40.0), EPSILON, "coverage must be capped");
		assertEquals(0.0, ArmorMath.coverage(RULES, -5.0), EPSILON, "negative armour must floor at 0");
	}

	@Test
	void armourEfficiencyMatchesTheAnchors() {
		// Leather: no toughness, so the plate is bare unless the type is its specialty.
		assertEquals(1.0, ArmorMath.efficiency(RULES, DamageLayer.ARMOR, DamageKind.RANGED, 0.0), EPSILON);
		assertEquals(1.25, ArmorMath.efficiency(RULES, DamageLayer.ARMOR, DamageKind.MELEE, 0.0), EPSILON);

		// Netherite: 12 toughness.
		assertEquals(1.6, ArmorMath.efficiency(RULES, DamageLayer.ARMOR, DamageKind.RANGED, 12.0), EPSILON,
				"netherite ranged efficiency must be 1.6");
		assertEquals(1.72 * 1.25,
				ArmorMath.efficiency(RULES, DamageLayer.ARMOR, DamageKind.MELEE, 12.0), 1e-9,
				"melee is the armour specialty, so it multiplies on top of the toughness term");
		assertEquals(1.48, ArmorMath.efficiency(RULES, DamageLayer.ARMOR, DamageKind.MAGIC, 12.0), EPSILON);
	}

	@Test
	void eachKindHasItsOwnSpecialistLayer() {
		// Shield is strongest against ranged, flesh against magic, plate against melee.
		assertEquals(1.25, ArmorMath.efficiency(RULES, DamageLayer.SHIELD, DamageKind.RANGED, 0.0), EPSILON);
		assertEquals(1.0, ArmorMath.efficiency(RULES, DamageLayer.SHIELD, DamageKind.MELEE, 0.0), EPSILON);
		assertEquals(1.25, ArmorMath.efficiency(RULES, DamageLayer.FLESH, DamageKind.MAGIC, 0.0), EPSILON);
		assertEquals(1.0, ArmorMath.efficiency(RULES, DamageLayer.FLESH, DamageKind.RANGED, 0.0), EPSILON);
	}

	// ---- pipeline order ----

	private static DamagePipeline.Input input(double shield, double shieldEff, boolean shieldArc,
			double dodgeChance, double dodgeRoll, boolean dodgeArc, double coverage, double capacity,
			double armourEff, double fleshEff, double pain, double painMax) {
		return new DamagePipeline.Input(shield, shieldEff, shieldArc, dodgeChance, dodgeRoll, dodgeArc,
				coverage, capacity, armourEff, fleshEff, pain, painMax);
	}

	private static DamagePipeline.Input plain() {
		return input(0, 1.0, true, 0.0, 1.0, true, 0.0, 0.0, 1.0, 1.0, 0.0, 10.0);
	}

	@Test
	void shieldIsTakenBeforeDodgeEvenWhenTheDodgeWouldSucceed() {
		// A full shield absorb must not consume the dodge: the ordering is
		// shield -> dodge, and nothing left means nothing to dodge.
		var result = DamagePipeline.apply(
				input(10, 1.0, true, 1.0, 0.0, true, 0, 0, 1.0, 1.0, 0, 10), 6.0);
		assertEquals(6.0, result.absorbedByShield(), EPSILON);
		assertFalse(result.dodged(), "a hit the shield ate must not report a dodge");
		assertEquals(0.0, result.healthDamage(), EPSILON);
	}

	/** A shield is directional: a hit from outside the frontal cone goes past it. */
	@Test
	void shieldOnlyCatchesHitsInsideItsCone() {
		var behind = DamagePipeline.apply(
				input(10, 1.0, false, 0.0, 1.0, true, 0, 0, 1.0, 1.0, 0, 10), 6.0);
		assertEquals(0.0, behind.absorbedByShield(), EPSILON,
				"a hit from outside the shield arc must not be absorbed");
		assertEquals(0.0, behind.shieldCost(), EPSILON, "the shield pool must stay untouched");
		assertTrue(behind.healthDamage() > 0.0, "the hit must land on the body");
	}

	@Test
	void dodgeCancelsWhatGotPastTheShield() {
		var result = DamagePipeline.apply(
				input(0, 1.0, true, 1.0, 0.0, true, 0.5, 100, 1.0, 1.0, 0, 10), 10.0);
		assertTrue(result.dodged());
		assertEquals(0.0, result.healthDamage(), EPSILON);
		assertEquals(0.0, result.armourConsumed(), EPSILON, "a dodged hit must not spend the plate");
		assertEquals(0.0, result.painAdded(), EPSILON, "a dodged hit must not add pain");
	}

	@Test
	void dodgeNeedsTheFrontalArc() {
		var result = DamagePipeline.apply(
				input(0, 1.0, true, 1.0, 0.0, false, 0, 0, 1.0, 1.0, 0, 10), 10.0);
		assertFalse(result.dodged(), "an attack from behind must not be dodged");
		assertEquals(10.0, result.healthDamage(), EPSILON);
	}

	@Test
	void shieldEfficiencyStretchesTheAbsorbedDamage() {
		// Control: break protection is off, so the overflow keeps flowing.
		var control = DamagePipeline.apply(
				input(10, 1.25, true, 0.0, 1.0, true, 0, 0, 1.0, 1.0, 0, 10, false), 20.0);
		assertEquals(12.5, control.absorbedByShield(), EPSILON);
		assertEquals(10.0, control.shieldCost(), EPSILON);
		assertEquals(7.5, control.healthDamage(), 1e-9);

		// Same hit with break protection on: the shield empties and the overflow is waived.
		var protectedResult = DamagePipeline.apply(
				input(10, 1.25, true, 0.0, 1.0, true, 0, 0, 1.0, 1.0, 0, 10, true), 20.0);
		assertEquals(12.5, protectedResult.absorbedByShield(), EPSILON);
		assertEquals(10.0, protectedResult.shieldCost(), EPSILON);
		assertEquals(0.0, protectedResult.armourConsumed(), EPSILON);
		assertEquals(0.0, protectedResult.fleshDamage(), EPSILON);
		assertEquals(0.0, protectedResult.painAdded(), EPSILON);
		assertEquals(0.0, protectedResult.healthDamage(), EPSILON);
	}

	@Test
	void coverageSplitsAndThePlatePaysItsShare() {
		var result = DamagePipeline.apply(
				input(0, 1.0, true, 0.0, 1.0, true, 0.5, 100, 1.0, 1.0, 0, 10), 10.0);
		assertEquals(5.0, result.armourConsumed(), EPSILON, "half the hit belongs to the plate");
		assertEquals(0.0, result.armourOverflow(), EPSILON);
		assertEquals(5.0, result.fleshDamage(), EPSILON);
		assertEquals(1.5, result.painAdded(), EPSILON);
		assertEquals(5.0, result.healthDamage(), EPSILON);
	}

	@Test
	void plateEfficiencyReducesWhatItCosts() {
		// Same split, but a plate that is twice as efficient spends only half.
		var result = DamagePipeline.apply(
				input(0, 1.0, true, 0.0, 1.0, true, 0.5, 100, 2.0, 1.0, 0, 10), 10.0);
		assertEquals(2.5, result.armourConsumed(), EPSILON);
		assertEquals(5.0, result.fleshDamage(), EPSILON);
		assertEquals(5.0, result.healthDamage(), 1e-9, "pain buildup must not reduce damage");
	}

	@Test
	void anEmptyPlateOverflowsToTheBody() {
		// coverage 0.5, only 2 units left: the uncovered 3 raw damage moves to flesh.
		var result = DamagePipeline.apply(
				input(0, 1.0, true, 0.0, 1.0, true, 0.5, 2, 1.0, 1.0, 0, 10), 10.0);
		assertEquals(2.0, result.armourConsumed(), EPSILON);
		assertEquals(3.0, result.armourOverflow(), EPSILON);
		assertEquals(8.0, result.fleshDamage(), EPSILON);
		assertEquals(8.0, result.healthDamage(), 1e-9);
	}

	@Test
	void fleshEfficiencyReducesTheBodyShare() {
		var result = DamagePipeline.apply(
				input(0, 1.0, true, 0.0, 1.0, true, 0, 0, 1.0, 1.25, 0, 10), 10.0);
		assertEquals(8.0, result.fleshDamage(), EPSILON, "magic is the flesh specialty");
		assertEquals(8.0, result.healthDamage(), 1e-9);
	}

	@Test
	void painIsCappedByTheFreeRoomInTheBar() {
		var result = DamagePipeline.apply(
				input(0, 1.0, true, 0.0, 1.0, true, 0, 0, 1.0, 1.0, 9.9, 10.0), 5.0);
		assertEquals(0.1, result.painAdded(), EPSILON);
		assertEquals(5.0, result.healthDamage(), 1e-9);
	}

	@Test
	void zeroDamageDoesNothing() {
		var result = DamagePipeline.apply(plain(), 0.0);
		assertEquals(0.0, result.healthDamage(), EPSILON);
		assertEquals(0.0, result.absorbedByShield(), EPSILON);
		assertFalse(result.dodged());
	}

	// ---- crit and backstab ----
	@Test
	void rearArcBoundaryAndDisabledArc() {
		assertEquals(120, CriticalHit.mobRearArc(0), EPSILON);
		assertEquals(180, CriticalHit.mobRearArc(1), EPSILON);
		assertEquals(210, CriticalHit.mobRearArc(2), EPSILON);
		assertEquals(210, CriticalHit.mobRearArc(9), EPSILON);
		assertFalse(CriticalHit.isBehind(119.99, 120));
		assertTrue(CriticalHit.isBehind(120, 120));
		assertFalse(CriticalHit.isBehind(89.99, 180));
		assertTrue(CriticalHit.isBehind(90, 180));
		assertFalse(CriticalHit.isBehind(74.99, 210));
		assertTrue(CriticalHit.isBehind(75, 210));
		assertFalse(CriticalHit.isBehind(180, 0));
		assertEquals(23.85, 10 * CriticalHit.multiplier(true, true, 0.09), EPSILON);
	}


	@Test
	void backstabOnlyAppliesBehindTheTarget() {
		assertFalse(CriticalHit.isBehind(149.0, 60.0), "149 degrees is still inside the 150 boundary");
		assertTrue(CriticalHit.isBehind(150.0, 60.0));
		assertTrue(CriticalHit.isBehind(180.0, 60.0));
		assertEquals(1.0, CriticalHit.backstabMultiplier(0.0), EPSILON);
		assertEquals(1.5, CriticalHit.backstabMultiplier(180.0), EPSILON);
	}

	@Test
	void critAndBackstabMultiply() {
		assertEquals(1.0, CriticalHit.multiplier(false, false, 0.25), EPSILON);
		assertEquals(1.5, CriticalHit.multiplier(false, true, 0.25), EPSILON);
		assertEquals(1.75, CriticalHit.multiplier(true, false, 0.25), EPSILON);
		assertEquals(2.25, CriticalHit.multiplier(true, true, 0.0), EPSILON,
				"a backstab crit must be 1.5 x 1.5");
	}

	/**
	 * The weak-point band, exercised through the real predicate instead of
	 * comparing the constant with itself — the old assertion would still pass if the
	 * band logic were deleted entirely.
	 */
	@Test
	void weakPointUsesTheTopBandOfTheHitbox() {
		AABB box = new AABB(0.0, 0.0, 0.0, 1.0, 2.0, 1.0);
		assertEquals(0.0, CriticalHit.heightFraction(box, new Vec3(0.5, 0.0, 0.5)), EPSILON);
		assertEquals(0.5, CriticalHit.heightFraction(box, new Vec3(0.5, 1.0, 0.5)), EPSILON);
		assertEquals(0.74, CriticalHit.heightFraction(box, new Vec3(0.5, 1.48, 0.5)), 1e-9);

		assertFalse(CriticalHit.isWeakPoint(box, new Vec3(0.5, 1.48, 0.5)),
				"0.74 of the hitbox is below the weak-point band");
		assertTrue(CriticalHit.isWeakPoint(box, new Vec3(0.5, 1.5, 0.5)),
				"0.75 is exactly the boundary and must count");
		assertTrue(CriticalHit.isWeakPoint(box, new Vec3(0.5, 2.0, 0.5)));
	}

	/** A degenerate (zero-height) hitbox must not divide by zero or report a crit. */
	@Test
	void weakPointHandlesAFlatHitbox() {
		AABB flat = new AABB(0.0, 0.0, 0.0, 1.0, 0.0, 1.0);
		assertEquals(0.0, CriticalHit.heightFraction(flat, new Vec3(0.5, 0.0, 0.5)), EPSILON);
		assertFalse(CriticalHit.isWeakPoint(flat, new Vec3(0.5, 0.0, 0.5)));
	}

	private static DamagePipeline.Input input(double shield, double shieldEff, boolean shieldArc,
			double dodgeChance, double dodgeRoll, boolean dodgeArc, double coverage, double capacity,
			double armourEff, double fleshEff, double pain, double painMax, boolean breakProtection) {
		return new DamagePipeline.Input(shield, shieldEff, shieldArc, dodgeChance, dodgeRoll, dodgeArc,
				coverage, capacity, armourEff, fleshEff, pain, painMax, breakProtection);
	}

	@Test
	void breakProtectionOnlyWaivesOverflowWhenTheLastPositiveShieldIsSpent() {
		var exact = DamagePipeline.apply(
				input(10, 1.25, true, 0, 1, true, 0, 0, 1, 1, 0, 10, true), 12.5);
		assertEquals(12.5, exact.absorbedByShield(), EPSILON);
		assertEquals(10.0, exact.shieldCost(), EPSILON);
		assertEquals(0.0, exact.healthDamage(), EPSILON);

		var tiny = DamagePipeline.apply(
				input(0.001, 1.25, true, 0, 1, true, 0, 0, 1, 1, 0, 10, true), 5.0);
		assertEquals(0.00125, tiny.absorbedByShield(), EPSILON);
		assertEquals(0.001, tiny.shieldCost(), EPSILON);
		assertEquals(0.0, tiny.painAdded(), EPSILON);
		assertEquals(0.0, tiny.healthDamage(), EPSILON);

		var empty = DamagePipeline.apply(
				input(0, 1.25, true, 0, 1, true, 0, 0, 1, 1, 0, 10, true),
				5.0, 0.0, false, 0.0);
		assertEquals(0.0, empty.absorbedByShield(), EPSILON);
		assertEquals(0.0, empty.shieldCost(), EPSILON);
		assertEquals(5.0, empty.healthDamage(), EPSILON,
				"an empty shield has no generic break protection");
	}

	@Test
	void breakProtectionIgnoresHitsOutsideTheFrontalArc() {
		var outside = DamagePipeline.apply(
				input(10, 1.0, false, 0, 1, true, 0, 0, 1, 1, 0, 10, true),
				20.0, 0.0, false, 0.0);
		assertEquals(0.0, outside.absorbedByShield(), EPSILON);
		assertEquals(0.0, outside.shieldCost(), EPSILON);
		assertEquals(20.0, outside.healthDamage(), EPSILON);
	}

	@Test
	void actionProtectionWaivesWhatIsLeftAfterTheShieldBeforeDodge() {
		var shielded = DamagePipeline.apply(
				input(5, 1.0, true, 1.0, 0.0, true, 0, 0, 1, 1, 0, 10, false),
				20.0, 0.0, false, 0.3, true);
		assertEquals(5.0, shielded.absorbedByShield(), EPSILON);
		assertEquals(5.0, shielded.shieldCost(), EPSILON);
		assertFalse(shielded.dodged(), "the action window replaces the dodge, it does not roll it");
		assertEquals(0.0, shielded.painAdded(), EPSILON);
		assertEquals(0.0, shielded.healthDamage(), EPSILON);

		var noShield = DamagePipeline.apply(
				input(0, 1.0, true, 1.0, 0.0, true, 0, 0, 1, 1, 0, 10, false),
				20.0, 0.0, false, 0.3, true);
		assertEquals(0.0, noShield.healthDamage(), EPSILON);
		assertFalse(noShield.dodged(), "action protection is checked before the dodge roll");
	}
}
