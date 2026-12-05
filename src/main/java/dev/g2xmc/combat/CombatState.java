package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative combat mode.
 *
 * <p>Combat mode is a session state, not save data: it is deliberately not
 * persisted, so relogging (or dying) never leaves a player stuck in combat mode
 * with a locked hotbar. It is a static table for the same reason the other
 * server tables are ({@link dev.g2xmc.ServerState}): the interaction callbacks
 * only receive a {@code Player}, and threading a context object through every
 * one of them would be worse than a keyed map with an explicit lifetime.
 *
 * <p>The client never decides this flag. It sends "toggle" and renders whatever
 * the server acknowledges ({@link dev.g2xmc.net.CombatSyncPayload}).
 */
public final class CombatState {
	private static final Map<UUID, Boolean> ACTIVE = new HashMap<>();

	private CombatState() {
	}

	public static boolean isActive(UUID player) {
		return ACTIVE.getOrDefault(player, false);
	}

	/** Sets the flag and returns the new value. */
	public static boolean set(UUID player, boolean active) {
		if (active) {
			ACTIVE.put(player, true);
		} else {
			ACTIVE.remove(player);
		}
		return active;
	}

	public static boolean toggle(UUID player) {
		return set(player, !isActive(player));
	}

	/** Called on disconnect and on server stop so the table cannot outlive its players. */
	public static int clear(UUID player) {
		return ACTIVE.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = ACTIVE.size();
		ACTIVE.clear();
		return dropped;
	}
}
