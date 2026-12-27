package dev.g2xmc.combat;

import dev.g2xmc.talent.TalentActions;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.ShieldGenerator;
import dev.g2xmc.equipment.ShieldRules;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.KitTools;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import dev.g2xmc.talent.TalentModifiers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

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
 * <p>Formal chest plates store their remaining capacity on the item itself.
 * The plate column below covers the vanilla fallback pool only.
 * <table>
 *   <caption>What survives each kind of session end</caption>
 *   <tr><th>Event</th><th>stamina / shield</th><th>vanilla armour plate</th><th>pain</th>
 *       <th>fire-rate gate</th></tr>
 *   <tr><td>manual exit, re-enter within 30 s</td>
 *       <td>stamina kept (clamped); shield always 0 on entry; earned recovery delays kept</td>
 *       <td>kept as-is</td>
 *       <td>cleared (temporary stagger meter)</td><td>cleared</td></tr>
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
 * <p>Pain is deliberately never carried. It is a temporary stagger meter,
 * and a player who left with a full bar would otherwise be stunned the instant
 * they came back. The fire-rate gate is per session so a rate limit cannot be
 * inherited across a disconnect.
 *
 * <p>Tuning constants live here because they are system parameters, not per-point
 * gains; the per-point gains are in {@code stats.json}.
 */
public final class CombatResources {
	public static final double BASE_STAMINA = 100.0;
	public static final double STAMINA_REGEN_PER_SECOND = 12.0;
	public static final double BASE_STAMINA_DELAY_SECONDS = 1.2;
	public static final double ROLL_COST = 15.0;
	public static final double SLIDE_COST = 10.0;
	public static final double SPRINT_COST_PER_SECOND = 6.0;
	/** Fraction of the stamina cap required before sprinting can resume after exhaustion. */
	public static final double SPRINT_RECOVERY_FRACTION = 0.10;

	public static final double SHIELD_REGEN_PER_SECOND = 2.0;
	public static final double BASE_SHIELD_DELAY_SECONDS = 5.0;
	public static final double SHIELD_ARC_DEGREES = 120.0;

	public static final double PAIN_CAP_FRACTION = 0.50;
	public static final double PAIN_DECAY_PER_SECOND = 2.0;
	public static final double PAIN_STUN_MOVE_PENALTY = -0.6;
	public static final double PAIN_STUN_RELEASE_FRACTION = 0.5;

	private static final class Pool {
		double stamina;
		double staminaMax;
		long staminaReadyAt;
		double shield;
		double shieldMax;
		long shieldReadyAt;
		boolean shieldActive;
		int shieldModelId;
		double pain;
		int painDelayTicks;
		double painMax;
	}

	private static final Map<UUID, Pool> POOLS = new HashMap<>();

	private record Carried(double stamina, long staminaReadyAt, long shieldReadyAt, int shieldModelId) {
	}

