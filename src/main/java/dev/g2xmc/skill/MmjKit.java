package dev.g2xmc.skill;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.net.MotionCuePayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * 犬走椛 (mmj) active kit: 铁壁铜墙 (Q) and the charged shield ultimate (G).
 *
 * <p>Server-authoritative only. The executor owns unlock and cooldown checks;
 * this class only performs the effect and keeps per-player transient state.
 * All numbers are original-game values passed through {@link KitTools}, which
 * applies the Minecraft damage conversion and the shared damage channels.
 *
 * <p>Guarding is a toggle with a safety timeout: the first cast raises the
 * shield, a second cast releases it early, and the guard also releases when it
 * expires or when accumulated pain staggers the player. The release burst is
 * the only part that damages enemies.
 */
public final class MmjKit {
	private static final String CHARACTER_ID = "mmj";

	private static final class State {
		boolean guarding;
		boolean charging;
		long strikeAt;
		long invulnerableUntil;
		long recoveryUntil;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private MmjKit() {
	}

	/** Casts Q ({@code ultimate == false}) or G ({@code ultimate == true}). */
	public static boolean cast(ServerPlayer player, boolean ultimate) {
		if (!KitTools.is(player, CHARACTER_ID) || !player.isAlive() || player.isSpectator()
				|| CombatResources.isStunned(player)) {
			return false;
		}
		return ultimate ? castUltimate(player) : toggleGuard(player);
	}

	/** Per-player, per-tick transient upkeep. */
	public static void tick(ServerPlayer player) {
		if (!KitTools.is(player, CHARACTER_ID)) {
			if (STATES.containsKey(player.getUUID())) {
				clear(player);
			}
			return;
		}
		if (player.hasEffect(MobEffects.DARKNESS)) {
			player.removeEffect(MobEffects.DARKNESS);
		}

		State state = STATES.get(player.getUUID());
		if (state == null) {
			return;
		}
		long now = KitTools.now(player);

		if (state.guarding) {
			if (!player.isAlive() || player.isSpectator() || CombatResources.isStunned(player)) {
				releaseGuard(player, false);
			} else {
				lockSpeed(player);
			}
		}

		if (state.charging) {
			if (!player.isAlive() || player.isSpectator() || CombatResources.isStunned(player)) {
				cancelUltimate(state);
			} else if (now >= state.strikeAt) {
				state.charging = false;
				strike(player, state);
			}
		}

		if (!state.charging && !state.guarding && now >= state.invulnerableUntil && now >= state.recoveryUntil) {
			STATES.remove(player.getUUID());
		}
	}

	/** Removes every transient this kit put on the player. */
	public static void clear(ServerPlayer player) {
		restoreSpeed(player);
		STATES.remove(player.getUUID());
	}

	/** True while the player's own skill invulnerability is active. Ask before damage. */
	public static boolean invulnerable(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return KitTools.is(player, CHARACTER_ID) && state != null
				&& KitTools.now(player) < state.invulnerableUntil;
	}

	/**
	 * True while Q's shield is up. Main control should skip its ordinary damage
	 * application and call {@link #guardDamage} instead; while guarding it must
	 * also refuse melee swings and sprinting.
	 */
	public static boolean guarding(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return KitTools.is(player, CHARACTER_ID) && state != null && state.guarding
				&& player.isAlive() && !player.isSpectator();
	}

	/**
	 * Converts an incoming Minecraft damage amount into pain instead of health
	 * damage. Pain overflow staggers the player and releases the shield burst.
	 * Call only when {@link #guarding} is true; do not also apply the same
	 * damage to health.
	 */
	public static void guardDamage(ServerPlayer player, double mcAmount) {
		if (!guarding(player) || mcAmount <= 0.0) {
			return;
		}
		CombatResources.addPain(player, guardPain(mcAmount, KitTools.stat(player, "str") + KitTools.stat(player, "vit")));
		if (CombatResources.painOverflowing(player)) {
			releaseGuard(player, true);
		}
	}

