package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;

/**
 * Combat modality: a per-session state, not save data.
 *
 * <p>Normal mode leaves Minecraft alone. Entering combat mode snapshots the
 * player's hunger and turns it into a stamina bonus multiplier, freezes hunger
 * (no drain, no natural regen) and hands the player the G2 rules.
 *
 * <h2>Hunger to stamina</h2>
 * The stamina cap is the stat-granted cap scaled by
 * {@code 0.10 + 0.90 * hunger / 20}, so an empty bar still leaves 10% and a full
 * bar leaves 100%. Linear on purpose: it maps the 0..20 hunger range onto a
 * 0.10..1.00 multiplier with no dead zone.
 *
 * <h2>Lifecycle</h2>
 * Deliberately session-scoped: a relog or a death drops back to normal mode,
 * because carrying "combat mode with a frozen hunger bar" across a login would
 * leave a player unable to eat with no obvious way out.
 */
public final class CombatSession {
	/** Minimum fraction of the stamina cap at zero hunger. */
	public static final double MIN_HUNGER_FRACTION = 0.10;
	/** Hunger value that counts as "full". */
	public static final double FULL_HUNGER = 20.0;

	/**
	 * How long after leaving combat the resource pools refuse to refill on re-entry.
	 *
	 * <p>Security audit SEC-02: entering combat refills stamina, shield and armour
	 * capacity. Without a cooldown, a player nearly out of stamina could toggle
	 * combat off and on and be handed a full set mid-fight. 30 s is longer than the
	 * regen those pools would give in the same time, so the trick costs more than
	 * simply waiting and cannot be used to win a fight.
	 */
	public static final int REENTRY_COOLDOWN_TICKS = 600;

	private static final Map<UUID, Snapshot> SESSIONS = new HashMap<>();
	/** When each player last left combat, in game ticks. */
	private static final Map<UUID, Long> LEFT_AT = new HashMap<>();

	/**
	 * What was captured on entry.
	 *
	 * @param hungerFraction  hunger/20 at the moment of entering
	 * @param initialHunger   the raw hunger value, kept for diagnostics
	 * @param saturation      the saturation value at entry, restored every tick
	 * @param lastHealth      health observed at the end of the previous tick
	 */
	private record Snapshot(double hungerFraction, int initialHunger, float saturation, float lastHealth) {
	}

	private CombatSession() {
	}

	/**
	 * Multiplier applied to the stat-granted stamina cap.
	 */
	public static double hungerMultiplier(double hungerFraction) {
		double clamped = Math.max(0.0, Math.min(1.0, hungerFraction));
		return MIN_HUNGER_FRACTION + (1.0 - MIN_HUNGER_FRACTION) * clamped;
	}

	/** Enters combat mode, capturing the hunger snapshot. Idempotent. */
	public static void enter(ServerPlayer player) {
		if (!CombatState.isActive(player.getUUID())) {
			return;
		}
		if (SESSIONS.containsKey(player.getUUID())) {
			return;
		}
		double fraction = player.getFoodData().getFoodLevel() / FULL_HUNGER;
		SESSIONS.put(player.getUUID(), new Snapshot(
				fraction,
				player.getFoodData().getFoodLevel(),
				player.getFoodData().getSaturationLevel(),
				player.getHealth()));
	}

	/**
	 * Keeps hunger frozen and natural regen off while in combat mode.
	 *
	 * <p>Rather than a Mixin into {@code FoodData#tick}, the values are written
	 * back every tick: hunger cannot drain because the level is re-set to the
	 * snapshot, and saturation cannot fund regen for the same reason. Any leftover
	 * regen is undone by comparing health against the previous tick.
	 *
	 * <p>This currently blocks <em>all</em> healing in combat mode, which matches
	 * the design while no healing item exists. When one is added, narrow this to
	 * "only block the natural-regeneration amount".
	 */
	public static void enforce(ServerPlayer player) {
		Snapshot snapshot = SESSIONS.get(player.getUUID());
		if (snapshot == null) {
			return;
		}
		player.getFoodData().setFoodLevel(snapshot.initialHunger());
		player.getFoodData().setSaturation(snapshot.saturation());

		float health = player.getHealth();
		if (health > snapshot.lastHealth() && health > 0.0f) {
			// Undo whatever healed the player this tick (natural regen in practice).
			player.setHealth(snapshot.lastHealth());
			health = snapshot.lastHealth();
		}
		SESSIONS.put(player.getUUID(), new Snapshot(
				snapshot.hungerFraction(), snapshot.initialHunger(), snapshot.saturation(), health));
	}

