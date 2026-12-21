package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import dev.g2xmc.talent.TalentModifiers;
import net.minecraft.server.level.ServerPlayer;

/**
 * The three combat pools restored from G2: stamina, shield and pain tolerance.
 *
 * <p>These are the "second bars" the original game runs beside health, and the
 * stat points feed them. Each pool has a capacity derived from stats, a regen
 * rate and a regen delay (G2 「回复延迟」). All three are server-side and
 * session-scoped: a relog starts full rather than carrying a half-empty bar.
 *
 * <h2>Lifecycle, stated explicitly (review of SEC-02)</h2>
 * The review asked that the carry rules be written down rather than implied by
 * the code. They are:
 *
 * <table>
 *   <caption>What survives each kind of session end</caption>
 *   <tr><th>Event</th><th>stamina / shield</th><th>armour plate</th><th>pain</th>
 *       <th>fire-rate gate</th></tr>
 *   <tr><td>manual exit, re-enter within 30 s</td>
 *       <td>stamina kept (clamped); shield always 0 on entry; earned recovery delays kept</td>
 *       <td>kept as-is</td>
 *       <td>cleared (a deferred buffer, not a resource)</td><td>cleared</td></tr>
 *   <tr><td>manual exit, re-enter after 30 s</td>
 *       <td>stamina = cap x saturation/food; shield 0</td><td>refilled</td><td>cleared</td><td>cleared</td></tr>
 *   <tr><td>disconnect, then a new login</td>
 *       <td>refilled</td><td>refilled</td><td>cleared</td><td>cleared</td></tr>
 *   <tr><td>respawn after a real death</td>
 *       <td>refilled</td><td>refilled</td><td>cleared</td><td>cleared</td></tr>
 *   <tr><td>server stop</td>
 *       <td>all tables dropped, carry included</td><td>dropped</td>
 *       <td>dropped</td><td>dropped</td></tr>
 * </table>
 *
 * <p>Pain is deliberately never carried: it is damage deferred, not a resource,
 * and a player who left with a full bar would otherwise be stunned the instant
 * they came back. The fire-rate gate is per session so a rate limit cannot be
 * inherited across a disconnect.
 *
 * <p>Tuning constants live here because they are system parameters, not per-point
 * gains; the per-point gains are in {@code stats.json}.
 */
public final class CombatResources {
	// ---- stamina ----
	/** Base stamina capacity before VIT (G2 1000 scaled by 1/10 per design doc §7.1). */
	public static final double BASE_STAMINA = 100.0;
	public static final double STAMINA_REGEN_PER_SECOND = 12.0;
	public static final double BASE_STAMINA_DELAY_SECONDS = 1.2;
	/** Stamina spent by one combat roll. */
	public static final double ROLL_COST = 15.0;
	/** Stamina spent by one slide; cheaper than a roll because it is a forward move. */
	public static final double SLIDE_COST = 10.0;
	/** Stamina spent per second while sprinting in combat mode. */
	public static final double SPRINT_COST_PER_SECOND = 6.0;

	// ---- shield ----
	public static final double SHIELD_REGEN_PER_SECOND = 2.0;
	public static final double BASE_SHIELD_DELAY_SECONDS = 5.0;
	/**
	 * Total width of the frontal arc the shield covers, in degrees (± half to each
	 * side), matching the convention {@code armor.json}'s {@code dodge.arc_degrees}
	 * uses. 120 = ±60°, the "正面 60° 基准" of plan v5 §4.2 read as a half-angle.
	 *
	 * <p>The plan does not settle half vs total angle; this constant is the single
	 * place to change it, and {@code DECISIONS.md} D48 records the reading.
	 */
	public static final double SHIELD_ARC_DEGREES = 120.0;

