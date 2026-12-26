package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;

/**
 * Combat modality: a per-session state, not save data.
 *
 * <p>Normal mode leaves Minecraft alone. Entering combat mode applies the G2 rules and
 * raises the stamina cap according to the player's hunger. It deliberately does
 * <b>not</b> freeze hunger or saturation any more (issue #38): the vanilla exhaustion
 * system keeps running, and food-related healing is limited by the regeneration limit
 * instead of by rewriting the food bar every tick.
 *
 * <h2>Hunger to stamina</h2>
 * The stamina cap is the stat-granted cap scaled by {@code 0.10 + 0.90 * hunger / 20},
 * including fractional exhaustion while fighting (D207). A falling cap
 * clamps the current stamina down; a rising cap only enlarges the capacity and never
 * fills it for free.
 *
 * <h2>Lifecycle</h2>
 * Deliberately session-scoped: a relog or a death drops back to normal mode.
 *
 * <p>The exit window (default 200 ticks) is separate from the session. A manual exit records
 * {@code LEFT_AT}; a disconnect keeps it (a reconnect inside the window must not
 * restore fast regeneration early); a real death clears it, together with the food
 * timers. An {@code alive=true} respawn (a data-preserving replacement such as a
 * dimension change) also ends the session but keeps a running window and the timers.
 */
public final class CombatSession {
	/** Minimum fraction of the stamina cap at zero hunger. */
	public static final double MIN_HUNGER_FRACTION = 0.10;
	/** Hunger value that counts as "full". */
	public static final double FULL_HUNGER = 20.0;

	/**
	 * Default re-entry cooldown in ticks; overridden by
	 * {@code combat.session.reentryCooldownTicks} (0 disables the cooldown).
	 *
	 * <p>Security audit SEC-02: entering combat refills stamina and shield capacity.
	 * Without a cooldown, a player nearly out of stamina could toggle combat off and on
	 * and be handed a full set mid-fight. 30 s is longer than the regen those pools would
	 * give in the same time, so the trick costs more than simply waiting.
	 */
	public static final int REENTRY_COOLDOWN_TICKS = 600;

	/**
	 * Default exit regeneration window in ticks; overridden by
	 * {@code combat.session.exitRegenWindowTicks} (0 disables the window).
	 *
	 * <p>Only the vanilla saturation fast-regeneration branch is suppressed; ordinary
	 * food regeneration and every other heal keep working, and after the window
	 * non-combat behaviour is fully vanilla again.
	 */
	public static final int EXIT_REGEN_WINDOW_TICKS = 200;

	// Do not change the integer FoodData used by vanilla meals, regeneration and starvation.
	private static final Map<UUID, FoodMeter> SESSIONS = new HashMap<>();
	private static final double MAX_FOOD_DROP_PER_TICK = 0.1;

	private static final class FoodMeter {
		int sampled;
		double value;

		FoodMeter(int level) {
			value = sampled = level;
		}
	}
	/** When each player last left combat, in game ticks. */
	private static final Map<UUID, Long> LEFT_AT = new HashMap<>();

	private CombatSession() {
	}

	/**
	 * Multiplier applied to the stat-granted stamina cap.
	 */
	public static double hungerMultiplier(double hungerFraction) {
		double clamped = Math.max(0.0, Math.min(1.0, hungerFraction));
		double minHungerFraction =
				ServerConfig.current().combat().session().minHungerFraction();
		return minHungerFraction + (1.0 - minHungerFraction) * clamped;
	}

	/**
	 * Saturation as a fraction of the current hunger, clamped to 0..1.
	 *
	 * <p>Issue #38 ruling: {@code saturation / current food}, not {@code /20}; at zero
	 * hunger the fraction is 0 by definition. This is a different quantity from the cap
	 * multiplier above, which uses hunger/20 — do not mix the two.
	 */
	public static double saturationFraction(ServerPlayer player) {
		int food = player.getFoodData().getFoodLevel();
		if (food <= 0) {
			return 0.0;
		}
		double fraction = player.getFoodData().getSaturationLevel() / food;
		return Math.max(0.0, Math.min(1.0, fraction));
	}

	/** Enters combat mode. Idempotent. */
	public static void enter(ServerPlayer player) {
		if (!CombatState.isActive(player.getUUID())) {
			return;
		}
		// Finish a pre-existing vanilla transaction through the server menu's
		// normal close path, including any carried stack, before locking clicks.
		if (CombatHandPolicy.isManagedPlayer(player) && player.containerMenu != player.inventoryMenu
				&& !(player.containerMenu instanceof CombatBackpackMenu)) {
			player.closeContainer();
		}
		SESSIONS.computeIfAbsent(player.getUUID(), id -> new FoodMeter(player.getFoodData().getFoodLevel()));
	}

	/**
	 * Kept for the revive path; there is nothing to roll back any more.
	 *
	 * <p>The old implementation compared health against a per-tick baseline and undid any
	 * increase. Issue #38 wants food healing, potions and other heals to work, so that
	 * bookkeeping is gone and this call is intentionally empty.
	 */
	public static void acceptHealth(ServerPlayer player) {
		// Intentionally empty.
	}

