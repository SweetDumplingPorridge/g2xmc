package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.g2xmc.world.MarkerCooldowns;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MarkerTimerTest {
	@Test
	void failedSummonAlwaysWaitsOneMinute() {
		Random random = new Random(42L);
		for (int i = 0; i < 500; i++) {
			assertEquals(60, MarkerCooldowns.nextDelaySeconds(false, random.nextInt(2401)));
		}
	}

	@Test
	void successfulSummonWaitsBetween20And60Minutes() {
		Random random = new Random(7L);
		for (int i = 0; i < 5000; i++) {
			int delay = MarkerCooldowns.nextDelaySeconds(true, random.nextInt(2401));
			assertTrue(delay >= 1200 && delay <= 3600, "delay out of range: " + delay);
		}
	}

	@Test
	void rollIsClampedNotOverflowing() {
		assertEquals(3600, MarkerCooldowns.nextDelaySeconds(true, 2400));
		assertEquals(1200, MarkerCooldowns.nextDelaySeconds(true, 0));
	}
}
