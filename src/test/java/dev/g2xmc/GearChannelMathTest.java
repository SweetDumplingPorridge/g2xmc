// src/test/java/dev/g2xmc/GearChannelMathTest.java
package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import dev.g2xmc.equipment.GearChannelMath;

class GearChannelMathTest {
	private static final double EPS = 1e-9;

	@Test
	void healthChannelIsFractionalMaxHealthMultiplier() {
		assertEquals(1.25, GearChannelMath.healthMultiplier(0.25), EPS);
		assertEquals(0.0, GearChannelMath.healthMultiplier(-1.5), 0.0);
	}

	@Test
	void healingChannelScalesIncomingHealingWithoutDividingBy100() {
		assertEquals(10.0, GearChannelMath.incomingHealing(8.0, 0.25), EPS);
		assertEquals(1.5, GearChannelMath.incomingHealing(2.0, -0.25), EPS);
		assertEquals(0.0, GearChannelMath.incomingHealing(8.0, -1.0), 0.0);
		assertEquals(0.0, GearChannelMath.incomingHealing(-8.0, 0.25), 0.0);
	}

	@Test
	void bandageCooldownAddsSignedSecondsInTicks() {
		assertEquals(96, GearChannelMath.bandageCooldownTicks(100, -0.2));
		assertEquals(104, GearChannelMath.bandageCooldownTicks(100, 0.2));
		assertEquals(0, GearChannelMath.bandageCooldownTicks(20, -5.0));
	}

	@Test
	void rollInvulnerabilityAddsSecondsInTicks() {
		assertEquals(12, GearChannelMath.rollInvulnerableTicks(8, 0.2));
		assertEquals(8, GearChannelMath.rollInvulnerableTicks(8, 0.0));
		assertEquals(0, GearChannelMath.rollInvulnerableTicks(2, -1.0));
	}

	@Test
	void ultimateCooldownIsScaledBySignedFractionAndKeepsOneTickFloor() {
		assertEquals(150, GearChannelMath.ultimateCooldownTicks(200, -0.25));
		assertEquals(250, GearChannelMath.ultimateCooldownTicks(200, 0.25));
		assertEquals(1, GearChannelMath.ultimateCooldownTicks(20, -5.0));
		assertEquals(0, GearChannelMath.ultimateCooldownTicks(0, -0.25));
	}
}