	/**
	 * Leaves combat mode.
	 *
	 * <p>Only a manual exit arms the exit regeneration window and the re-entry cooldown.
	 * What happens to an already-running window depends on why the session ends:
	 * <ul>
	 *   <li>{@link CombatLifecycle.Reason#MANUAL} writes {@code LEFT_AT};</li>
	 *   <li>{@link CombatLifecycle.Reason#DISCONNECT} keeps it when the session was
	 *       already over (a reconnect must not restore fast regeneration early) and
	 *       drops it when the player was still fighting;</li>
	 *   <li>{@link CombatLifecycle.Reason#REPLACED} keeps it (an alive=true respawn is
	 *       a dimension change, not a death);</li>
	 *   <li>{@link CombatLifecycle.Reason#RESPAWN} clears it and the food timers: a
	 *       real death must not hand the next life the old window or progress.</li>
	 * </ul>
	 */
	public static void exit(ServerPlayer player, CombatLifecycle.Reason reason) {
		UUID id = player.getUUID();
		boolean wasInCombat = SESSIONS.remove(id) != null;
		switch (reason) {
			case MANUAL -> LEFT_AT.put(id, player.level().getGameTime());
			case DISCONNECT -> {
				// A disconnect while fighting starts clean; one after a manual exit keeps
				// the running window.
				if (wasInCombat) {
					LEFT_AT.remove(id);
				}
			}
			case REPLACED -> {
				// Alive=true replacement (dimension change): the session ends but the
				// window and the food timers survive.
			}
			case RESPAWN -> {
				LEFT_AT.remove(id);
				FoodTimers.forget(id);
			}
		}
	}

	/**
	 * True when the player left combat less than the configured re-entry cooldown ago
	 * ({@code combat.session.reentryCooldownTicks}, default
	 * {@link #REENTRY_COOLDOWN_TICKS}).
	 *
	 * <p>A player who has never been in combat, or whose recorded exit is far in the
	 * past, gets a full refill on entry — only a rapid toggle is penalised.
	 */
	public static boolean withinReentryCooldown(ServerPlayer player) {
		return within(player, ServerConfig.current().combat().session().reentryCooldownTicks());
	}

	/**
	 * True when the player left combat less than the configured exit regeneration window
	 * ago ({@code combat.session.exitRegenWindowTicks}, default
	 * {@link #EXIT_REGEN_WINDOW_TICKS}).
	 *
	 * <p>Used by the regeneration limit to keep the saturation fast branch off just after
	 * a fight, so stepping out for a moment cannot be turned into a burst of healing.
	 */
	public static boolean withinExitRegenWindow(ServerPlayer player) {
		return within(player, ServerConfig.current().combat().session().exitRegenWindowTicks());
	}

	private static boolean within(ServerPlayer player, int ticks) {
		Long leftAt = LEFT_AT.get(player.getUUID());
		if (leftAt == null) {
			return false;
		}
		long elapsed = player.level().getGameTime() - leftAt;
		// A negative elapsed means the level clock went backwards (new world); treat it
		// as expired rather than locking the player out.
		return elapsed >= 0 && elapsed < ticks;
	}

	/**
	 * Sample once after vanilla has paid any whole point. The remainder only costs
	 * hunger when saturation is gone. At the next settlement the smaller remainder
	 * cancels out the integer drop, so we never charge the same exhaustion twice.
	 */
	public static void sampleFood(ServerPlayer player, float exhaustion) {
		FoodMeter meter = SESSIONS.get(player.getUUID());
		if (meter == null) return;
		var food = player.getFoodData();
		int level = food.getFoodLevel();
		boolean draining = food.getSaturationLevel() <= 0 && player.level().getDifficulty() != Difficulty.PEACEFUL;
		double pending = draining && Float.isFinite(exhaustion) ? Math.max(0, exhaustion) / 4.0 : 0;
		double target = Math.max(0, level - pending);
		// Rapid costs such as several heal pulses can overlap. Meals apply immediately,
		// and an empty vanilla bar never holds on to extra stamina capacity.
		meter.value = level <= 0 || level > meter.sampled ? target
				: Math.max(target, meter.value - MAX_FOOD_DROP_PER_TICK);
		meter.sampled = level;
	}

	/** The same food reading drives both the server stamina cap and the HUD. */
	public static double food(ServerPlayer player) {
		FoodMeter meter = SESSIONS.get(player.getUUID());
		int raw = player.getFoodData().getFoodLevel();
		// Commands or meals can change food between FoodData ticks.
		return meter == null || meter.sampled != raw ? raw : meter.value;
	}

	/**
	 * The hunger multiplier for this player: only combat scales the cap (issue #38 §4).
	 *
	 * <p>Outside a session the cap must not depend on hunger; otherwise login and respawn
	 * "full" would mean a smaller cap at low hunger.
	 */
	public static double staminaMultiplier(ServerPlayer player) {
		return inSession(player) ? hungerMultiplier(food(player)
				/ ServerConfig.current().combat().session().fullHunger()) : 1.0;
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