	private static final Map<UUID, Carried> CARRIED = new HashMap<>();
	private static final java.util.Set<UUID> STUNNED = new java.util.HashSet<>();
	private static final java.util.Set<UUID> SPRINT_EXHAUSTED = new java.util.HashSet<>();
	private static final Map<UUID, Vec3> SPRINT_LAST_POS = new HashMap<>();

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
			pool.shieldMax = shieldCapacity(player);
			pool.shield = 0.0;
			pool.shieldActive = ShieldGenerator.isActive(player);
			pool.shieldModelId = ShieldGenerator.installedModelId(player);
			if (pool.shieldActive) pool.shieldReadyAt = gameTime(player) + shieldDelayTicks(player);
			pool.painMax = painCapacity(player);
			return pool;
		});
	}

	private static double channel(ServerPlayer player, StatChannel channel) {
		CharacterState state = Profiles.get(player).current();
		return StatMath.channel(EffectiveStats.of(player, state), channel)
				+ TalentModifiers.equippedValue(player, state, channel);
	}

	/**
	 * Stat-granted stamina, before the hunger multiplier.
	 *
	 * <p>The hunger scaling is applied by {@link #staminaCapacity} because it
	 * changes with the combat session, while this part only changes with stats.
	 */
	public static double baseStaminaCapacity(ServerPlayer player) {
		double flat = Math.max(0.0, config().baseStamina()
				+ channel(player, StatChannel.STAMINA_MAX_FLAT));
		return flat * Math.max(0.0, 1.0 + GearBonus.value(player, 36) + channel(player, StatChannel.STAMINA_MAX_PERCENT));
	}

	/** Stamina cap for this player right now, hunger-scaled while in combat. */
	public static double staminaCapacity(ServerPlayer player) {
		return baseStaminaCapacity(player) * CombatSession.staminaMultiplier(player);
	}

	public static double shieldCapacity(ServerPlayer player) {
		if (!ShieldGenerator.isInstalled(player)) {
			return 0.0;
		}
		double flat = channel(player, StatChannel.SHIELD_FLAT);
		if (dev.g2xmc.equipment.GearSlots.hasBackpack(player)) {
			flat += dev.g2xmc.equipment.GearChannels.SHIELD_SCALE
					* TalentModifiers.effect(player, "S_05_shield_max_gain_bag_equip_only");
		}
		double percent = channel(player, StatChannel.SHIELD_CAPACITY_PERCENT) + .35 * TalentActions.rank(player, 86);
		return Math.max(0.0, flat * Math.max(0.0, 1.0 + percent));
	}

	public static double shieldArcDegrees(ServerPlayer player) {
		double extra = ShieldGenerator.isInstalled(player)
				? channel(player, StatChannel.SHIELD_ANGLE_DEGREES)
						+ 15 * TalentActions.rank(player, 57) - 30 * TalentActions.rank(player, 86)
						+ (Profiles.get(player).current().talentLevel("survival_122") > 0 ? 30.0 : 0.0)
				: 0.0;
		return Math.max(0.0, Math.min(360.0, config().shieldArcDegrees() + extra));
	}

	public static double painCapacity(ServerPlayer player) {
		double flat = player.getMaxHealth() * config().painCapFraction()
				+ channel(player, StatChannel.PAIN_MAX_FLAT)
				+ GearBonus.value(player, 40);
		return Math.max(0.0, flat * Math.max(0.0, 1.0 + GearBonus.value(player, 41) + channel(player, StatChannel.PAIN_MAX_PERCENT) - .10 * TalentActions.rank(player, 51)));
	}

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
		Pool pool = pool(player);
		syncShield(player, pool);
		return pool.shield;
	}

	public static double shieldMax(ServerPlayer player) {
		Pool pool = pool(player);
		syncShield(player, pool);
		return pool.shieldMax;
	}

	public static boolean shieldEnabled(ServerPlayer player) {
		Pool pool = pool(player);
		return syncShield(player, pool);
	}

	public static long shieldReadyAt(ServerPlayer player) {
		Pool pool = pool(player);
		syncShield(player, pool);
		return pool.shieldReadyAt;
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
		syncShield(player, pool);
		return pool.shieldMax <= 0 ? 0.0 : pool.shield / pool.shieldMax;
	}

	public static double painFraction(ServerPlayer player) {
		Pool pool = pool(player);
		return pool.painMax <= 0 ? 0.0 : pool.pain / pool.painMax;
	}

	/**
	 * Spends stamina.
	 *
	 * @return {@code false} (and no charge) when the player cannot afford it
	 */
	public static void restoreStamina(ServerPlayer player, double amount) {
		if (!Double.isFinite(amount) || amount <= 0) return;
		Pool pool = pool(player);
		pool.stamina = Math.min(pool.staminaMax, pool.stamina + amount);
	}

	public static boolean spendStamina(ServerPlayer player, double baseCost) {
		return spendStamina(player, baseCost, 0.0);
	}

	static boolean spendStamina(ServerPlayer player, double baseCost, double actionBonus) {
		if ((dev.g2xmc.skill.TenKit.keepsStaminaFull(player) || TalentActions.active(player, 50, "adrenaline"))) {
			Pool pool = pool(player);
			pool.stamina = pool.staminaMax;
			return true;
		}
		double percent = channel(player, StatChannel.STAMINA_COST_PERCENT) + actionBonus - TalentActions.staminaDiscount(player);
		double cost = Math.max(0.0, baseCost * (1.0 + percent));
		Pool pool = pool(player);
		if (pool.stamina < cost) {
			return false;
		}
		pool.stamina -= cost;
		pool.staminaReadyAt = gameTime(player) + staminaDelayTicks(player);
		double refund = channel(player, StatChannel.STAMINA_RESET_FLAT);
		if (refund > 0) {
			pool.stamina = Math.min(pool.staminaMax, pool.stamina + refund);
		}
		return true;
	}

	/** True while sprinting is locked out after the stamina bar emptied. */
	public static boolean sprintExhausted(ServerPlayer player) {
		return SPRINT_EXHAUSTED.contains(player.getUUID());
	}

	/**
	 * Whether a sprint-start request must be refused in combat. Outside combat
	 * vanilla sprinting is untouched.
	 */
	public static boolean refusesSprint(ServerPlayer player) {
		if (player == null || !CombatState.isActive(player.getUUID())) {
			return false;
		}
		Pool pool = pool(player);
		UUID id = player.getUUID();
		if (SPRINT_EXHAUSTED.contains(id)) {
			if (pool.stamina >= sprintRecoveryThreshold(pool)) {
				SPRINT_EXHAUSTED.remove(id);
			} else {
				return true;
			}
		}
		if (pool.stamina <= 0.0) {
			SPRINT_EXHAUSTED.add(id);
			return true;
		}
		return false;
	}

	private static double sprintRecoveryThreshold(Pool pool) {
		if (pool.staminaMax <= 0.0) {
			return 0.0;
		}
		return Math.min(pool.staminaMax, Math.max(1.0, pool.staminaMax * SPRINT_RECOVERY_FRACTION));
	}

	private static void tickSprint(ServerPlayer player, Pool pool, long now, double seconds) {
		UUID id = player.getUUID();
		if (!CombatState.isActive(id)) {
			SPRINT_EXHAUSTED.remove(id);
			SPRINT_LAST_POS.remove(id);
			return;
		}
		Vec3 last = SPRINT_LAST_POS.put(id, player.position());
		if (SPRINT_EXHAUSTED.contains(id)) {
			if (pool.stamina >= sprintRecoveryThreshold(pool)) {
				SPRINT_EXHAUSTED.remove(id);
			} else {
				if (player.isSprinting()) {
					player.setSprinting(false);
				}
				return;
			}
		}
		if (!player.isSprinting()) {
			return;
		}
		if (pool.stamina <= 0.0) {
			SPRINT_EXHAUSTED.add(id);
			player.setSprinting(false);
			return;
		}
		if (player.isPassenger() || !player.isAlive() || player.isSpectator()
				|| Downed.isDowned(player) || SlideState.busy(player) || TacticalVault.busy(player)) {
			return;
		}
		if (!isMovingHorizontally(player, last)) {
			return;
		}
		if ((dev.g2xmc.skill.TenKit.keepsStaminaFull(player) || TalentActions.active(player, 50, "adrenaline"))) {
			pool.stamina = pool.staminaMax;
			return;
		}
		double cost = Math.max(0.0, SPRINT_COST_PER_SECOND
				* (1.0 + channel(player, StatChannel.STAMINA_COST_PERCENT) - TalentActions.staminaDiscount(player)) * seconds);
		if (cost > 0.0) {
			pool.stamina = Math.max(0.0, pool.stamina - cost);
			pool.staminaReadyAt = now + staminaDelayTicks(player);
		}
		if (pool.stamina <= 0.0) {
			SPRINT_EXHAUSTED.add(id);
			player.setSprinting(false);
		}
	}

	private static boolean isMovingHorizontally(ServerPlayer player, Vec3 last) {
		if (player.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4) {
			return true;
		}
		if (last == null) {
			return false;
		}
		double dx = player.getX() - last.x;
		double dz = player.getZ() - last.z;
		return dx * dx + dz * dz > 1.0E-4;
	}

	public static long staminaDelayTicks(ServerPlayer player) {
		double percent = channel(player, StatChannel.STAMINA_RESET_DELAY_PERCENT);
		double secondsDelta = GearBonus.value(player, 37) + channel(player, StatChannel.STAMINA_RESET_DELAY_FLAT);
		double seconds = Math.max(0.1,
				config().baseStaminaDelaySeconds() * (1.0 + percent) + secondsDelta
						- (TalentActions.rank(player, 92) > 0 && dev.g2xmc.equipment.ArmorPlates.hasWorn(player)
						&& TalentActions.plateRatio(player) < 1 ? .4 * TalentActions.rank(player, 92) : 0));
		return Math.round(seconds * 20.0 * dev.g2xmc.skill.MmjKit.staminaDelayMultiplier(player));
	}

	public static double staminaRegenPerSecond(ServerPlayer player) {
		return Math.max(0.0,
				config().staminaRegenPerSecond() * (1.0 + GearBonus.value(player, 38) + channel(player, StatChannel.STAMINA_REGEN_PERCENT)));
	}

	public static double effectiveStaminaRegenPerSecond(ServerPlayer player) {
		double base = staminaRegenPerSecond(player);
		String id = dev.g2xmc.player.Profiles.get(player).active;
		if (id.equals("aya")) return dev.g2xmc.skill.AyaKit.staminaRegen(player, base);
		if (id.equals("yuk")) return base * (1.0 + dev.g2xmc.skill.YukKit.staminaRegenBonus(player));
		if ((id.equals("mmj") || id.equals("nue"))
				&& player.level() instanceof net.minecraft.server.level.ServerLevel level
				&& dev.g2xmc.world.PatrolSpawner.isPatrolNight(level) && level.canSeeSky(player.blockPosition())) {
			return base * 1.25;
		}
		return base;
	}

	public static double shieldRegenPerSecond(ServerPlayer player) {
		int rank = Profiles.get(player).current().talentLevel("survival_009");
		double sky = rank > 0 && player.level().dimensionType().hasSkyLight()
				&& player.level().canSeeSky(player.blockPosition()) ? .20 * rank : 0;
		return Math.max(0.0,
				config().shieldRegenPerSecond() * (1.0 + GearBonus.value(player, 52) + sky + TalentActions.armorRecharge(player)));
	}

	public static long shieldDelayTicks(ServerPlayer player) {
		return shieldDelayTicks(player, ShieldRules.ruleFor(player).rechargeDelaySeconds());
	}

	public static long shieldDelayTicks(ServerPlayer player, Double rechargeDelaySeconds) {
		double base = config().baseShieldDelaySeconds();
		double percent = channel(player, StatChannel.SHIELD_RESET_DELAY_PERCENT);
		double secondsDelta = channel(player, StatChannel.SHIELD_RESET_DELAY_SECONDS)
				+ channel(player, StatChannel.SHIELD_RESET_DELAY_FLAT);
		return shieldDelayTicks(rechargeDelaySeconds, base, percent, secondsDelta);
	}

	/** Explicit zero seconds bypasses the 0.5 second floor and every modifier. */
	public static long shieldDelayTicks(double baseSeconds, double percent, double secondsDelta) {
		return shieldDelayTicks(baseSeconds, baseSeconds, percent, secondsDelta);
	}

	public static long shieldDelayTicks(Double override, double fallback, double percent, double secondsDelta) {
		if (override != null && override == 0.0) return 0L;
		double base = override == null ? fallback : override;
		double seconds = Math.max(0.5, base * (1.0 + percent) + secondsDelta);
		return Math.round(seconds * 20.0);
	}

	private static boolean syncShield(ServerPlayer player, Pool pool) {
		boolean active = ShieldGenerator.isActive(player);
		long now = gameTime(player);
		if (!active) {
			if (pool.shieldActive) {
				pool.shield = 0.0;
				pool.shieldMax = 0.0;
				pool.shieldReadyAt = now + shieldDelayTicks(player);
			}
			pool.shieldActive = false;
			pool.shieldModelId = 0;
			pool.shield = 0.0;
			pool.shieldMax = 0.0;
			return false;
		}
		int modelId = ShieldGenerator.installedModelId(player);
		if (!pool.shieldActive) {
			pool.shieldActive = true;
			pool.shield = 0.0;
			pool.shieldMax = shieldCapacity(player);
			pool.shieldModelId = modelId;
			pool.shieldReadyAt = now + shieldDelayTicks(player);
		} else if (pool.shieldModelId != modelId) {
			pool.shieldModelId = modelId;
			pool.shieldMax = shieldCapacity(player);
			pool.shield = Math.min(pool.shield, pool.shieldMax);
			long delay = shieldDelayTicks(player);
			pool.shieldReadyAt = delay <= 0L ? now : now + delay;
		}
		return true;
	}

	/**
	 * Spends shield pool units.
	 *
	 * <p>The shield is the first layer of {@link DamagePipeline}; it no longer
	 * touches pain, because the pain bar only counts damage that reaches the plate
	 * or the body. Damage the shield ate never triggers a dodge either — the
	 * ordering lives in the pipeline, this method only pays the bill.
	 */
	static void divertShield(ServerPlayer player, double units) {
		if (units > 0 && Double.isFinite(units) && shield(player) > 0) {
			Pool pool = pool(player);
			pool.shield = Math.max(0, pool.shield - units);
		}
	}

	public static void spendShield(ServerPlayer player, double units) {
		if (!Double.isFinite(units) || units <= 0.0) {
			return;
		}
		Pool pool = pool(player);
		if (!syncShield(player, pool)) {
			return;
		}
		double spent = Math.min(pool.shield, units);
		if (spent <= 0.0) {
			return;
		}
		pool.shield = Math.max(0.0, pool.shield - spent);
		pool.shieldReadyAt = gameTime(player) + shieldDelayTicks(player);
	}

	/** Adds stagger buildup to the pain bar, never past its capacity. */
	public static double addPain(ServerPlayer player, double amount) {
		if (amount <= 0) {
			return 0.0;
		}
		Pool pool = pool(player);
		pool.painMax = painCapacity(player);
		double room = Math.max(0.0, pool.painMax - pool.pain);
		double added = Math.min(room, amount);
		pool.pain += added;
		if (KitTools.is(player, "mmj")) {
			pool.painDelayTicks = Math.clamp((int) Math.round(KitTools.tune("mmj.guard.painDelayTicks", 20)), 0, 1200);
		}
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

	/** Recovery never deducts health, even after Iron Wall releases or overflows. */
	public static void drainPain(ServerPlayer player, double amount) {
		if (!Double.isFinite(amount) || amount <= 0) return;
		Pool pool = pool(player);
		pool.pain = Math.max(0.0, pool.pain - amount);
	}

	/** Advances regen. Called once per server tick per player. */
	public static void tick(ServerPlayer player) {
		Pool pool = pool(player);
		long now = gameTime(player);
		double seconds = 1.0 / 20.0;

		pool.staminaMax = staminaCapacity(player);
		pool.stamina = (dev.g2xmc.skill.TenKit.keepsStaminaFull(player) || TalentActions.active(player, 50, "adrenaline")) ? pool.staminaMax
				: Math.min(pool.stamina, pool.staminaMax);
		tickSprint(player, pool, now, seconds);
		boolean shieldActive = syncShield(player, pool);
		if (shieldActive) {
			pool.shieldMax = shieldCapacity(player);
			pool.shield = Math.min(pool.shield, pool.shieldMax);
		} else {
			pool.shieldMax = 0.0;
			pool.shield = 0.0;
		}
		pool.painMax = painCapacity(player);
		pool.pain = Math.min(pool.pain, pool.painMax);

		if (now >= pool.staminaReadyAt && pool.stamina < pool.staminaMax) {
			pool.stamina = Math.min(pool.staminaMax,
					pool.stamina + effectiveStaminaRegenPerSecond(player) * seconds);
		}
		if (shieldActive && now >= pool.shieldReadyAt && pool.shield < pool.shieldMax) {
			pool.shield = Math.min(pool.shieldMax,
					pool.shield + shieldRegenPerSecond(player) * seconds);
		}
		// Each impact restarts the quiet interval. Holding the shield does not.
		if (pool.painDelayTicks > 0) {
			pool.painDelayTicks--;
		} else if (pool.pain > 0) {
			double delay = channel(player, StatChannel.PAIN_DECAY_DELAY_PERCENT);
			if (CombatState.isActive(player.getUUID()) && KitTools.is(player, "aya")) {
				delay = dev.g2xmc.skill.AyaKit.painDelay(player, delay);
			}
			// After the quiet interval, express the signed seconds against a full bar,
			// retaining the same 10% minimum interval as equipment channel 42.
			double base = config().painDecayPerSecond();
			if (pool.painMax > 0) {
				delay += TalentModifiers.effect(player, "s07_resistence_reset_delay_gain") * base / pool.painMax;
			}
			double rate = painRecoveryRate(base, delay);
			drainPain(player, rate * seconds);
		}
		updatePainStun(player);
	}

	/** Channel 42 scales the interval. A shorter interval drains more pain per second. */
	public static double painRecoveryRate(double base, double delay) {
		return base / Math.max(0.1, 1.0 + delay);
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
		SPRINT_EXHAUSTED.remove(player.getUUID());
		SPRINT_LAST_POS.remove(player.getUUID());
		boolean shieldActive = syncShield(player, pool);
		Carried carried = (!fresh && CombatSession.withinReentryCooldown(player))
				? CARRIED.remove(player.getUUID())
				: null;
		if (carried == null) {
			CARRIED.remove(player.getUUID());
		}
		double staminaBefore = carried != null ? carried.stamina() : pool.stamina;
		boolean keepConsumed = carried != null;

		pool.staminaMax = staminaCapacity(player);
		pool.shieldMax = shieldActive ? shieldCapacity(player) : 0.0;
		pool.painMax = painCapacity(player);
		pool.pain = 0;
		pool.painDelayTicks = 0;
		STUNNED.remove(player.getUUID());

		long now = gameTime(player);
		if (keepConsumed) {
			pool.stamina = Math.min(staminaBefore, pool.staminaMax);
			pool.staminaReadyAt = carried.staminaReadyAt();
			if (carried.shieldModelId() == pool.shieldModelId) {
				pool.shieldReadyAt = carried.shieldReadyAt();
			} else {
				long delay = shieldActive ? shieldDelayTicks(player) : 0L;
				pool.shieldReadyAt = delay <= 0L ? now : now + delay;
			}
		} else if (!fresh) {
			pool.stamina = pool.staminaMax * CombatSession.saturationFraction(player);
		} else {
			pool.stamina = pool.staminaMax;
		}
		if (fresh) {
			pool.shield = shieldActive ? pool.shieldMax : 0.0;
		} else {
			pool.shield = 0.0;
			if (!keepConsumed) {
				pool.staminaReadyAt = now;
				pool.shieldReadyAt = shieldActive ? now + shieldDelayTicks(player) : now;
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
		SPRINT_EXHAUSTED.remove(player.getUUID());
		SPRINT_LAST_POS.remove(player.getUUID());
		Pool pool = POOLS.get(player.getUUID());
		if (pool != null && manual) {
			CARRIED.put(player.getUUID(), new Carried(
					pool.stamina, pool.staminaReadyAt, pool.shieldReadyAt, pool.shieldModelId));
		}
		return POOLS.remove(player.getUUID()) == null ? 0 : 1;
	}

	public static int clear(UUID player) {
		STUNNED.remove(player);
		SPRINT_EXHAUSTED.remove(player);
		SPRINT_LAST_POS.remove(player);
		CARRIED.remove(player);
		return POOLS.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = POOLS.size();
		POOLS.clear();
		STUNNED.clear();
		SPRINT_EXHAUSTED.clear();
		SPRINT_LAST_POS.clear();
		CARRIED.clear();
		return dropped;
	}

	private static long gameTime(ServerPlayer player) {
		return player.level().getGameTime();
	}
}
