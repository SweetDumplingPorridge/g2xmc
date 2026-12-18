package dev.g2xmc.noise;

import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

import dev.g2xmc.net.NoiseHudPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.permissions.Permissions;

/**
 * Sends the read-only noise window to the debug HUD (S5-3, {@code DECISIONS D97}).
 *
 * <p>This is the whole server half of the contract the cloud work group's HUD
 * consumes: <b>who</b> may receive it, <b>how often</b>, and <b>what</b> is in it.
 * The payload itself ({@link NoiseHudPayload}) carries no behaviour, and the bus
 * ({@link NoiseBus}) does not know this class exists — the readout is a reader of
 * {@link NoiseBus#history()}, not a participant in emitting noise.
 *
 * <h2>Who receives it</h2>
 *
 * <p>Two conditions, both required, both fail-closed: the server opted in with
 * {@code -Dg2xmc.noiseHud=true} (unset, misspelled or {@code false} means off) and
 * the player holds {@code commands/gamemaster}, read from the
 * <b>server's</b> permission set through {@link ServerPlayer#permissions()} — a
 * modified client cannot talk past it. An ordinary player is refused before a
 * payload is built, so the gate costs one property read in the default
 * configuration and sends nothing.
 *
 * <h2>How often</h2>
 *
 * <p>At most one packet per {@link #PERIOD_TICKS} ticks per connection, <b>and</b>
 * only when the window actually changed. Both halves matter: the period keeps a
 * busy fight from producing a packet per emission (let alone per tick), and the
 * change check keeps an idle server from re-sending the same eight records once a
 * second forever. The state behind both is keyed by the negotiated
 * {@link ServerGamePacketListenerImpl} in a {@link WeakHashMap}, so a closed
 * connection takes its entry with it; {@link #forget} additionally clears it on
 * disconnect, on a dimension change and whenever the gate closes.
 *
 * <p>A client that asks for nothing gets nothing: the send side is this timer. No
 * client-to-server intent exists for the readout, which is why it needs no
 * {@code RequestBudget} channel — that class bounds <em>requests</em>, and this
 * slice adds none.
 *
 * <h2>What it does not do</h2>
 *
 * <p>No server-side rendering, screen or keybind: this class only puts a bounded,
 * read-only value on the wire. The client receiver is a read-only debug list
 * ({@code NoiseHudOverlay} / {@code NoiseHudView}, D112) and sends nothing back.
 * A client that does not advertise the channel is skipped
 * ({@link ServerPlayNetworking#canSend}), so a vanilla client never receives a
 * payload it cannot decode.
 */
public final class NoiseHud {
	/**
	 * Opt-in for the snapshot, matching the {@code combatBackpack} /
	 * {@code attachments} pattern: off unless an operator sets it explicitly, so
	 * shipping this build does not start streaming debug data by accident.
	 */
	public static final String ENTRY_PROPERTY = "g2xmc.noiseHud";

	/**
	 * Shortest gap between two packets for the same connection, in ticks (1 s).
	 *
	 * <p>A debug overlay does not need to be smoother than the tick it describes,
	 * and the noise window changes at the pace of a fight — a few emissions per
	 * second, not hundreds. Anything faster would be bandwidth spent on a readout.
	 */
	public static final int PERIOD_TICKS = 20;

	/**
	 * What one refresh decided, so the gate and the rate limit are observable.
	 *
	 * <p>An enum rather than a bare boolean: "nothing was sent" has three different
	 * causes (no permission, the client does not know the channel, the window did
	 * not change) and a test that cannot tell them apart cannot prove the gate
	 * works. {@link #SENT} is the only outcome that wrote a packet.
	 */
	public enum Outcome {
		/** The opt-in property is off, or the player is not a gamemaster. */
		DENIED,
		/** The gate passed, but the client did not advertise the channel. */
		UNSUPPORTED,
		/** Less than {@link #PERIOD_TICKS} since the last packet for this connection. */
		THROTTLED,
		/** The window is identical to what this connection already has. */
		UNCHANGED,
		/** A packet was written. */
		SENT
	}

	/** The last window sent to a connection, and when. */
	private record Sent(long tick, NoiseHudPayload payload) {
	}

	// Only reached on the server thread; keyed by the negotiated connection rather
	// than the saved player, so a new session never inherits an old one's window.
	private static final Map<ServerGamePacketListenerImpl, Sent> LAST_SENT = new WeakHashMap<>();

	private NoiseHud() {
	}

	/** True when this server opted in; only an explicit {@code true} counts. */
	public static boolean hudEnabled() {
		return "true".equalsIgnoreCase(System.getProperty(ENTRY_PROPERTY, "false"));
	}

