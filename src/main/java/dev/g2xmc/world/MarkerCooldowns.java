package dev.g2xmc.world;

/**
 * Marker summon cooldown rule, kept free of Minecraft classes so it can be
 * unit-tested without bootstrapping the game registries.
 *
 * <p>Success: 20–60 minutes. Nothing summoned (no player within 24 blocks, or the
 * per-marker cap was reached): 1 minute.
 */
public final class MarkerCooldowns {
	public static final int RETRY_SECONDS = 60;
	public static final int SUCCESS_MIN_SECONDS = 1200;
	public static final int SUCCESS_SPREAD_SECONDS = 2401;

	private MarkerCooldowns() {
	}

	/**
	 * @param summoned whether at least one necromorph actually spawned
	 * @param roll     a random value in [0, {@link #SUCCESS_SPREAD_SECONDS})
	 */
	public static int nextDelaySeconds(boolean summoned, int roll) {
		if (!summoned) {
			return RETRY_SECONDS;
		}
		return SUCCESS_MIN_SECONDS + Math.floorMod(roll, SUCCESS_SPREAD_SECONDS);
	}
}
