package dev.g2xmc.world;

import dev.g2xmc.config.ServerConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HordePressureTest {
	private static final ServerConfig.Noise DEFAULT = ServerConfig.Noise.DEFAULTS;

	@Test
	void nightAndMarkersLowerTheThresholdButBriefQuietBurstsCanDissipate() {
		double day = HordePressure.threshold(DEFAULT, false, 0);
		double night = HordePressure.threshold(DEFAULT, true, 0);
		assertTrue(night < day);
		for (int tier = 1; tier <= 3; tier++) {
			assertTrue(HordePressure.threshold(DEFAULT, false, tier) < day);
			assertTrue(HordePressure.threshold(DEFAULT, true, tier) < night);
			day = HordePressure.threshold(DEFAULT, false, tier);
			night = HordePressure.threshold(DEFAULT, true, tier);
		}
		HordePressure p = new HordePressure();
		for (int i = 0; i < 12; i++) assertFalse(p.add(i * 100L, 1, 5));
		for (int i = 0; i < 3; i++) assertFalse(p.add(1100, 1, 5));
		assertTrue(p.add(1100, 1, 5));
	}

	@Test
	void aHordeResetsTheAreaAndSustainedFireCannotBankTheNextWave() {
		HordePressure p = new HordePressure();
		assertTrue(p.add(40, 12, 5));
		p.trigger(40, 900);
		assertEquals(0, p.total());
		assertFalse(p.add(40, 1, 5));
		assertEquals(.1, p.total(), 1e-6);
		for (int i = 41; i < 940; i++) assertFalse(p.add(i, 8, 5));
		assertTrue(p.total() <= 1.25);
		assertFalse(p.add(940, 1, 5));
		assertTrue(p.add(941, 4, 5));
	}

	@Test
	void boundariesCanBeTunedButMalformedValuesAreRejected() {
		var n = ServerConfig.parse("""
				{"noise":{"hordeThreshold":12,"hordeCooldownTicks":800,"hordeCap":24}}
				""").noise();
		assertEquals(12, HordePressure.threshold(n, false, 0));
		assertEquals(800, n.hordeCooldownTicks());
		assertEquals(24, n.hordeCap());
		var bounded = ServerConfig.parse("""
				{"noise":{"hordeThreshold":0,"hordeCooldownTicks":-1,"hordeCap":99999}}
				""").noise();
		assertEquals(1, bounded.hordeThreshold());
		assertEquals(200, bounded.hordeCooldownTicks());
		assertEquals(36, bounded.hordeCap());
		assertEquals(DEFAULT, ServerConfig.parse("""
				{"noise":{"hordeThreshold":false,"hordeCooldownTicks":1.5,"hordeCap":"bad"}}
				""").noise());
	}
}