	// ---- pain ----
	/** Pain capacity as a fraction of max health. */
	public static final double PAIN_CAP_FRACTION = 0.50;
	/** Pain drained per second. */
	public static final double PAIN_DECAY_PER_SECOND = 2.0;
	/**
	 * Movement penalty while staggered ("不可控硬直", plan v5 §4.6).
	 *
	 * <p>No decoded G2 value exists for the penalty, so this is the documented
	 * generic fallback: a full bar staggers the player heavily and blocks firing.
	 */
	public static final double PAIN_STUN_MOVE_PENALTY = -0.6;
	/**
	 * Fraction of the bar the stun has to drain below before it releases.
	 *
	 * <p>A single threshold would stun for exactly one tick — the bar starts
	 * draining on the same tick it fills. 0.5 gives a readable stagger: full bar
	 * locks you, half a bar frees you.
	 */
	public static final double PAIN_STUN_RELEASE_FRACTION = 0.5;

	private static final class Pool {
		double stamina;
		double staminaMax;
		long staminaReadyAt;
		double shield;
		double shieldMax;
		long shieldReadyAt;
		double pain;
		double painMax;
	}

	private static final Map<UUID, Pool> POOLS = new HashMap<>();

	/**
	 * Pool values carried across a short re-entry, so leaving and re-entering combat
	 * cannot refill spent bars (security audit SEC-02). Set by {@link #exit} while
	 * the player is inside the re-entry cooldown, consumed by
	 * {@link #refill(ServerPlayer, boolean)}.
	 */
	private record Carried(double stamina, long staminaReadyAt, long shieldReadyAt) {
	}

	private static final Map<UUID, Carried> CARRIED = new HashMap<>();
	/** Players currently staggered by a full pain bar. */
	private static final java.util.Set<UUID> STUNNED = new java.util.HashSet<>();

	private CombatResources() {
	}

	private static ServerConfig.Combat.Resources config() {
		return ServerConfig.current().combat().resources();
	}

	private static Pool pool(ServerPlayer player) {
		return POOLS.computeIfAbsent(player.getUUID(), key -> {
			Pool pool = new Pool();
			pool.stamina = staminaCapacity(player);
			pool.staminaMax = pool.stamina;
			pool.shield = shieldCapacity(player);
			pool.shieldMax = pool.shield;
			pool.painMax = painCapacity(player);
			return pool;
		});
	}

	private static double channel(ServerPlayer player, StatChannel channel) {
		CharacterState state = Profiles.get(player).current();
		return StatMath.channel(EffectiveStats.of(player, state), channel)
				+ TalentModifiers.value(state, channel);
	}

	// ---- capacities ----

	/**
	 * Stat-granted stamina, before the hunger multiplier.
	 *
	 * <p>The hunger scaling is applied by {@link #staminaCapacity} because it
	 * changes with the combat session, while this part only changes with stats.
	 */
	public static double baseStaminaCapacity(ServerPlayer player) {
		return Math.max(0.0, config().baseStamina() * (1.0 + channel(player, StatChannel.STAMINA_MAX_PERCENT))
				+ channel(player, StatChannel.STAMINA_MAX_FLAT));
	}

	/** Stamina cap for this player right now, hunger-scaled while in combat. */
	public static double staminaCapacity(ServerPlayer player) {
		return baseStaminaCapacity(player) * CombatSession.staminaMultiplier(player);
	}

	public static double shieldCapacity(ServerPlayer player) {
		return Math.max(0.0, channel(player, StatChannel.SHIELD_FLAT));
	}

	public static double painCapacity(ServerPlayer player) {
		double base = player.getMaxHealth() * config().painCapFraction();
		return Math.max(0.0, base * (1.0 + channel(player, StatChannel.PAIN_MAX_PERCENT))
				+ channel(player, StatChannel.PAIN_MAX_FLAT));
	}

	// ---- reads ----

	public static double stamina(ServerPlayer player) {
		return pool(player).stamina;
	}

	/** When stamina may next recover, in game ticks; for tests and diagnostics. */
	public static long staminaReadyAt(ServerPlayer player) {
		return pool(player).staminaReadyAt;
	}

	public static double staminaMax(ServerPlayer player) {
		return pool(player).staminaMax;
	}

	public static double shield(ServerPlayer player) {
		return pool(player).shield;
	}

	public static double shieldMax(ServerPlayer player) {
		return pool(player).shieldMax;
	}

	public static double pain(ServerPlayer player) {
		return pool(player).pain;
	}

