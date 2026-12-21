package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.g2xmc.skill.CooldownClock;
import org.junit.jupiter.api.Test;

/**
 * The HUD mirrors a server cooldown that is measured in game ticks. These cases
 * pin the tick → second rounding (up, never showing "0s" while a cooldown is
 * still running) and the countdown itself, so the display cannot drift away
 * from the server's refusal message again.
 */
class CooldownClockTest {
	@Test
	void oneRemainingTickStillShowsOneSecond() {
		assertEquals(1, new CooldownClock(1).remainingSeconds(),
				"a cooldown that has not expired must never read 0s");
		assertEquals(1, CooldownClock.ofTicks(1).remainingSeconds());
	}

	@Test
	void secondsRoundUp() {
		assertEquals(1, new CooldownClock(20).remainingSeconds());
		assertEquals(2, new CooldownClock(21).remainingSeconds());
		assertEquals(2, new CooldownClock(40).remainingSeconds());
		assertEquals(20, new CooldownClock(400).remainingSeconds());
		assertEquals(8, new CooldownClock(160).remainingSeconds());
		assertEquals(6, new CooldownClock(120).remainingSeconds());
		assertEquals(10, new CooldownClock(200).remainingSeconds());
		assertEquals(900, new CooldownClock(18000).remainingSeconds());
		assertEquals(1500, new CooldownClock(30000).remainingSeconds());
	}

	@Test
	void anExpiredCooldownReadsZero() {
		CooldownClock clock = new CooldownClock(0);
		assertTrue(clock.isReady());
		assertEquals(0, clock.remainingSeconds());
	}

	@Test
	void tickingCountsDownToZeroAndStops() {
		CooldownClock clock = new CooldownClock(3);
		for (int expected = 2; expected >= 0; expected--) {
			clock = clock.tick();
			assertEquals(expected, clock.remainingTicks());
		}
		assertTrue(clock.isReady());
		assertSame(clock, clock.tick(), "an expired clock must stay at zero, not go negative");
		assertEquals(0, clock.remainingSeconds());
	}

	@Test
	void aPausedClockKeepsItsRemainingTime() {
		CooldownClock clock = new CooldownClock(400);
		// Not ticking is exactly what a paused game does: the level stops, and so
		// must the display. Nothing here may depend on elapsed wall-clock time.
		assertEquals(400, clock.remainingTicks());
		assertEquals(20, clock.remainingSeconds());
	}

	@Test
	void negativeAndOversizedTicksAreClamped() {
		assertEquals(0, new CooldownClock(-5).remainingTicks());
		assertEquals(0, CooldownClock.ofTicks(-1L).remainingTicks());
		assertEquals(Integer.MAX_VALUE, CooldownClock.ofTicks(Long.MAX_VALUE).remainingTicks());
		assertFalse(CooldownClock.ofTicks(Long.MAX_VALUE).isReady());
	}
}
