package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.combat.DamagePipeline;
import org.junit.jupiter.api.Test;

class GearCombatChannelsTest {
	private static final double EPSILON = 1e-9;

	@Test
	void aShorterPainIntervalSpeedsUpRecovery() {
		assertEquals(2.0, CombatResources.painRecoveryRate(2.0, 0.0), EPSILON);
		assertEquals(2.5, CombatResources.painRecoveryRate(2.0, -0.2), EPSILON);
		assertEquals(1.6, CombatResources.painRecoveryRate(2.0, 0.25), EPSILON);
		assertEquals(20.0, CombatResources.painRecoveryRate(2.0, -1.0), EPSILON);
	}

	@Test
	void channelIdsMatchTheDecodedAffixRows() {
		assertEquals(26, DamagePipeline.CHANNEL_SHIELD_EFFICIENCY);
		assertEquals(27, DamagePipeline.CHANNEL_ARMOR_EFFICIENCY);
		assertEquals(28, DamagePipeline.CHANNEL_FLESH_EFFICIENCY);
		assertEquals(29, DamagePipeline.CHANNEL_ENVIRONMENT_TAKEN);
		assertEquals(30, DamagePipeline.CHANNEL_BACKSTAB_TAKEN);
		assertEquals(53, DamagePipeline.CHANNEL_MELEE_DEFENSE);
		assertEquals(54, DamagePipeline.CHANNEL_GUN_DEFENSE);
		assertEquals(55, DamagePipeline.CHANNEL_MAGIC_DEFENSE);
	}

	@Test
	void efficiencyBonusesAreDecimalPercentagesAndAddTogether() {
		assertEquals(1.25, DamagePipeline.efficiencyWithBonuses(1.0, 0.25, 0.0), EPSILON);
		assertEquals(1.30, DamagePipeline.efficiencyWithBonuses(1.0, 0.0, 0.30), EPSILON);
		assertEquals(1.50, DamagePipeline.efficiencyWithBonuses(1.0, 0.20, 0.30), EPSILON);
		assertEquals(1.50, DamagePipeline.efficiencyWithBonuses(1.25, 0.20, 0.0), EPSILON,
				"shield base 1.25 with +20% must be 1.50, not 25.0");
		assertEquals(1.0, DamagePipeline.efficiencyWithBonuses(1.25, -0.20, 0.0), EPSILON);
	}

	@Test
	void efficiencyNeverDropsBelowThePipelineDivisorFloor() {
		assertEquals(0.1, DamagePipeline.efficiencyWithBonuses(1.0, -5.0, 0.0), EPSILON);
		assertEquals(0.1, DamagePipeline.efficiencyWithBonuses(1.0, -0.5, -0.5), EPSILON);
		assertEquals(1.0, DamagePipeline.efficiencyWithBonuses(1.0, Double.NaN, 0.0), EPSILON);
	}

	@Test
	void damageTakenMultiplierHandlesNegativeAndPositiveWindows() {
		assertEquals(0.75, DamagePipeline.damageTakenMultiplier(-0.25), EPSILON);
		assertEquals(1.50, DamagePipeline.damageTakenMultiplier(0.50), EPSILON);
		assertEquals(1.0, DamagePipeline.damageTakenMultiplier(0.0), EPSILON);
		assertEquals(0.0, DamagePipeline.damageTakenMultiplier(-2.0), EPSILON);
		assertEquals(1.0, DamagePipeline.damageTakenMultiplier(Double.NaN), EPSILON);
	}