	public static double painMax(ServerPlayer player) {
		return pool(player).painMax;
	}

	public static double staminaFraction(ServerPlayer player) {
		Pool pool = pool(player);
		return pool.staminaMax <= 0 ? 0.0 : pool.stamina / pool.staminaMax;
	}

	public static double shieldFraction(ServerPlayer player) {
		Pool pool = pool(player);
		return pool.shieldMax <= 0 ? 0.0 : pool.shield / pool.shieldMax;
	}

	public static double painFraction(ServerPlayer player) {
		Pool pool = pool(player);
		return pool.painMax <= 0 ? 0.0 : pool.pain / pool.painMax;
	}

	// ---- stamina ----

	/**
	 * Spends stamina.
	 *
	 * @return {@code false} (and no charge) when the player cannot afford it
	 */
	public static boolean spendStamina(ServerPlayer player, double baseCost) {
		double percent = channel(player, StatChannel.STAMINA_COST_PERCENT);
		double cost = Math.max(0.0, baseCost * (1.0 + percent));
		Pool pool = pool(player);
		if (pool.stamina < cost) {
			return false;
		}
		pool.stamina -= cost;
		pool.staminaReadyAt = gameTime(player) + staminaDelayTicks(player);
		// G2 「耐力重置量」: an action refunds a flat amount immediately.
		double refund = channel(player, StatChannel.STAMINA_RESET_FLAT);
		if (refund > 0) {
			pool.stamina = Math.min(pool.staminaMax, pool.stamina + refund);
		}
		return true;
	}

	public static long staminaDelayTicks(ServerPlayer player) {
		double percent = channel(player, StatChannel.STAMINA_RESET_DELAY_PERCENT);
		double flat = channel(player, StatChannel.STAMINA_RESET_DELAY_FLAT);
		double seconds = Math.max(0.1,
				config().baseStaminaDelaySeconds() * (1.0 + percent) + flat);
		return Math.round(seconds * 20.0);
	}

	public static long shieldDelayTicks(ServerPlayer player) {
		double percent = channel(player, StatChannel.SHIELD_RESET_DELAY_PERCENT);
		double flat = channel(player, StatChannel.SHIELD_RESET_DELAY_FLAT);
		double seconds = Math.max(0.5,
				config().baseShieldDelaySeconds() * (1.0 + percent) + flat);
		return Math.round(seconds * 20.0);
	}

	// ---- damage ----

	/**
	 * Spends shield pool units.
	 *
	 * <p>The shield is the first layer of {@link DamagePipeline}; it no longer
	 * touches pain, because the pain bar only counts damage that reaches the plate
	 * or the body. Damage the shield ate never triggers a dodge either — the
	 * ordering lives in the pipeline, this method only pays the bill.
	 */
	public static void spendShield(ServerPlayer player, double units) {
		if (units <= 0) {
			return;
		}
		Pool pool = pool(player);
		pool.shield = Math.max(0.0, pool.shield - units);
		pool.shieldReadyAt = gameTime(player) + shieldDelayTicks(player);
	}

	/** Adds deferred damage to the pain bar, never past its capacity. */
	public static double addPain(ServerPlayer player, double amount) {
		if (amount <= 0) {
			return 0.0;
		}
		Pool pool = pool(player);
		pool.painMax = painCapacity(player);
		double room = Math.max(0.0, pool.painMax - pool.pain);
		double added = Math.min(room, amount);
		pool.pain += added;
		// Engage the stagger here, not in tick(): the bar starts draining on the same
		// tick it fills, so a full-bar check after the drain would never fire.
		if (pool.pain >= pool.painMax - 1e-6) {
			STUNNED.add(player.getUUID());
		}
		return added;
	}

	/** True when the pain bar is full: the player is stunned until it drains. */
	public static boolean painOverflowing(ServerPlayer player) {
		Pool pool = pool(player);
		return pool.painMax > 0 && pool.pain >= pool.painMax - 1e-6;
	}

	/** Turns the pain bar into real damage over time. */
	public static void drainPain(ServerPlayer player, double amount) {
		Pool pool = pool(player);
		double before = pool.pain;
		pool.pain = Math.max(0.0, pool.pain - amount);
		double released = before - pool.pain;
		if (released > 0) {
			player.setHealth(Math.max(0.0f, player.getHealth() - (float) released));
		}
	}

