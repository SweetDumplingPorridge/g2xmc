package dev.g2xmc.world;

/**
 * Marker summon countdown, stored in seconds but advanced by game ticks.
 *
 * <p>A block entity ticks 20 times per second, so a counter that means seconds
 * must only advance once every {@link #TICKS_PER_SECOND} ticks. The previous
 * implementation decremented the second counter on every tick, which made the
 * designed 20–60 minute interval fire after 60–180 real seconds (20x too fast)
 * and the 1 minute retry after 3 seconds. Counting here keeps the stored unit
 * in seconds — matching the design doc and the {@code summon_timer} NBT key —
 * so existing saves need no migration.
 *
 * <p>Expiry is reported exactly once per {@link #reset(int)} so a caller that
 * forgets to restart the clock cannot fire every second.
 *
 * <p>Kept free of Minecraft classes so the arithmetic is unit-testable; the
 * block entity is covered by a GameTest that drives the real {@code tick()}.
 */
public final class SummonClock {
	/** Game ticks in one second (vanilla target rate). */
	public static final int TICKS_PER_SECOND = 20;

	private int seconds;
	private int ticksUntilNextSecond;
	private boolean expired;

	public SummonClock(int seconds) {
		reset(seconds);
	}

	/** Restarts the countdown; the first second elapses after a full 20 ticks. */
	public void reset(int seconds) {
		this.seconds = Math.max(0, seconds);
		this.ticksUntilNextSecond = TICKS_PER_SECOND;
		this.expired = false;
	}

	/**
	 * Advances the clock by one game tick.
	 *
	 * @return {@code true} only on the tick the countdown hits zero
	 */
	public boolean tick() {
		if (--this.ticksUntilNextSecond > 0) {
			return false;
		}
		this.ticksUntilNextSecond = TICKS_PER_SECOND;
		if (this.seconds > 0) {
			this.seconds--;
		}
		if (this.seconds == 0 && !this.expired) {
			this.expired = true;
			return true;
		}
		return false;
	}

	public int ticksUntilNextSecond() { return ticksUntilNextSecond; }

	public void restore(int remainingSeconds, int subsecond) {
		reset(remainingSeconds);
		ticksUntilNextSecond = Math.clamp(subsecond, 1, TICKS_PER_SECOND);
	}

	public int seconds() {
		return this.seconds;
	}
}
