package dev.g2xmc.net;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player, per-channel budgets for client-to-server requests.
 *
 * <p>Security audit SEC-03: the four C2S packets (skill cast, combat action,
 * dodge, talent spend) had no application-level quota. Game cooldowns are not a
 * quota — a rejected request still costs a decode, a server-thread hop, a profile
 * lookup and a response, so a client that spams them makes the server do work
 * even when every request is refused.
 *
 * <p>The budget is deliberately coarse: one token per {@link #WINDOW_TICKS} per
 * channel, refilled lazily on use so nothing ticks per player. The channels are
 * separate because spamming dodge should not starve an occasional skill cast.
 *
 * <p>State is session-scoped and cleared on disconnect (see
 * {@code ServerState#reset}), so a reconnecting client starts with a clean
 * budget rather than inheriting a penalty.
 */
public final class RequestBudget {
	/** Channel ids. Kept as an enum so a typo cannot silently create a new bucket. */
	public enum Channel {
		/** Casting a skill by slot. */
		SKILL,
		/**
		 * The fire intent.
		 *
		 * <p>Separate from {@link #CONTROL} (review of SEC-03): an automatic weapon
		 * sends one fire per client tick while the key is held -- 20 per second -- so
		 * sharing a bucket with reload/aim/swap would drop shots and, worse, starve
		 * the control actions behind the fire stream.
		 */
		FIRE,
		/** Reload, aim toggle, weapon swap, slot select, melee. */
		CONTROL,
		/** Roll / slide. */
		DODGE,
		/** Talent point spend. */
		TALENT
	}

	/**
	 * Refill window in ticks (1 s). A human clicking a hotbar or holding fire sends
	 * well under this many packets per second per channel; a scripted client does
	 * not.
	 */
	public static final int WINDOW_TICKS = 20;

	/**
	 * Requests allowed per window per channel.
	 *
	 * <p>FIRE is the loosest by a wide margin: an automatic weapon legitimately
	 * sends 20 per second (one per client tick), so the budget must sit above that
	 * or normal held fire is throttled. The server's {@code FireRateGate} decides
	 * the real cadence; this budget only bounds the packet rate. CONTROL gets 8 --
	 * a player cannot click reload, aim, swap and select more than a few times a
	 * second. SKILL/DODGE/TALENT are one-click actions and get 4.
	 */
	private static final Map<Channel, Integer> PER_WINDOW = Map.of(
			Channel.FIRE, 24,
			Channel.CONTROL, 8,
			Channel.SKILL, 4,
			Channel.DODGE, 4,
			Channel.TALENT, 4);

	/** Every channel must have an explicit entry in {@link #PER_WINDOW}. */
	public static int limitFor(Channel channel) {
		Integer limit = PER_WINDOW.get(channel);
		if (limit == null) {
			// Fail loudly instead of falling back to a "reasonable" number: a new
			// Channel that nobody configured would otherwise silently inherit 4 and
			// be indistinguishable from an intended limit (review NOTE-4).
			throw new IllegalStateException("no request budget configured for channel " + channel);
		}
		return limit;
	}

	/** The configured channels, so a test can prove the table is complete. */
	public static java.util.Set<Channel> configuredChannels() {
		return PER_WINDOW.keySet();
	}

	private record Bucket(long windowStart, int used) {
	}

	private static final Map<UUID, Map<Channel, Bucket>> BUCKETS = new HashMap<>();

	private RequestBudget() {
	}

	/**
	 * Consumes one token, keyed by player id.
	 *
	 * @return {@code true} when the request may proceed, {@code false} when it must
	 *         be dropped silently
	 */
	public static boolean tryConsume(UUID id, long gameTime, Channel channel) {
		Map<Channel, Bucket> perChannel = BUCKETS.computeIfAbsent(id, key -> new HashMap<>());
		int limit = limitFor(channel);
		Bucket bucket = perChannel.get(channel);
		if (bucket == null || gameTime - bucket.windowStart() >= WINDOW_TICKS
				|| gameTime < bucket.windowStart()) {
			// New window. The `gameTime < windowStart` case covers a level clock that
			// went backwards (new world / world load); treat it as a fresh window
			// rather than locking the player out.
			perChannel.put(channel, new Bucket(gameTime, 1));
			return true;
		}
		if (bucket.used() >= limit) {
			return false;
		}
		perChannel.put(channel, new Bucket(bucket.windowStart(), bucket.used() + 1));
		return true;
	}

	/** Drops a player's budgets (disconnect, respawn). */
	public static int clear(UUID id) {
		return BUCKETS.remove(id) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = BUCKETS.size();
		BUCKETS.clear();
		return dropped;
	}
}