	// ---- lifecycle ----

	/** Advances regen. Called once per server tick per player. */
	public static void tick(ServerPlayer player) {
		Pool pool = pool(player);
		long now = gameTime(player);
		double seconds = 1.0 / 20.0;

		// Capacities track stats and (for stamina) the hunger snapshot.
		pool.staminaMax = staminaCapacity(player);
		pool.stamina = Math.min(pool.stamina, pool.staminaMax);
		pool.shieldMax = shieldCapacity(player);
		pool.shield = Math.min(pool.shield, pool.shieldMax);
		pool.painMax = painCapacity(player);
		pool.pain = Math.min(pool.pain, pool.painMax);

		if (now >= pool.staminaReadyAt && pool.stamina < pool.staminaMax) {
			pool.stamina = Math.min(pool.staminaMax,
					pool.stamina + StatMath.scale(config().staminaRegenPerSecond(),
							channel(player, StatChannel.STAMINA_REGEN_PERCENT)) * seconds);
		}
		if (now >= pool.shieldReadyAt && pool.shield < pool.shieldMax) {
			pool.shield = Math.min(pool.shieldMax,
					pool.shield + config().shieldRegenPerSecond() * seconds);
		}
		if (pool.pain > 0) {
			double delay = channel(player, StatChannel.PAIN_DECAY_DELAY_PERCENT);
			// A positive delay stat slows the drain; the rate itself is a constant.
			double rate = config().painDecayPerSecond() * Math.max(0.1, 1.0 + delay);
			drainPain(player, rate * seconds);
		}
		updatePainStun(player);
	}

