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
	 * @param hungerFraction hunger/20 at the moment of entering
	 * @param initialHunger  the raw hunger value, kept for diagnostics
	 * @param saturation     the saturation value at entry, restored every tick
	 */
	private record Snapshot(double hungerFraction, int initialHunger, float saturation) {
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
				player.getFoodData().getSaturationLevel()));
	}

	/**
	 * Whether the two natural-regeneration paths must be skipped for this player.
	 *
	 * <p>Called from the two mixins that cancel vanilla's regeneration
	 * ({@code FoodData#tick} and {@code ServerPlayer#tickRegeneration}). The
	 * business rule lives here so the mixins stay one-line injections and the rule
	 * is unit-testable without a game bootstrap.
	 *
	 * <p>Only <em>natural</em> regeneration is covered. Potions, beacon
	 * regeneration and every other {@code LivingEntity#heal} caller still work in
	 * combat mode: PLAN §8.1 says "no natural regen", not "no healing", and the
	 * owner confirmed that reading (DECISIONS D69).
	 */
	public static boolean blocksNaturalRegen(ServerPlayer player) {
		return CombatState.isActive(player.getUUID());
	}

	/**
	 * Re-applies the frozen hunger and saturation.
	 *
	 * <p>With {@link #blocksNaturalRegen} cancelling the food tick outright, this
	 * is now only a belt-and-braces correction: it keeps the bar pinned if some
	 * other path moves it. It deliberately does <em>not</em> touch health.
	 *
	 * <p>The health write-back that used to live here is gone. It was the cause of
	 * the heart flicker reported in issue #22 (C): {@code enforce} runs at
	 * {@code END_SERVER_TICK}, which is after {@code ServerPlayer#doTick} has
	 * already sent {@code ClientboundSetHealthPacket}, so every natural-regen tick
	 * reached the client as +1 and was undone on the next tick as -1. Removing the
	 * write-back also means healing items work again, which is the intended
	 * behaviour.
	 */
	public static void enforce(ServerPlayer player) {
		Snapshot snapshot = SESSIONS.get(player.getUUID());
		if (snapshot == null) {
			return;
		}
		player.getFoodData().setFoodLevel(snapshot.initialHunger());
		player.getFoodData().setSaturation(snapshot.saturation());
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
