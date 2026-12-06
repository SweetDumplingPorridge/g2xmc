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
		/** Combat actions: fire, reload, aim, swap, select. */
		COMBAT,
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
	 * <p>Combat is the loosest because held-fire legitimately sends one action per
	 * shot and a fast gun fires roughly every 2 ticks — 12 leaves headroom for a
	 * burst without letting a client flood. The others are one-click-at-a-time
	 * actions and get 4.
	 */
	private static final Map<Channel, Integer> PER_WINDOW = Map.of(
			Channel.SKILL, 4,
			Channel.COMBAT, 12,
			Channel.DODGE, 4,
			Channel.TALENT, 4);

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
		int limit = PER_WINDOW.getOrDefault(channel, 4);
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
