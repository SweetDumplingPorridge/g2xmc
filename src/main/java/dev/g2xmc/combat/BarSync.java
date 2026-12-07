package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.net.CombatResourcesPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * Throttles the {@code combat_resources} snapshot (B7 HUD).
 *
 * <h2>Why a tick-driven push at all</h2>
 * Stamina, shield and pain are <em>server-side</em> pools: a client cannot derive
 * them. The existing mirror packets only go out on decisions (toggle, fire,
 * reload, slot change), so a bar rendered from them alone would sit frozen
 * between decisions while the server kept regenerating underneath. Polling them
 * on the same server tick that advances the pools is the only honest source.
 *
 * <h2>Why it does not simply send every tick</h2>
 * 20 packets per player per second for four slowly moving numbers is avoidable
 * traffic. Two rules cut it down without ever showing a stale value:
 * <ul>
 *   <li>a value that moves is always sent -- the comparison is against the last
 *       value sent to that client, not against a timer;</li>
 *   <li>when nothing moves (a full shield regenerating upward, a bar sitting at
 *       its cap) the snapshot repeats only every {@link #IDLE_REFRESH_TICKS}, which
 *       re-synchronises a client that missed a frame. This is an explicit
 *       periodic re-sync, not a transport repair: Fabric's play channel is
 *       TCP-backed, so ordering is guaranteed and loss is a disconnect, not a
 *       quiet drop.</li>
 * </ul>
 * A state transition (entering or leaving combat) sends immediately and bypasses
 * the floor. The exit path drops the record so the next entry is not compared
 * against stale numbers.
 */
public final class BarSync {
	/** How often an unchanged snapshot is re-sent, in server ticks (2 s). */
	public static final int IDLE_REFRESH_TICKS = 40;

	private static final class Sent {
		CombatResourcesPayload payload;
		long tick;

		Sent(CombatResourcesPayload payload, long tick) {
			this.payload = payload;
			this.tick = tick;
		}
	}

	private static final Map<UUID, Sent> LAST = new HashMap<>();

	private BarSync() {
	}

	/**
	 * Sends the snapshot if it is due.
	 *
	 * @param gameTime the level's game time, the same clock the pools advance on
	 * @return {@code true} when a packet was sent
	 */
	public static boolean push(ServerPlayer player, long gameTime) {
		if (!Bars.canSend(player)) {
			// An older client cannot parse this type at all; sending would be a
			// dropped or malformed packet, so the throttle has nothing to do.
			return false;
		}
		CombatResourcesPayload payload = Bars.of(player);
		Sent last = LAST.get(player.getUUID());
		if (last != null && sameBars(last.payload, payload) && gameTime - last.tick < IDLE_REFRESH_TICKS) {
			return false;
		}
		ServerPlayNetworking.send(player, payload);
		LAST.put(player.getUUID(), new Sent(payload, gameTime));
		return true;
	}

	/**
	 * Sends unconditionally, for a state transition the client must not miss
	 * (entering or leaving combat). Bypassing the throttle here is safe because
	 * transitions are rare events.
	 *
	 * @return {@code true} when a packet was sent; {@code false} when this client
	 *         did not declare the channel
	 */
	public static boolean force(ServerPlayer player, long gameTime) {
		if (!Bars.canSend(player)) {
			LAST.remove(player.getUUID());
			return false;
		}
		CombatResourcesPayload payload = Bars.of(player);
		ServerPlayNetworking.send(player, payload);
		LAST.put(player.getUUID(), new Sent(payload, gameTime));
		return true;
	}

	/**
	 * Whether two snapshots carry the same bar values.
	 *
	 * <p>Compares the eight float fields only: they are what is on the wire, so
	 * comparing the doubles would report a change that the client cannot see and
	 * make the throttle pointless.
	 */
	public static boolean sameBars(CombatResourcesPayload a, CombatResourcesPayload b) {
		return (float) a.stamina() == (float) b.stamina()
				&& (float) a.staminaMax() == (float) b.staminaMax()
				&& (float) a.shield() == (float) b.shield()
				&& (float) a.shieldMax() == (float) b.shieldMax()
				&& (float) a.armour() == (float) b.armour()
				&& (float) a.armourMax() == (float) b.armourMax()
				&& (float) a.pain() == (float) b.pain()
				&& (float) a.painMax() == (float) b.painMax();
	}

	public static int clear(UUID player) {
		return LAST.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = LAST.size();
		LAST.clear();
		return dropped;
	}
}