	/**
	 * Accepts a deliberate health change as the new baseline.
	 *
	 * <p>{@link #enforce} rolls back any health increase, because while no healing
	 * item exists every increase is natural regeneration. A revive is the one
	 * legitimate exception, and this is the hook that makes it stick: without it the
	 * next tick compares 4.0 against the previous baseline of 1.0 and forces the
	 * player back to the downed floor.
	 *
	 * <p>When healing items land, this becomes the general "this heal is allowed"
	 * entry point instead of a revive-only special case.
	 */
	public static void acceptHealth(ServerPlayer player) {
		Snapshot snapshot = SESSIONS.get(player.getUUID());
		if (snapshot == null) {
			return;
		}
		SESSIONS.put(player.getUUID(), new Snapshot(
				snapshot.hungerFraction(), snapshot.initialHunger(), snapshot.saturation(),
				player.getHealth()));
	}

	/**
	 * Leaves combat mode and drops the snapshot.
	 *
	 * <p>Only a manual exit arms the re-entry cooldown (review of SEC-02). A
	 * disconnect or a death must NOT: the lifecycle table in
	 * {@code CombatResources} says a reconnect and a respawn start full, and arming
	 * the cooldown there would leave a returning player with a half-empty bar for
	 * 30 s that they cannot explain.
	 *
	 * @param manual {@code true} for a leave the player chose, {@code false} for a
	 *               disconnect or respawn
	 */
	public static void exit(ServerPlayer player, boolean manual) {
		SESSIONS.remove(player.getUUID());
		if (manual) {
			// Remember when: a re-entry inside the cooldown must not refill the pools
			// (security audit SEC-02). See CombatResources#refill(player, fresh).
			LEFT_AT.put(player.getUUID(), player.level().getGameTime());
		} else {
			// A reconnect or respawn starts clean: no carry, no cooldown.
			LEFT_AT.remove(player.getUUID());
		}
	}

	/**
	 * True when the player left combat less than {@link #REENTRY_COOLDOWN_TICKS} ago.
	 *
	 * <p>A player who has never been in combat, or whose recorded exit is far in the
	 * past, gets a full refill on entry — only a rapid toggle is penalised.
	 */
	public static boolean withinReentryCooldown(ServerPlayer player) {
		Long leftAt = LEFT_AT.get(player.getUUID());
		if (leftAt == null) {
			return false;
		}
		long elapsed = player.level().getGameTime() - leftAt;
		// A negative elapsed means the level clock went backwards (new world); treat
		// it as expired rather than locking the player out.
		return elapsed >= 0 && elapsed < REENTRY_COOLDOWN_TICKS;
	}

	/** The hunger multiplier for this player; 1.0 when not in a session. */
	public static double staminaMultiplier(ServerPlayer player) {
		Snapshot snapshot = SESSIONS.get(player.getUUID());
		return snapshot == null ? 1.0 : hungerMultiplier(snapshot.hungerFraction());
	}

	public static boolean inSession(ServerPlayer player) {
		return SESSIONS.containsKey(player.getUUID());
	}

	public static void clear(UUID player) {
		SESSIONS.remove(player);
		LEFT_AT.remove(player);
	}

	public static int clearAll() {
		int dropped = SESSIONS.size();
		SESSIONS.clear();
		LEFT_AT.clear();
		return dropped;
	}
}
