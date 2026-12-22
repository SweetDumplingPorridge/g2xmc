package dev.g2xmc.skill;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.entity.Necromorphs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 封兽鵺 (nue) kit: Q 正体不明 and G 深渊.
 *
 * <p>Transient state only; cooldown, unlock and rank ownership stay with the
 * caller. Tick counters are decremented from {@link #tick(ServerPlayer)} so the
 * durations work the same in a GameTest level, where game time is frozen.
 */
public final class NueKit {
	private static final String KEY_PREFIX = "nue.";
	private static final int PULSE_TICKS = 20;

	private static final class State {
		int hiddenTicks;
		boolean firstStrikeReady;
		boolean revealPending;
		int revealDelayTicks;
		boolean ownsInvisibility;

		boolean abyssActive;
		Vec3 center = Vec3.ZERO;
		int abyssTicksLeft;
		int abyssPulseTicks;
		int abyssRank;
		int abyssExtensionAdded;
		final Set<UUID> abyssVictims = new HashSet<>();
		final Set<UUID> abyssCountedKills = new HashSet<>();
		final Map<UUID, LivingEntity> slowed = new HashMap<>();
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	public static float againstBoss(ServerPlayer player, LivingEntity target, float amount) {
		if (target instanceof Mob mob && Necromorphs.isBoss(mob) && KitTools.is(player, "nue")) {
			return (float) (amount * (1.0 + Math.max(0.0, tune("passive.boss_bonus", 0.10))));
		}
		return amount;
	}

	private NueKit() {
	}

	/**
	 * Runs the nue skill for the current player. Does not check unlock, rank or
	 * cooldown and does not write a cooldown; the caller owns those rules.
	 */
	public static boolean cast(ServerPlayer player, boolean ultimate) {
		if (player == null || !KitTools.is(player, "nue")) {
			return false;
		}
		return ultimate ? castAbyss(player) : castHidden(player);
	}

	/** Called once per player per server tick. */
	public static void tick(ServerPlayer player) {
		if (player == null) {
			return;
		}
		State state = STATES.get(player.getUUID());
		if (state == null) {
			return;
		}
		if (!KitTools.is(player, "nue")) {
			clear(player);
			return;
		}

		if (state.hiddenTicks > 0) {
			state.hiddenTicks--;
			if (state.revealPending) {
				state.revealDelayTicks--;
				if (state.revealDelayTicks <= 0) {
					state.hiddenTicks = 0;
				}
			}
			if (state.hiddenTicks <= 0) {
				endHidden(player, state);
			}
		}

		if (state.abyssActive) {
			tickAbyss(player, state);
		}
		dropIfIdle(player.getUUID());
	}

	/** Removes every transient effect of this kit from the player and its targets. */
	public static void clear(ServerPlayer player) {
		if (player == null) {
			return;
		}
		State state = STATES.remove(player.getUUID());
		if (state == null) {
			return;
		}
		if (state.ownsInvisibility) {
			player.removeEffect(MobEffects.INVISIBILITY);
			state.ownsInvisibility = false;
		}
		removeAllSlow(player, state);
		state.abyssVictims.clear();
		state.abyssCountedKills.clear();
		state.hiddenTicks = 0;
		state.revealPending = false;
		state.revealDelayTicks = 0;
		state.firstStrikeReady = false;
		state.abyssActive = false;
		state.abyssTicksLeft = 0;
		state.abyssPulseTicks = 0;
		state.abyssExtensionAdded = 0;
	}

	/** Only this kit's own invulnerability; nue's Q and G do not grant any. */
	public static boolean invulnerable(ServerPlayer player) {
		return false;
	}

	/** Whether Q's hidden state is still active for this player. */
	public static boolean hidden(ServerPlayer player) {
		if (player == null || !KitTools.is(player, "nue")) {
			return false;
		}
		State state = STATES.get(player.getUUID());
		return state != null && state.hiddenTicks > 0;
	}

	/**
	 * Hook for the caller's damage path: call when this hidden player deals
	 * damage. The first hit returns {@code true} (force a crit) and starts the
	 * short reveal delay.
	 */
	public static boolean firstStrikeReady(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return hidden(player) && state != null && state.firstStrikeReady;
	}

	public static boolean onAttack(ServerPlayer player) {
		if (player == null || !KitTools.is(player, "nue")) {
			return false;
		}
		State state = STATES.get(player.getUUID());
		if (state == null || state.hiddenTicks <= 0 || !state.firstStrikeReady) {
			return false;
		}
		state.firstStrikeReady = false;
		int delay = (int) Math.max(1, Math.round(tune("q.reveal_delay_ticks", 10.0)));
		state.revealPending = true;
		state.revealDelayTicks = delay;
		return true;
	}

	/**
	 * Hook for kill notifications while G is active: rank II heals 5% max health
	 * and extends the abyss by one second per attributed kill, capped at 12 s.
	 */
	public static void onKill(ServerPlayer player, LivingEntity victim) {
		if (player == null || victim == null || victim == player || !KitTools.is(player, "nue")
				|| player.isAlliedTo(victim) || (victim instanceof ServerPlayer other && !player.canHarmPlayer(other))) {
			return;
		}
		State state = STATES.get(player.getUUID());
		if (state == null || !state.abyssActive) {
			return;
		}
		UUID victimId = victim.getUUID();
		if (state.abyssCountedKills.contains(victimId)) {
			return;
		}
		boolean attributed = state.abyssVictims.contains(victimId);
		if (!attributed) {
			double radius = Math.max(0.0, tune("g.radius", 10.0));
			attributed = victim.position().distanceToSqr(state.center) <= radius * radius;
		}
		if (!attributed) {
			return;
		}
		state.abyssCountedKills.add(victimId);
		if (state.abyssRank < 2) {
			return;
		}
		double healFraction = Math.max(0.0, tune("g.kill_heal_fraction", 0.05));
		if (healFraction > 0.0) {
			KitTools.heal(player, player.getMaxHealth() * healFraction);
		}
		int perKillTicks = (int) Math.round(Math.max(0.0, tune("g.extension_per_kill_seconds", 1.0)) * 20.0);
		int maxExtensionTicks = (int) Math.round(Math.max(0.0, tune("g.extension_max_seconds", 12.0)) * 20.0);
		if (perKillTicks > 0 && maxExtensionTicks > 0 && state.abyssExtensionAdded < maxExtensionTicks) {
			int added = Math.min(perKillTicks, maxExtensionTicks - state.abyssExtensionAdded);
			state.abyssExtensionAdded += added;
			state.abyssTicksLeft += added;
		}
	}

	/** Whether G's abyss field is currently active for this player. */
	public static boolean abyssActive(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		State state = STATES.get(player.getUUID());
		return state != null && state.abyssActive;
	}

	private static Identifier slowId(ServerPlayer player) {
		return G2xmc.id("kit/nue/abyss_slow/" + player.getUUID());
	}

	private static boolean castHidden(ServerPlayer player) {
		State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
		if (state.hiddenTicks > 0) {
			return false;
		}
		int pow = KitTools.stat(player, "pow");
		int agi = KitTools.stat(player, "agi");
		double seconds = Math.max(0.0, tune("q.hidden_base_seconds", 10.0)
				+ tune("q.hidden_seconds_per_stat", 0.1) * (double) (pow + agi));
		int ticks = (int) Math.max(1, Math.round(seconds * 20.0));
		state.hiddenTicks = ticks;
		state.firstStrikeReady = true;
		state.revealPending = false;
		state.revealDelayTicks = 0;
		if (player.getEffect(MobEffects.INVISIBILITY) == null) {
			player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks, 0));
			state.ownsInvisibility = true;
		} else {
			state.ownsInvisibility = false;
		}
		clearAggro(player);
		if (player.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.5, player.getZ(),
					12, 0.4, 0.6, 0.4, 0.02);
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
					SoundSource.PLAYERS, 0.6f, 1.6f);
		}
		return true;
	}

	private static void clearAggro(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		double radius = Math.max(0.0, tune("q.aggro_clear_radius", 48.0));
		AABB box = new AABB(player.position(), player.position()).inflate(radius);
		List<Mob> mobs = level.getEntitiesOfClass(Mob.class, box,
				mob -> !Necromorphs.isBoss(mob)
						&& (mob.getTarget() == player || mob.getTargetUnchecked() == player));
		for (Mob mob : mobs) {
			Necromorphs.clearTargetForHearing(mob);
		}
	}

	private static void endHidden(ServerPlayer player, State state) {
		if (state.ownsInvisibility) {
			player.removeEffect(MobEffects.INVISIBILITY);
			state.ownsInvisibility = false;
		}
		state.hiddenTicks = 0;
		state.revealPending = false;
		state.revealDelayTicks = 0;
		state.firstStrikeReady = false;
	}

	private static boolean castAbyss(ServerPlayer player) {
		State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
		if (state.abyssActive) {
			return false;
		}
		double seconds = Math.max(0.0, tune("g.duration_seconds", 12.0));
		int ticks = (int) Math.max(1, Math.round(seconds * 20.0));
		removeAllSlow(player, state);
		state.abyssActive = true;
		state.center = player.position();
		state.abyssTicksLeft = ticks;
		state.abyssPulseTicks = 0;
		state.abyssExtensionAdded = 0;
		state.abyssRank = Math.max(0, Math.min(3, KitTools.rank(player)));
		state.abyssVictims.clear();
		state.abyssCountedKills.clear();
		if (player.level() instanceof ServerLevel level) {
			double radius = Math.max(0.0, tune("g.radius", 10.0));
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, state.center.x, state.center.y + 0.2,
					state.center.z, 32, radius * 0.35, 0.2, radius * 0.35, 0.0);
			level.playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE,
					SoundSource.PLAYERS, 0.9f, 0.5f);
		}
		return true;
	}

	private static void tickAbyss(ServerPlayer player, State state) {
		double radius = Math.max(0.0, tune("g.radius", 10.0));
		List<LivingEntity> targets = KitTools.enemies(player, state.center, radius);
		applySlow(player, state, targets);
		pull(state, targets);

		state.abyssPulseTicks++;
		if (state.abyssPulseTicks >= PULSE_TICKS) {
			state.abyssPulseTicks = 0;
			double rawDamage = Math.max(0.0, tune("g.damage_per_second", 800.0));
			if (rawDamage > 0.0) {
				float amount = KitTools.damage(player, rawDamage, true);
				if (amount > 0.0f) {
					for (LivingEntity target : targets) {
						state.abyssVictims.add(target.getUUID());
						KitTools.hit(player, target, amount, DamageKind.MAGIC);
					}
				}
			}
		}

		state.abyssTicksLeft--;
		if (state.abyssTicksLeft <= 0) {
			finishAbyss(player, state);
		}
	}

	private static void applySlow(ServerPlayer player, State state, List<LivingEntity> targets) {
		double fraction = tune("g.enemy_speed_fraction", 0.30);
		if (!(fraction < 1.0)) {
			removeAllSlow(player, state);
			return;
		}
		fraction = Math.max(0.0, fraction);
		AttributeModifier modifier = new AttributeModifier(slowId(player),
				fraction - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		Set<UUID> present = new HashSet<>();
		for (LivingEntity target : targets) {
			UUID id = target.getUUID();
			present.add(id);
			AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed == null) {
				continue;
			}
			speed.addOrUpdateTransientModifier(modifier);
			state.slowed.put(id, target);
		}
		Iterator<Map.Entry<UUID, LivingEntity>> iterator = state.slowed.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<UUID, LivingEntity> entry = iterator.next();
			if (!present.contains(entry.getKey())) {
				removeSlow(player, entry.getValue());
				iterator.remove();
			}
		}
	}

	private static void pull(State state, List<LivingEntity> targets) {
		double strength = Math.max(0.0, tune("g.pull_strength", 0.10));
		if (strength <= 0.0) {
			return;
		}
		for (LivingEntity target : targets) {
			Vec3 toCenter = state.center.subtract(target.position());
			Vec3 horizontal = new Vec3(toCenter.x, 0.0, toCenter.z);
			double distance = horizontal.length();
			if (distance < 0.5 || distance < 1.0E-6) {
				continue;
			}
			Vec3 direction = horizontal.scale(1.0 / distance);
			double step = Math.min(strength, distance);
			target.push(direction.x * step, 0.0, direction.z * step);
		}
	}

	private static void finishAbyss(ServerPlayer player, State state) {
		Vec3 center = state.center;
		int rank = state.abyssRank;
		removeAllSlow(player, state);
		state.abyssActive = false;
		state.abyssTicksLeft = 0;
		state.abyssPulseTicks = 0;
		state.abyssExtensionAdded = 0;
		state.abyssVictims.clear();
		state.abyssCountedKills.clear();
		if (rank >= 3) {
			explode(player, center);
		}
		if (player.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.POOF, center.x, center.y + 0.3, center.z,
					16, 0.6, 0.3, 0.6, 0.02);
		}
	}

	private static void explode(ServerPlayer player, Vec3 center) {
		double radius = Math.max(0.0, tune("g.radius", 10.0));
		int pow = KitTools.stat(player, "pow");
		int agi = KitTools.stat(player, "agi");
		double rawDamage = Math.max(0.0,
				tune("g.explosion_base", 2000.0)
						+ tune("g.explosion_per_stat", 35.0) * (double) (pow + agi));
		float amount = KitTools.damage(player, rawDamage, true);
		double knockback = Math.max(0.0, tune("g.explosion_knockback", 1.2));
		double lift = Math.max(0.0, tune("g.explosion_lift", 0.5));
		List<LivingEntity> targets = KitTools.enemies(player, center, radius);
		for (LivingEntity target : targets) {
			Vec3 away = target.position().subtract(center);
			Vec3 horizontal = new Vec3(away.x, 0.0, away.z);
			double x = 0.0;
			double z = 0.0;
			if (horizontal.lengthSqr() > 1.0E-9) {
				Vec3 direction = horizontal.normalize();
				x = direction.x;
				z = direction.z;
			}
			target.push(x * knockback, lift, z * knockback);
			if (amount > 0.0f) {
				KitTools.hit(player, target, amount, DamageKind.MAGIC);
			}
		}
		if (player.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y + 0.3, center.z,
					6, radius * 0.3, 0.2, radius * 0.3, 0.0);
			level.playSound(null, BlockPos.containing(center), SoundEvents.GENERIC_EXPLODE.value(),
					SoundSource.PLAYERS, 1.0f, 0.8f);
		}
	}

	private static void removeAllSlow(ServerPlayer player, State state) {
		for (LivingEntity entity : state.slowed.values()) {
			removeSlow(player, entity);
		}
		state.slowed.clear();
	}

	private static void removeSlow(ServerPlayer player, LivingEntity entity) {
		if (entity == null) {
			return;
		}
		AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.removeModifier(slowId(player));
		}
	}

	private static void dropIfIdle(UUID playerId) {
		State state = STATES.get(playerId);
		if (state == null) {
			return;
		}
		if (!state.abyssActive && state.hiddenTicks <= 0 && !state.revealPending) {
			STATES.remove(playerId);
		}
	}

	private static double tune(String key, double fallback) {
		double value = KitTools.tune(KEY_PREFIX + key, fallback);
		return Double.isFinite(value) ? value : fallback;
	}
}
