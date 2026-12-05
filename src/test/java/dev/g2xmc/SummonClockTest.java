package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.g2xmc.world.SummonClock;
import org.junit.jupiter.api.Test;

/**
 * The marker timer is expressed in seconds while block entities tick 20 times
 * per second. These cases pin the conversion so the documented 20–60 minute
 * interval cannot silently collapse back into a per-tick countdown.
 */
class SummonClockTest {
	@Test
	void fortyTicksElapsedIsTwoSeconds() {
		SummonClock clock = new SummonClock(1200);
		for (int i = 0; i < 19; i++) {
			assertFalse(clock.tick());
		}
		assertEquals(1200, clock.seconds(), "a partial second must not consume one");
		clock.tick();
		assertEquals(1199, clock.seconds(), "20 ticks should be one second");
		for (int i = 0; i < 20; i++) {
			clock.tick();
		}
		assertEquals(1198, clock.seconds());
	}

	@Test
	void oneMinuteRetryTakesTwelveHundredTicks() {
		SummonClock clock = new SummonClock(60);
		for (int i = 0; i < 1199; i++) {
			assertFalse(clock.tick(), "expired before its 1200th tick");
		}
		assertEquals(1, clock.seconds());
		assertTrue(clock.tick(), "1200 ticks is one minute");
		assertEquals(0, clock.seconds());
	}

	@Test
	void twentyMinutesTakeTwentyFourThousandTicks() {
		SummonClock clock = new SummonClock(1200);
		int fired = 0;
		for (int tick = 1; tick <= 24_000; tick++) {
			if (clock.tick()) {
				fired++;
				assertEquals(24_000, tick, "a 20 minute timer fired at tick " + tick);
			}
		}
		assertEquals(1, fired);
	}

	@Test
	void expiryIsReportedOnceUntilReset() {
		SummonClock clock = new SummonClock(1);
		for (int i = 0; i < 20; i++) {
			clock.tick();
		}
		for (int i = 0; i < 60; i++) {
			assertFalse(clock.tick(), "an expired clock must not keep firing every second");
		}
	}

	@Test
	void resetDropsThePartialSecond() {
		SummonClock clock = new SummonClock(100);
		for (int i = 0; i < 7; i++) {
			clock.tick();
		}
		clock.reset(30);
		for (int i = 0; i < 19; i++) {
			assertFalse(clock.tick());
		}
		assertEquals(30, clock.seconds(), "reset must start a fresh second, not reuse 13 leftover ticks");
		clock.tick();
		assertEquals(29, clock.seconds());
	}
}