	/** G rank II: every melee kill shortens the live ultimate cooldown by 5 s. */
	public static void onMeleeKill(ServerPlayer player) {
		if (!KitTools.is(player, CHARACTER_ID) || KitTools.rank(player) < 2) {
			return;
		}
		int ticks = (int) Math.round(KitTools.tune("mmj.ult.hitCooldownReductionTicks", 100.0));
		if (ticks > 0) {
			KitTools.reduce(player, ticks);
		}
	}

	/** Rank III shortens the caster's stamina recovery delay for fifteen seconds. */
	public static double staminaDelayMultiplier(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && KitTools.is(player, "mmj") && KitTools.now(player) < state.recoveryUntil
				? KitTools.tune("mmj.ult.staminaDelayMultiplier", 0.01) : 1.0;
	}

	public static boolean charging(ServerPlayer player) {
		var state = STATES.get(player.getUUID());
		return state != null && state.charging && KitTools.is(player, CHARACTER_ID);
	}

	static int duration(ServerPlayer player) { return chargeTicks(KitTools.rank(player)); }

	private static State state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), key -> new State());
	}

	static double guardPain(double damage, int stats) {
		double divisor = KitTools.tune("mmj.guard.painDivisorBase", 6)
				+ KitTools.tune("mmj.guard.painDivisorPerStat", .03) * stats;
		return damage / Math.max(1, divisor);
	}

	static int chargeTicks(int rank) {
		double windup = KitTools.tune("mmj.ult.windupTicks", 50);
		if (rank >= 2) windup -= KitTools.tune("mmj.ult.rank2WindupReductionTicks", 20);
		return Math.max(1, (int)Math.round(windup));
	}

	private static boolean toggleGuard(ServerPlayer player) {
		State state = state(player);
		if (state.guarding) {
			releaseGuard(player, true);
			return true;
		}
		if (state.charging) {
			return false;
		}
		dev.g2xmc.combat.QuickMelee.interrupt(player);
		state.guarding = true;
		lockSpeed(player);
		if (player.level() instanceof ServerLevel level) {
			level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(),
					SoundSource.PLAYERS, 0.8f, 0.7f);
		}
		return true;
	}

	private static void releaseGuard(ServerPlayer player, boolean burst) {
		State state = STATES.get(player.getUUID());
		if (state == null || !state.guarding) {
			return;
		}
		state.guarding = false;
		restoreSpeed(player);
		if (!burst) {
			return;
		}

		// A timed end plays the counter only for a real burst. The server has already
		// dropped the guard, and the next sync will not repeat this transition.
		int releaseTicks = Math.clamp(Math.round(KitTools.tune("mmj.guard.releaseTicks", 16)), 6, 40);
		MotionCuePayload.skill(player, MotionCuePayload.CAST_END, releaseTicks, 0);
		dev.g2xmc.combat.QuickMelee.swordFinish(player, releaseTicks, Math.round(.75f * releaseTicks));
		double radius = KitTools.tune("mmj.guard.burstRadius", 2.0);
		float damage = KitTools.damage(player, KitTools.tune("mmj.guard.burstDamage", 1500.0), false);
		for (LivingEntity target : KitTools.enemies(player, player.position(), radius)) {
			if (KitTools.hit(player, target, damage, DamageKind.MELEE)) {
				stagger(target);
			}
		}
		if (player.level() instanceof ServerLevel level) {
			Vec3 at = player.position();
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y + 1.0, at.z,
					12, radius * 0.4, 0.4, radius * 0.4, 0.02);
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG,
					SoundSource.PLAYERS, 1.0f, 0.8f);
			level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND,
					SoundSource.PLAYERS, 0.7f, 1.2f);
		}
	}

	static void stagger(LivingEntity target) {
		if (target instanceof ServerPlayer other) {
			CombatResources.addPain(other, CombatResources.painCapacity(other));
		} else {
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,
					(int) Math.round(KitTools.tune("mmj.ult.staggerSlowTicks", 20.0)),
					(int) Math.round(KitTools.tune("mmj.ult.staggerSlowAmplifier", 6.0))));
		}
	}

	private static boolean castUltimate(ServerPlayer player) {
		State state = state(player);
		if (state.charging || state.guarding) {
			return false;
		}
		int rank = KitTools.rank(player);
		long now = KitTools.now(player);
		dev.g2xmc.combat.QuickMelee.interrupt(player);
		state.charging = true;
		state.strikeAt = now + chargeTicks(rank);
		state.invulnerableUntil = state.strikeAt;
		if (player.level() instanceof ServerLevel level) {
			Vec3 at = player.position();
			level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 1.0, at.z, 24, 0.8, 0.8, 0.8, 0.02);
			level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(),
					SoundSource.PLAYERS, 1.0f, 0.6f);
		}
		return true;
	}

	private static void cancelUltimate(State state) {
		state.charging = false;
		state.invulnerableUntil = 0L;
	}

	private static void strike(ServerPlayer player, State state) {
		// The downswing lands now. The blade remains available through the recovery.
		MotionCuePayload.skill(player, MotionCuePayload.CAST_END, 8, 0);
		dev.g2xmc.combat.QuickMelee.swordFinish(player, 8, 3);
		int rank = KitTools.rank(player);
		double frontRange = KitTools.tune("mmj.ult.frontRange", 15.0);
		double nearRadius = KitTools.tune("mmj.ult.nearRadius", 3.0);
		double minCos = KitTools.tune("mmj.ult.frontCos", 0.5);
		double nearSqr = nearRadius * nearRadius;

		Set<LivingEntity> targets = new LinkedHashSet<>(
				KitTools.enemies(player, player.position(), frontRange));
		targets.removeIf(target -> target.distanceToSqr(player) > nearSqr
				&& !KitTools.front(player, target, minCos));

		float damage = KitTools.damage(player, KitTools.tune("mmj.ult.damage", 6000.0), true);
		int hits = 0;
		for (LivingEntity target : targets) {
			if (KitTools.hit(player, target, damage, DamageKind.MELEE)) {
				hits++;
			}
		}

		if (rank >= 2 && hits > 0) {
			int reduction = (int) Math.round(
					KitTools.tune("mmj.ult.hitCooldownReductionTicks", 100.0));
			if (reduction > 0) {
				KitTools.reduce(player, reduction * hits);
			}
		}

		if (rank >= 3) {
			double rawMagic = KitTools.tune("mmj.ult.magicBase", 1500.0)
					+ KitTools.tune("mmj.ult.magicPerStat", 50.0)
							* (KitTools.stat(player, "str") + KitTools.stat(player, "vit"));
			float magic = KitTools.damage(player, rawMagic, true);
			state.recoveryUntil = KitTools.now(player) + Math.round(KitTools.tune("mmj.ult.recoveryTicks", 300));
			for (LivingEntity target : targets) {
				KitTools.hit(player, target, magic, DamageKind.MAGIC);
			}
		}

		if (player.level() instanceof ServerLevel level) {
			Vec3 at = player.position();
			level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1.0, at.z,
					8, 1.5, 0.5, 1.5, 0.02);
			level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND,
					SoundSource.PLAYERS, 1.4f, 0.7f);
		}
	}

	/**
	 * Locks the movement attribute at the original 150 conversion value. The
	 * modifier is recomputed every guard tick so the lock holds even while other
	 * transient modifiers change.
	 */
	private static void lockSpeed(ServerPlayer player) {
		player.setSprinting(false);
		var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed == null) {
			return;
		}
		double target = KitTools.tune("mmj.guard.speed", 0.06);
		speed.removeModifier(dev.g2xmc.G2xmc.id("mmj/guard_speed"));
		if (target <= 0.0) {
			return;
		}
		double current = speed.getValue();
		if (current <= 1.0E-9) {
			return;
		}
		speed.addOrUpdateTransientModifier(new AttributeModifier(
				dev.g2xmc.G2xmc.id("mmj/guard_speed"), target / current - 1.0,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	private static void restoreSpeed(ServerPlayer player) {
		var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.removeModifier(dev.g2xmc.G2xmc.id("mmj/guard_speed"));
		}
	}
}