	/**
	 * Keeps the stagger flag and its movement penalty in sync with the pain bar.
	 *
	 * <p>The bar is the source of truth with one piece of hysteresis: it engages at
	 * full and releases once it has drained below
	 * {@link #PAIN_STUN_RELEASE_FRACTION}. Without the hysteresis the stun would be
	 * over on the next tick, because the bar starts draining immediately.
	 */
	private static void updatePainStun(ServerPlayer player) {
		Pool pool = pool(player);
		UUID id = player.getUUID();
		// Engage happens in addPain(); this only releases once the bar has drained
		// below the release fraction.
		if (STUNNED.contains(id)
				&& pool.pain <= pool.painMax * config().painStunReleaseFraction()) {
			STUNNED.remove(id);
		}

		var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		if (speed == null) {
			return;
		}
		var modifierId = dev.g2xmc.G2xmc.id("pain/stun");
		if (STUNNED.contains(id)) {
			speed.addOrUpdateTransientModifier(
					new net.minecraft.world.entity.ai.attributes.AttributeModifier(modifierId,
							config().painStunMovePenalty(),
							net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else {
			speed.removeModifier(modifierId);
		}
	}

	/** True while the player is staggered and cannot fire. */
	public static boolean isStunned(ServerPlayer player) {
		return STUNNED.contains(player.getUUID());
	}

	/**
	 * Fills every pool (login, respawn, entering combat).
	 *
	 * <p>Security audit SEC-02: entering combat refills stamina, shield and plate,
	 * so a player could leave and immediately re-enter to refill mid-fight. The
	 * session exit already stops the duplicate-enter case; this adds the gap case.
	 * When the player re-enters within {@link CombatSession#REENTRY_COOLDOWN_TICKS}
	 * of leaving, the pools keep whatever they had instead of refilling, so the
	 * leave/re-enter trick buys nothing. A cooldown longer than the fight itself
	 * (30 s) means the exploit costs more time than just waiting for regen.
	 *
	 * @param fresh {@code true} for a login or respawn (always refill),
	 *              {@code false} for entering combat
	 */
	public static void refill(ServerPlayer player, boolean fresh) {
		Pool pool = pool(player);
		// The exit dropped the old pool, so pool(player) is a fresh full one; the
		// carried numbers are what the player actually had. Take them from CARRIED
		// rather than from the pool, which is why this cannot just read pool.stamina
		// (security audit SEC-02).
		Carried carried = (!fresh && CombatSession.withinReentryCooldown(player))
				? CARRIED.remove(player.getUUID())
				: null;
		if (carried == null) {
			CARRIED.remove(player.getUUID());
		}
		double staminaBefore = carried != null ? carried.stamina() : pool.stamina;
		boolean keepConsumed = carried != null;

		pool.staminaMax = staminaCapacity(player);
		pool.shieldMax = shieldCapacity(player);
		pool.painMax = painCapacity(player);

		// Pain always clears: it is a deferral buffer, not a resource the player
		// banks, and carrying a full bar into a new session would stun them on
		// entry.
		pool.pain = 0;
		STUNNED.remove(player.getUUID());

		if (keepConsumed) {
			// Clamp to the (possibly changed) cap without topping up, and keep the delays
			// the player had already earned: a quick re-entry must not clear a recovery
			// wait caused by spending stamina or taking a hit (issue #38 ruling).
			pool.stamina = Math.min(staminaBefore, pool.staminaMax);
			pool.staminaReadyAt = carried.staminaReadyAt();
			pool.shieldReadyAt = carried.shieldReadyAt();
		} else if (!fresh) {
			// Issue #38: a fresh fight starts with stamina set by the current saturation
			// fraction of the effective cap. Entering combat does not hand out a full bar.
			pool.stamina = pool.staminaMax * CombatSession.saturationFraction(player);
		} else {
			pool.stamina = pool.staminaMax;
		}
		if (fresh) {
			pool.shield = pool.shieldMax;
		} else {
			// Issue #38: shield always starts at zero; on a fresh entry the entry-triggered
			// delay is skipped so it can begin recovering immediately, but nothing is granted
			// for free. A quick re-entry kept the delays above.
			pool.shield = 0.0;
			if (!keepConsumed) {
				long now = gameTime(player);
				pool.staminaReadyAt = now;
				pool.shieldReadyAt = now;
			}
		}
	}

	/** Convenience for login/respawn paths that always want a full set of bars. */
	public static void refillFresh(ServerPlayer player) {
		refill(player, true);
	}

	/**
	 * Ends the player's combat pools and removes the effects they put on the entity.
	 *
	 * <p>The stagger is a movement modifier on the <em>entity</em>, so dropping the
	 * UUID entry alone leaves a −60% slow behind: the only code that removed it was
	 * the per-tick pass, which stops running the moment the player leaves combat.
	 * This is why the exit path must remove modifiers, not just clear tables.
	 */
	/**
	 * Ends the player's combat pools and removes the effects they put on the entity.
	 *
	 * @param manual {@code true} for a leave the player chose; only then is the bar
	 *               carried into a quick re-entry (review of SEC-02). A disconnect
	 *               or respawn drops it, so the next session starts full.
	 */
	public static int exit(ServerPlayer player, boolean manual) {
		var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.removeModifier(dev.g2xmc.G2xmc.id("pain/stun"));
		}
		STUNNED.remove(player.getUUID());
		Pool pool = POOLS.get(player.getUUID());
		if (pool != null && manual) {
			// Security audit SEC-02: keep what was consumed, so re-entering inside
			// the cooldown cannot be turned into a free refill. Stored separately
			// because the pool itself is dropped here. The recovery delays come along:
			// a quick re-entry must not clear waits earned by spending or by damage
			// (issue #38 ruling).
			CARRIED.put(player.getUUID(), new Carried(
					pool.stamina, pool.staminaReadyAt, pool.shieldReadyAt));
		}
		return POOLS.remove(player.getUUID()) == null ? 0 : 1;
	}

	public static int clear(UUID player) {
		STUNNED.remove(player);
		CARRIED.remove(player);
		return POOLS.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = POOLS.size();
		POOLS.clear();
		STUNNED.clear();
		// The carried values are session state too: leaving them would let a new
		// world start with a stale "you are still in cooldown" carry (review SEC-02).
		CARRIED.clear();
		return dropped;
	}

	private static long gameTime(ServerPlayer player) {
		return player.level().getGameTime();
	}
}