	/**
	 * The gate, as a pure predicate: opt-in <b>and</b> the operator permission.
	 *
	 * <p>Separated from the live player so the truth table is assertable without a
	 * server, and so the live path ({@link #tick}) is one line that cannot quietly
	 * drop half of it. {@code null} permissions (no player, no permission set) are
	 * "no".
	 */
	public static boolean sendAllowed(boolean optedIn, PermissionSet permissions) {
		return optedIn && permissions != null
				&& permissions.hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	/**
	 * One tick of the sender: the production entry, called for every player.
	 *
	 * <p>Reads the property and the player's server-side permission set, so both
	 * halves of the gate come from the server and neither from the client.
	 *
	 * @return what this tick decided; {@link Outcome#SENT} only when a packet was
	 *         written
	 */
	public static Outcome tick(ServerPlayer player) {
		if (player == null) {
			return Outcome.DENIED;
		}
		return refresh(player, hudEnabled(), player.permissions(), player.level().getGameTime());
	}

	/**
	 * The gate applied to explicit inputs, then the rate limit and the send.
	 *
	 * <p>Package-visible on purpose, the same split {@code AttachmentNetwork} uses
	 * for its intents: the suite drives the gate with an operator permission set and
	 * a property value it controls, which a GameTest player can never have for real
	 * (a mock player's permission set is always {@code ALL}, the non-operator level).
	 * The single line that feeds live values in is covered by reverse verification —
	 * dropping either half makes {@link #tick} return {@link Outcome#UNSUPPORTED}
	 * where a test expects {@link Outcome#DENIED}.
	 */
	static Outcome refresh(ServerPlayer player, boolean optedIn, PermissionSet permissions, long gameTime) {
		Objects.requireNonNull(player, "a noise HUD refresh needs the player it may send to");
		if (!sendAllowed(optedIn, permissions)) {
			// A gate that closed must also drop what the connection was shown: the
			// player may have lost the permission while the window was on screen.
			forget(player);
			return Outcome.DENIED;
		}
		if (!ServerPlayNetworking.canSend(player, NoiseHudPayload.TYPE)) {
			forget(player);
			return Outcome.UNSUPPORTED;
		}
		return deliver(player, gameTime);
	}

	/**
	 * Rate limit, change check, send — everything after the gate.
	 *
	 * <p>Package-visible for the same reason as {@link #refresh}: a mock connection
	 * cannot satisfy {@link ServerPlayNetworking#canSend}, so the wire assertions are
	 * made one step below it. Nothing else in production calls this.
	 */
	static Outcome deliver(ServerPlayer player, long gameTime) {
		Objects.requireNonNull(player, "a noise HUD send needs the player it may send to");
		Sent last = LAST_SENT.get(player.connection);
		if (last != null && gameTime >= last.tick() && gameTime - last.tick() < PERIOD_TICKS) {
			return Outcome.THROTTLED;
		}
		NoiseHudPayload next = snapshot();
		if (last != null && last.payload().equals(next)) {
			// Remember when we last looked, so an unchanged window costs one
			// comparison per period instead of one per tick.
			LAST_SENT.put(player.connection, new Sent(gameTime, next));
			return Outcome.UNCHANGED;
		}
		ServerPlayNetworking.send(player, next);
		LAST_SENT.put(player.connection, new Sent(gameTime, next));
		return Outcome.SENT;
	}

	/**
	 * The payload the client would receive right now: the newest
	 * {@link NoiseHudPayload#MAX_ENTRIES} emissions of the bus.
	 *
	 * <p>Public so the cloud work group and a debug tool can inspect exactly what is
	 * on the wire without a player, and so a test can compare windows without
	 * draining a channel.
	 */
	public static NoiseHudPayload snapshot() {
		return NoiseHudPayload.of(NoiseBus.history());
	}

	/** Forgets what a connection was shown; the next refresh sends a full window again. */
	public static void forget(ServerPlayer player) {
		if (player != null && player.connection != null) {
			LAST_SENT.remove(player.connection);
		}
	}

	/**
	 * Drops every remembered window.
	 *
	 * <p>Called from {@code ServerState.reset} with the rest of the server-scoped
	 * tables (D34): the windows describe {@link NoiseBus} records that are dropped in
	 * the same reset, so keeping them would let a new world inherit a "nothing
	 * changed" decision about a window that no longer exists.
	 *
	 * @return how many connections were forgotten, so the shutdown log does not claim
	 *         it dropped something it never had
	 */
	public static int clearAll() {
		int dropped = LAST_SENT.size();
		LAST_SENT.clear();
		return dropped;
	}
}
