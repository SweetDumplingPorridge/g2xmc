package dev.g2xmc.skill;

import dev.g2xmc.talent.TalentActions;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.equipment.EquipmentSetBonuses;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import dev.g2xmc.talent.TalentModifiers;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-side numeric channels for active skills and ultimates.
 *
 * <p>The base damage constants are the existing Minecraft slice values used by
 * {@link SkillExecutor}; the decoded character formulas stay in their own data
 * and are not substituted here.
 *
 * <p>Active skills and ultimates read separate buckets:
 * <ul>
 *   <li>active: {@link StatChannel#SKILL_DAMAGE_PERCENT} and
 *       {@link StatChannel#SKILL_COOLDOWN_PERCENT};</li>
 *   <li>ultimate: {@link StatChannel#ULT_DAMAGE_PERCENT} (battle_114's
 *       {@code S_18_U_skill_damage_gain}) and
 *       {@link StatChannel#ULT_COOLDOWN_PERCENT} (POW, equipment channel 45,
 *       support_123's {@code S_18_U_skill_CD_gain} and set rules).</li>
 * </ul>
 * The decoded talent table keeps skill and ultimate damage as separate keys, so
 * one cast applies exactly one bucket. POW feeds the ultimate cooldown channel
 * only; the per-character formulas already carry their own stat scaling.
 *
 * <p>A {@link Modifiers} snapshot is resolved once per cast. The executor passes
 * that same snapshot to every target and to the cooldown write, so no channel is
 * summed or applied twice.
 */
public final class SkillChannels {

	/** Decoded POW skill-cooldown floor: total reduction is capped at 80 percent. */
	public static final double MIN_COOLDOWN_MULTIPLIER = 0.2;
	/** Cooldown bonuses cannot make a cooldown longer than its base. */
	public static final double MAX_COOLDOWN_MULTIPLIER = 1.0;

	/** support_048: accumulated damage per 1% ultimate-cooldown cut, by level. */
	private static final double[] PAIN_COOLDOWN_THRESHOLDS = {500.0, 400.0, 300.0};
	/** survival_103: 10 seconds of recovery after a successful ultimate. */
	public static final int AFTERMATH_DURATION_TICKS = 200;
	/** survival_103: the buff cannot retrigger more often than every 2 minutes. */
	public static final int AFTERMATH_MINIMUM_COOLDOWN_TICKS = 2400;
	/** survival_103: one recovery pulse every second. */
	public static final int AFTERMATH_RECOVERY_INTERVAL_TICKS = 20;
	/** support_048 talent id. */
	public static final String PAIN_COOLDOWN_TALENT_ID = "support_048";
	/** survival_103 talent id. */
	public static final String AFTERMATH_TALENT_ID = "survival_103";
	/** SkillTimers key for the survival_103 trigger cooldown. */
	public static final String AFTERMATH_COOLDOWN_ID = "survival_103_aftermath";

	private static final class TalentState {
		double painDamage;
		String painCharacter;
		long aftermathUntil;
		int aftermathLevel;
		long nextRecoveryAt;
	}

	private static final Map<UUID, TalentState> STATES = new HashMap<>();

	public record Modifiers(double damageBonus, double cooldownBonus,
			double ultimateDamageBonus, double ultimateCooldownBonus) {
		public Modifiers {
			damageBonus = finiteOrZero(damageBonus);
			cooldownBonus = finiteOrZero(cooldownBonus);
			ultimateDamageBonus = finiteOrZero(ultimateDamageBonus);
			ultimateCooldownBonus = finiteOrZero(ultimateCooldownBonus);
		}

		/** Active-skill-only snapshot; ultimates stay unmodified. */
		public Modifiers(double damageBonus, double cooldownBonus) {
			this(damageBonus, cooldownBonus, 0.0, 0.0);
		}

		/** Applies the active-skill damage channel once to the unmodified base. */
		public float damage(float baseDamage) {
			return scaledDamage(baseDamage, damageBonus);
		}

		/** Applies the ultimate damage channel once to the unmodified base. */
		public float ultimateDamage(float baseDamage) {
			return scaledDamage(baseDamage, ultimateDamageBonus);
		}

		/** Applies the active-skill cooldown channel once and returns at least one tick. */
		public int cooldownTicks(int baseCooldownTicks) {
			return scaledCooldown(baseCooldownTicks, cooldownBonus);
		}

		/** Applies the ultimate cooldown channel once and returns at least one tick. */
		public int ultimateCooldownTicks(int baseCooldownTicks) {
			return scaledCooldown(baseCooldownTicks, ultimateCooldownBonus);
		}

		private float scaledDamage(float baseDamage, double bonus) {
			if (baseDamage <= 0.0f) {
				return 0.0f;
			}
			double configuredCap = GameplayData.statRules().graduationTargets().skillDamageMultiplier();
			double cap = Math.max(1.0, configuredCap);
			double multiplier = clamp(1.0 + bonus, 0.0, cap);
			return (float) (baseDamage * multiplier);
		}

		private int scaledCooldown(int baseCooldownTicks, double bonus) {
			if (baseCooldownTicks <= 0) {
				return 0;
			}
			double multiplier = clamp(1.0 + bonus,
					MIN_COOLDOWN_MULTIPLIER, MAX_COOLDOWN_MULTIPLIER);
			long rounded = Math.round(baseCooldownTicks * multiplier);
			return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, rounded));
		}
	}

	private SkillChannels() {
	}

	/** Resolves all channel sources once for a single server-authoritative cast. */
	public static Modifiers of(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		Map<String, Integer> stats = EffectiveStats.of(player, state);
		return resolve(state, stats, EquipmentSetBonuses.active(player), TalentActions.vengeance(player));
	}

	static Modifiers resolve(CharacterState state, Map<String, Integer> stats,
			Map<StatChannel, Double> setBonuses, double vengeance) {
		return new Modifiers(
				channel(stats, state, setBonuses, StatChannel.SKILL_DAMAGE_PERCENT) + vengeance,
				channel(stats, state, setBonuses, StatChannel.SKILL_COOLDOWN_PERCENT),
				channel(stats, state, setBonuses, StatChannel.ULT_DAMAGE_PERCENT) + vengeance,
				channel(stats, state, setBonuses, StatChannel.ULT_COOLDOWN_PERCENT));
	}

	// ---- scripted talents (no decoded numeric effects in talents.json) ----

	/**
	 * special_003: one consumed food cuts 1% of a cooldown's base length.
	 *
	 * <p>Call once per consumed food for every live cooldown of the player --
	 * active skills and the ultimate alike. The rounding is shared with the
	 * already-tested executor helper so both paths cannot drift.
	 */
	public static int foodCooldownReductionTicks(int baseCooldownTicks) {
		return SkillExecutor.specialFeastCooldownReduction(baseCooldownTicks);
	}

	/** special_003: remaining time after one food reduction, never below zero. */
	public static long foodShortenedRemaining(long remainingTicks, int baseCooldownTicks) {
		return SkillExecutor.specialFeastShortenedRemaining(remainingTicks, baseCooldownTicks);
	}

	/**
	 * support_048: accumulated damage that buys one 1% cut of the current
	 * ultimate cooldown. Returns 0 when the talent is not learned.
	 */
	public static double painCooldownDamageThreshold(int talentLevel) {
		if (talentLevel <= 0) {
			return 0.0;
		}
		int index = Math.min(talentLevel, PAIN_COOLDOWN_THRESHOLDS.length) - 1;
		return PAIN_COOLDOWN_THRESHOLDS[index];
	}

	/** support_048: 1% of the current remaining cooldown, nearest tick, at least 1. */
	public static int painCooldownReductionTicks(long remainingTicks) {
		if (remainingTicks <= 0) {
			return 0;
		}
		long rounded = (remainingTicks + 50L) / 100L;
		return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, rounded));
	}

	/**
	 * support_048: remaining time after one accumulated threshold. Call once per
	 * fully crossed threshold while the ultimate is cooling down; the caller
	 * owns the accumulator because one huge hit can cross several thresholds.
	 */
	public static long painShortenedRemaining(long remainingTicks) {
		if (remainingTicks <= 0) {
			return 0;
		}
		return Math.max(0L, remainingTicks - painCooldownReductionTicks(remainingTicks));
	}

	/** survival_103: buff length in ticks, or 0 when the talent is not learned. */
	public static int aftermathDurationTicks(int talentLevel) {
		return aftermathLevel(talentLevel) > 0 ? AFTERMATH_DURATION_TICKS : 0;
	}

	/** survival_103: fraction of max health and max stamina restored each second. */
	public static double aftermathRecoveryFractionPerSecond(int talentLevel) {
		return 0.003 * aftermathLevel(talentLevel);
	}

	/** survival_103: movement-speed bonus while the buff runs. */
	public static double aftermathMovementSpeedBonus(int talentLevel) {
		return 0.05 * aftermathLevel(talentLevel);
	}

	/** survival_103: shield-efficiency bonus while the buff runs. */
	public static double aftermathShieldEfficiencyBonus(int talentLevel) {
		return 0.05 * aftermathLevel(talentLevel);
	}

	/** survival_103: minimum delay between two buff activations. */
	public static int aftermathMinimumCooldownTicks(int talentLevel) {
		return aftermathLevel(talentLevel) > 0 ? AFTERMATH_MINIMUM_COOLDOWN_TICKS : 0;
	}

	// ---- live talent hooks ----

	/**
	 * support_048: call after a hit is confirmed with the damage the player
	 * actually took (including shield and armour absorption). While the current
	 * character's ultimate is cooling down, every accumulated threshold cuts 1%
	 * of the current remaining cooldown through {@link KitTools#reduce}.
	 */
	public static void onDamage(ServerPlayer player, double amount) {
		if (player == null || !Double.isFinite(amount) || amount <= 0.0) {
			return;
		}
		PlayerProfile profile = Profiles.get(player);
		CharacterState characterState = profile.current();
		UUID uuid = player.getUUID();
		int level = characterState.talentLevel(PAIN_COOLDOWN_TALENT_ID);
		String ultimateId = profile.active + "_ultimate";
		if (level <= 0 || SkillTimers.remaining(player, ultimateId) <= 0L) {
			clearPainAccumulator(uuid);
			return;
		}
		// The talent table is in G2 health units. DamagePipeline reports Minecraft hit points.
		double threshold = painCooldownDamageThreshold(level) * KitTools.tune("damageScale", 0.01);
		if (threshold <= 0.0) {
			clearPainAccumulator(uuid);
			return;
		}
		TalentState state = STATES.computeIfAbsent(uuid, key -> new TalentState());
		if (!profile.active.equals(state.painCharacter)) {
			state.painDamage = 0.0;
			state.painCharacter = profile.active;
		}
		state.painDamage += amount;
		while (state.painDamage >= threshold) {
			long remaining = SkillTimers.remaining(player, ultimateId);
			if (remaining <= 0L) {
				state.painDamage = 0.0;
				break;
			}
			state.painDamage -= threshold;
			KitTools.reduce(player, painCooldownReductionTicks(remaining));
			if (SkillTimers.remaining(player, ultimateId) <= 0L) {
				state.painDamage = 0.0;
				break;
			}
		}
		removeIfIdle(uuid, state);
	}

	/**
	 * survival_103: call once after an ultimate is successfully cast. Starts the
	 * 10 second recovery buff and its 2 minute trigger cooldown when the talent
	 * is learned and the trigger cooldown has elapsed.
	 */
	public static void onUltimate(ServerPlayer player) {
		if (player == null) {
			return;
		}
		// Damage from a previous ultimate must not shorten this new cooldown.
		clearPainAccumulator(player.getUUID());
		int level = Profiles.get(player).current().talentLevel(AFTERMATH_TALENT_ID);
		if (level <= 0) {
			return;
		}
		if (SkillTimers.remaining(player, AFTERMATH_COOLDOWN_ID) > 0L) {
			return;
		}
		int duration = aftermathDurationTicks(level);
		if (duration <= 0) {
			return;
		}
		long now = KitTools.now(player);
		TalentState state = STATES.computeIfAbsent(player.getUUID(), key -> new TalentState());
		state.aftermathLevel = aftermathLevel(level);
		state.aftermathUntil = saturatedAdd(now, duration);
		var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		if (speed != null) speed.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
				dev.g2xmc.G2xmc.id("talent/aftermath"), aftermathMovementSpeedBonus(level),
				net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		state.nextRecoveryAt = saturatedAdd(now, AFTERMATH_RECOVERY_INTERVAL_TICKS);
		SkillTimers.begin(player, AFTERMATH_COOLDOWN_ID, aftermathMinimumCooldownTicks(level));
	}

	/**
	 * survival_103: server tick hook. Delivers one recovery pulse per elapsed
	 * second of the buff and expires it when its 200 ticks are over.
	 */
	public static void tick(ServerPlayer player) {
		if (player == null) {
			return;
		}
		TalentState state = STATES.get(player.getUUID());
		if (state == null || state.aftermathUntil <= 0L) {
			return;
		}
		long now = KitTools.now(player);
		int level = state.aftermathLevel;
		if (level > 0) {
			double fraction = aftermathRecoveryFractionPerSecond(level);
			while (state.nextRecoveryAt > 0L && state.nextRecoveryAt <= now
					&& state.nextRecoveryAt <= state.aftermathUntil) {
				state.nextRecoveryAt += AFTERMATH_RECOVERY_INTERVAL_TICKS;
				double healthAmount = fraction * Math.max(0.0, player.getMaxHealth());
				if (healthAmount > 0.0) {
					KitTools.heal(player, healthAmount);
				}
				double staminaAmount = fraction
						* Math.max(0.0, CombatResources.staminaMax(player));
				if (staminaAmount > 0.0) {
					CombatResources.restoreStamina(player, staminaAmount);
				}
			}
		}
		if (now >= state.aftermathUntil) {
			removeSpeed(player);
			state.aftermathUntil = 0L;
			state.aftermathLevel = 0;
			state.nextRecoveryAt = 0L;
		}
		removeIfIdle(player.getUUID(), state);
	}

	/** Drops every transient SkillChannels effect for this player. */
	private static void removeSpeed(ServerPlayer player) {
		var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		if (speed != null) speed.removeModifier(dev.g2xmc.G2xmc.id("talent/aftermath"));
	}

	public static void clear(ServerPlayer player) {
		if (player != null) {
			removeSpeed(player);
			STATES.remove(player.getUUID());
		}
	}

	/** survival_103: shield-efficiency bonus fraction while its buff is active. */
	public static double shieldBonus(ServerPlayer player) {
		int level = activeAftermathLevel(player);
		return level > 0 ? aftermathShieldEfficiencyBonus(level) : 0.0;
	}

	/** survival_103: movement-speed bonus fraction while its buff is active. */
	public static double movementSpeedBonus(ServerPlayer player) {
		int level = activeAftermathLevel(player);
		return level > 0 ? aftermathMovementSpeedBonus(level) : 0.0;
	}

	/** Whether the survival_103 buff is currently running for this player. */
	public static boolean aftermathActive(ServerPlayer player) {
		return activeAftermathLevel(player) > 0;
	}

	private static int activeAftermathLevel(ServerPlayer player) {
		if (player == null) {
			return 0;
		}
		TalentState state = STATES.get(player.getUUID());
		if (state == null || state.aftermathUntil <= 0L || state.aftermathLevel <= 0) {
			return 0;
		}
		return KitTools.now(player) < state.aftermathUntil ? state.aftermathLevel : 0;
	}

	private static void clearPainAccumulator(UUID uuid) {
		TalentState state = STATES.get(uuid);
		if (state == null) {
			return;
		}
		state.painDamage = 0.0;
		state.painCharacter = null;
		removeIfIdle(uuid, state);
	}

	private static void removeIfIdle(UUID uuid, TalentState state) {
		if (state.painDamage <= 0.0 && state.aftermathUntil <= 0L) {
			STATES.remove(uuid, state);
		}
	}

	private static int aftermathLevel(int talentLevel) {
		return Math.max(0, Math.min(3, talentLevel));
	}

	private static long saturatedAdd(long now, long ticks) {
		if (ticks > 0L && now > Long.MAX_VALUE - ticks) {
			return Long.MAX_VALUE;
		}
		return now + ticks;
	}

	private static double channel(Map<String, Integer> stats, CharacterState state,
			Map<StatChannel, Double> setBonuses, StatChannel channel) {
		double total = StatMath.channel(stats, channel)
				+ TalentModifiers.value(state, channel)
				+ setBonuses.getOrDefault(channel, 0.0);
		return Double.isFinite(total) ? total : 0.0;
	}

	private static double finiteOrZero(double value) {
		return Double.isFinite(value) ? value : 0.0;
	}

	private static double clamp(double value, double minimum, double maximum) {
		return Math.max(minimum, Math.min(maximum, value));
	}
}
