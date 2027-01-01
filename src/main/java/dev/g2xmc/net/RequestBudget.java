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
 * <h2>What this bounds, and what it does not</h2>
 *
 * <p>This is an application-level budget, applied inside a handler that has
 * already been decoded and dispatched. It bounds the <em>business</em> work a
 * client can make the server do: profile lookups, catalogue queries, damage
 * resolution, response packets.
 *
 * <p>It is <b>not</b> a connection-level rate limit. Bytes still arrive, still
 * get decoded, and the server thread still gets scheduled for each packet before
 * the handler runs. Fabric's receiver callback already executes on the server
 * thread, and no extra queueing has been measured, but nothing here caps the raw
 * packet rate — that belongs to the transport and the server's own settings.
 * Treating this class as that cap would be wrong.
 *
 * <p>The idle cost of a refused request is therefore one map lookup, which is
 * why the check is placed at the top of each handler and before any catalogue or
 * profile query: the cheap test runs first, and a refusal does not touch the
 * expensive path at all.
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
		/** Opening/closing the combat backpack session (S3b). */
		BACKPACK,
		/** Starting one backpack eat (S3b); a human sends one per attempt. */
		EAT,
		/**
		 * The fire intent.
		 *
		 * <p>Separate from {@link #CONTROL} (review of SEC-03): an automatic weapon
		 * sends one fire per client tick while the key is held -- 20 per second -- so
		 * sharing a bucket with reload/aim/swap would drop shots and, worse, starve
		 * the control actions behind the fire stream.
		 */
		FIRE,
		/** Camera interpolation can change shoulder distance every tick. Never starve ADS or shots. */
		SHOULDER,
		/** A held melee input may arrive once per tick. The server controls the actual strike. */
		MELEE,
		/** Reload, aim toggle, weapon swap, slot select. */
		CONTROL,
		/** Roll / slide. */
		DODGE,
		/** Talent point spend. */
		TALENT,
		/**
		 * Mounting or unmounting a weapon attachment (S4-4b-1).
		 *
		 * <p>Its own bucket rather than {@link #CONTROL}: installing is an
		 * inventory-style action a future screen may send once per click, and a
		 * player fiddling with a gun must not eat the reload/aim budget. It is the
		 * smallest kind of budget on purpose — a human changes attachments a few
		 * times a minute, so 4 per second is already generous, and a scripted client
		 * has nothing to gain from the dead requests.
		 */
		ATTACHMENT,
		/** D123 disassembly workstation menu request. */
		DISASSEMBLY,
		/** D124 combat backpack manual pickup click. */
		/** 普通背包里应急格快照/交换请求。 */
		EMERGENCY_SLOT,
		SCAN,
		TRADE,
		PICKUP,
		/** WP5 camp terminal purchase click. */
		CAMP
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
	 * <p>FIRE and SHOULDER can both arrive every tick: an automatic weapon legitimately
	 * sends 20 per second (one per client tick), so the budget must sit above that
	 * or normal held fire is throttled. The server's {@code FireRateGate} decides
	 * the real cadence; this budget only bounds the packet rate. CONTROL gets 8 --
	 * a player cannot click reload, aim, swap and select more than a few times a
	 * second. SKILL/DODGE/TALENT are one-click actions and get 4.
	 */
	private static final Map<Channel, Integer> PER_WINDOW = Map.ofEntries(
			Map.entry(Channel.FIRE, 24),
			Map.entry(Channel.MELEE, 24),
			Map.entry(Channel.SCAN, 6),
			Map.entry(Channel.TRADE, 6),
			Map.entry(Channel.SHOULDER, 24),
			Map.entry(Channel.CONTROL, 8),
			Map.entry(Channel.SKILL, 4),
			Map.entry(Channel.DODGE, 4),
			Map.entry(Channel.TALENT, 4),
			Map.entry(Channel.BACKPACK, 4),
			Map.entry(Channel.EAT, 4),
			Map.entry(Channel.ATTACHMENT, 4),
			Map.entry(Channel.DISASSEMBLY, 4),
			Map.entry(Channel.EMERGENCY_SLOT, 4),
			Map.entry(Channel.PICKUP, 4),
			Map.entry(Channel.CAMP, 4));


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