	@Test
	void shieldEfficiencyBonusReducesWhatTheShieldCosts() {
		double efficiency = DamagePipeline.efficiencyWithBonuses(1.25, 0.20, 0.0);
		var control = DamagePipeline.apply(new DamagePipeline.Input(
				10.0, efficiency, true, 0.0, 1.0, true, 0.0, 0.0, 1.0, 1.0, 0.0, 10.0, false), 20.0);
		assertEquals(15.0, control.absorbedByShield(), EPSILON);
		assertEquals(10.0, control.shieldCost(), EPSILON);
		assertEquals(5.0, control.fleshDamage(), EPSILON);
		assertEquals(3.5, control.healthDamage(), EPSILON);

		var protectedResult = DamagePipeline.apply(new DamagePipeline.Input(
				10.0, efficiency, true, 0.0, 1.0, true, 0.0, 0.0, 1.0, 1.0, 0.0, 10.0, true), 20.0);
		assertEquals(15.0, protectedResult.absorbedByShield(), EPSILON);
		assertEquals(10.0, protectedResult.shieldCost(), EPSILON);
		assertEquals(0.0, protectedResult.painAdded(), EPSILON);
		assertEquals(0.0, protectedResult.healthDamage(), EPSILON);
	}

	@Test
	void shieldRechargeDelayHonoursZeroAndPositiveModifiers() {
		assertEquals(0L, CombatResources.shieldDelayTicks(0.0, -0.9, -5.0),
				"explicit zero bypasses the 0.5 second floor and every modifier");
		assertEquals(10L, CombatResources.shieldDelayTicks(null, 0.0, 0.0, 0.0));
		assertEquals(20L, CombatResources.shieldDelayTicks(null, 0.0, 0.0, 1.0));
		assertEquals(0L, CombatResources.shieldDelayTicks(0.0, 5.0, 0.0, 1.0));
		assertEquals(100L, CombatResources.shieldDelayTicks(5.0, 0.0, 0.0));
		assertEquals(80L, CombatResources.shieldDelayTicks(5.0, -0.2, 0.0));
		assertEquals(10L, CombatResources.shieldDelayTicks(5.0, -0.5, -5.0),
				"a positive delay keeps the 0.5 second floor");
	}

	@Test
	void armorEfficiencyBonusLowersPlateConsumption() {
		double efficiency = DamagePipeline.efficiencyWithBonuses(1.0, 0.50, 0.0);
		var result = DamagePipeline.apply(new DamagePipeline.Input(
				0.0, 1.0, true, 0.0, 1.0, true, 0.5, 100.0, efficiency, 1.0, 0.0, 10.0), 10.0);
		assertEquals(5.0 / 1.5, result.armourConsumed(), EPSILON);
		assertEquals(0.0, result.armourOverflow(), EPSILON);
		assertEquals(5.0, result.fleshDamage(), EPSILON);
		assertEquals(3.5, result.healthDamage(), EPSILON);
	}

	@Test
	void fleshEfficiencyBonusReducesTheBodyShare() {
		double efficiency = DamagePipeline.efficiencyWithBonuses(1.0, 0.30, 0.0);
		var result = DamagePipeline.apply(new DamagePipeline.Input(
				0.0, 1.0, true, 0.0, 1.0, true, 0.0, 0.0, 1.0, efficiency, 0.0, 10.0), 10.0);
		assertEquals(10.0 / 1.3, result.fleshDamage(), EPSILON);
		assertEquals(10.0 / 1.3 * 0.7, result.healthDamage(), 1e-9);
	}

	@Test
	void backstabTakenBonusScalesIncomingAmountOnce() {
		double normal = DamagePipeline.apply(new DamagePipeline.Input(
				0.0, 1.0, true, 0.0, 1.0, true, 0.0, 0.0, 1.0, 1.0, 0.0, 10.0), 10.0).healthDamage();
		double stabbed = DamagePipeline.apply(new DamagePipeline.Input(
				0.0, 1.0, true, 0.0, 1.0, true, 0.0, 0.0, 1.0, 1.0, 0.0, 10.0),
				10.0 * DamagePipeline.damageTakenMultiplier(0.5)).healthDamage();
		assertEquals(7.0, normal, EPSILON);
		assertEquals(10.5, stabbed, 1e-9);
	}
}
