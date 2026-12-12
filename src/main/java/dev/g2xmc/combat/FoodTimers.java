package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player food timers owned by {@code FoodDataMixin}.
 *
 * <p>Deliberately a plain class instead of static fields on the mixin: server-scoped
 * tables need an end of life in {@link dev.g2xmc.ServerState}, and loading a mixin
 * class from ordinary code makes Mixin transform it through the wrong path (observed
 * as {@code Mixin transformation of dev.g2xmc.mixin.server.FoodDataMixin failed}).
 *
 * <p>{@link #MODE_VANILLA}, {@code MODE_COMBAT} and {@code MODE_EXIT_WINDOW} are the
 * values the mixin passes in; vanilla (0) is also the default for an untracked player.
 */
public final class FoodTimers {
	/** No G2 ownership: vanilla {@code FoodData.tick} runs untouched. */
	public static final int MODE_VANILLA = 0;

	private static final Map<UUID, Integer> REGEN = new HashMap<>();
	private static final Map<UUID, Integer> STARVE = new HashMap<>();
	private static final Map<UUID, Integer> MODE = new HashMap<>();

	private FoodTimers() {
	}

	/** The mode this player was last ticked in, vanilla when untracked. */
	public static int mode(UUID player) {
		return MODE.getOrDefault(player, MODE_VANILLA);
	}

	/** True once the mixin has taken over at least one tick for this player. */
	public static boolean tracked(UUID player) {
		return MODE.containsKey(player);
	}

	/** Starts a mode with a fresh regeneration counter and the given starvation phase. */
	public static void start(UUID player, int mode, int starvationPhase) {
		REGEN.put(player, 0);
		STARVE.put(player, starvationPhase);
		MODE.put(player, mode);
	}

	public static int regen(UUID player) {
		return REGEN.getOrDefault(player, 0);
	}

	public static void setRegen(UUID player, int ticks) {
		REGEN.put(player, ticks);
	}

	public static int starvation(UUID player) {
		return STARVE.getOrDefault(player, 0);
	}

	public static void setStarvation(UUID player, int ticks) {
		STARVE.put(player, ticks);
	}

	/** Drops one player's timers when the mixin hands the tick back to vanilla. */
	public static void forget(UUID player) {
		REGEN.remove(player);
		STARVE.remove(player);
		MODE.remove(player);
	}

	/** Called from {@code ServerState.reset}; returns how many players were tracked. */
	public static int clearAll() {
		int dropped = REGEN.size();
		REGEN.clear();
		STARVE.clear();
		MODE.clear();
		return dropped;
	}
}
