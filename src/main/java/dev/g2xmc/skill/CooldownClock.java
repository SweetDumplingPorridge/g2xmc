package dev.g2xmc.skill;

/**
 * Remaining cooldown of one skill, counted in game ticks.
 *
 * <p>The server measures a cooldown against {@code Level#getGameTime()}, which
 * only advances while the level ticks. Anything that mirrors a cooldown on the
 * client has to use the same clock: a wall-clock countdown keeps running while
 * the game is paused (singleplayer stops ticking the integrated server and the
 * client level), and it also jumps when the operating system clock is adjusted.
 * Both cases end with the HUD showing a green "ready" line while the server
 * still answers "冷却中".
 *
 * <p>Seconds are rounded <em>up</em>, so a cooldown that has not expired never
 * displays {@code 0s}. This is the same rounding the server uses in its refusal
 * message, which keeps the HUD and the chat line in agreement.
 *
 * <p>Immutable and free of Minecraft classes so the arithmetic is unit-testable.
 */
public record CooldownClock(int remainingTicks) {
	/** Game ticks in one second (vanilla target rate). */
	public static final int TICKS_PER_SECOND = 20;

	public CooldownClock {
		remainingTicks = Math.max(0, remainingTicks);
	}

	/** Builds a clock from a tick count that may exceed {@code int} range. */
	public static CooldownClock ofTicks(long ticks) {
		return new CooldownClock((int) Math.min(Integer.MAX_VALUE, Math.max(0L, ticks)));
	}

	/** Advances the cooldown by one game tick; an expired clock stays at zero. */
	public CooldownClock tick() {
		return this.remainingTicks == 0 ? this : new CooldownClock(this.remainingTicks - 1);
	}

	public boolean isReady() {
		return this.remainingTicks == 0;
	}

	/** Whole seconds left, rounded up; {@code 0} once the cooldown has expired. */
	public int remainingSeconds() {
		return (this.remainingTicks + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND;
	}
}
