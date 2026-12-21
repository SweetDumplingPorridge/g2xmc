package dev.g2xmc.equipment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.g2xmc.noise.NoiseKind;
import org.junit.jupiter.api.Test;

final class GearAwarenessTest {
	@Test
	void negativeNoiseAndPositiveConcealmentLowerFactors() {
		assertEquals(0.94, GearAwareness.noiseFactor(-0.06), 1.0e-12);
		assertEquals(0.94, GearAwareness.visionFactor(0.06), 1.0e-12);
	}

	@Test
	void wrongDirectionCannotAmplify() {
		assertEquals(1.0, GearAwareness.noiseFactor(0.0), 1.0e-12);
		assertEquals(1.0, GearAwareness.noiseFactor(0.25), 1.0e-12);
		assertEquals(1.0, GearAwareness.visionFactor(-0.25), 1.0e-12);
	}

	@Test
	void factorsNeverReachZeroOrAmplifyBeyondBaseline() {
		assertEquals(GearAwareness.MIN_FACTOR, GearAwareness.noiseFactor(-0.99), 1.0e-12);
		assertEquals(GearAwareness.MIN_FACTOR, GearAwareness.visionFactor(2.0), 1.0e-12);
		assertEquals(GearAwareness.MAX_FACTOR, GearAwareness.noiseFactor(1.0), 1.0e-12);
		assertEquals(1.0, GearAwareness.noiseFactor(Double.NaN), 1.0e-12);
	}

	@Test
	void hurtKeepsTheOriginalAttachmentMultiplier() {
		assertEquals(0.37, GearAwareness.noiseMultiplier(null, NoiseKind.HURT, 0.37), 0.0);
	}
}
