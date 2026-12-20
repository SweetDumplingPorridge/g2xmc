package dev.g2xmc.noise;

import java.util.List;

import dev.g2xmc.net.NoiseHudPayload;
import net.minecraft.resources.Identifier;

/**
 * Client-side read-only cache of the latest noise HUD snapshot (D112).
 *
 * <p>This holds only what arrived on the existing {@code g2xmc:noise_hud_v1}
 * channel. It has no server entry point, sends no packet, and never touches the
 * world; it is a display cache, not gameplay state.
 *
 * <p>A stopped send is not an immediate clear: the last snapshot stays visible
 * until the local debug grace elapses. The grace is ten server periods
 * ({@link NoiseHud#PERIOD_TICKS} × 10 = 200 ticks), so throttled/unchanged
 * refreshes do not flicker the list, while a closed gate eventually disappears
 * even though the protocol carries no explicit close message.
 */
public final class NoiseHudView {
	/** Local expiry for a received snapshot, in client game ticks. */
	public static final long TTL_TICKS = NoiseHud.PERIOD_TICKS * 10L;

	private static List<NoiseHudPayload.Entry> entries = List.of();
	private static long receivedAt = Long.MIN_VALUE;
	private static boolean hasSnapshot;

	private NoiseHudView() {
	}

	/** Replaces the displayed snapshot; an empty payload is a real empty window. */
	public static void apply(NoiseHudPayload payload, long now) {
		entries = List.copyOf(payload.entries());
		receivedAt = now;
		hasSnapshot = true;
	}

	/**
	 * Advances the local expiry.
	 *
	 * @return {@code true} when this call cleared an expired/stale snapshot
	 */
	public static boolean tick(long now) {
		if (!hasSnapshot) {
			return false;
		}
		if (now < receivedAt || now - receivedAt > TTL_TICKS) {
			clear();
			return true;
		}
		return false;
	}

	/** True while a snapshot is cached (including an empty window). */
	public static boolean active() {
		return hasSnapshot;
	}

	public static List<NoiseHudPayload.Entry> entries() {
		return entries;
	}

	/** Returns the current dimension's subset, in server snapshot order. */
	public static List<NoiseHudPayload.Entry> entriesForDimension(Identifier dimension) {
		return entries.stream().filter(entry -> entry.dimension().equals(dimension)).toList();
	}

	public static void clear() {
		entries = List.of();
		receivedAt = Long.MIN_VALUE;
		hasSnapshot = false;
	}
}
