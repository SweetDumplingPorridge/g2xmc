package dev.g2xmc.combat;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Quick melee: the melee slot's attack, available without leaving combat mode
 * (plan v5 §4.1 / §4.7).
 *
 * <p>It is the counterpart of the gun path: stamina is spent, the cooldown comes
 * from the same {@code attack_speed} value vanilla uses, and the hit runs through
 * {@link CriticalHit} so melee crits and backstabs finally have a caller (B4 left
 * the melee crit channel unused because no melee path existed).
 *
 * <p>Damage is the player's attack-damage attribute scaled by the
 * {@code melee_damage_percent} channel, so STR and melee talents land on the same
 * number the vanilla attack would use. A hit on a combat-mode player goes through
 * {@link CombatDamage}'s takeover like any other hit; nothing special is done here.
 *
 * <p>Character-specific variants (犬走椛 free melee, 幽香 vines, 天子 switching to
 * the sidearm) are not decoded, so this implements the generic melee only —
 * recorded as a gap in {@code PROGRESS.md}.
 */
public final class QuickMelee {
	/** Reach in blocks, about a vanilla sword's 3.0. */
	public static final double REACH = 3.0;
	/** Minimum dot(look, toTarget) for the target to count as "in front". */
	public static final double MIN_FACING = 0.5;
	/** Stamina spent per swing. */
	public static final double STAMINA_COST = 10.0;

	private static final Map<UUID, Long> READY_AT = new HashMap<>();

	private QuickMelee() {
	}

	/** Cooldown in ticks: vanilla attack interval, shortened by {@code attack_speed_percent}. */
	public static int cooldownTicks(ServerPlayer player) {
		CharacterState state = Profiles.get(player).current();
		double percent = StatMath.channel(EffectiveStats.of(player, state), StatChannel.ATTACK_SPEED_PERCENT);
		double delay = player.getCurrentItemAttackStrengthDelay() / Math.max(0.1, 1.0 + percent);
		return (int) Math.max(1, Math.round(delay));
	}

	/** Melee damage before crit/backstab multipliers. */
	public static double damage(ServerPlayer player) {
		CharacterState state = Profiles.get(player).current();
		double percent = StatMath.channel(EffectiveStats.of(player, state), StatChannel.MELEE_DAMAGE_PERCENT);
		double base = Math.max(1.0, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
		return StatMath.scale(base, percent);
	}

	/**
	 * Swings at the nearest target in front.
	 *
	 * @return {@code true} when a swing happened (hit or whiff); {@code false} when
	 *         the swing was refused (not in combat, downed, stunned, no stamina,
	 *         still on cooldown)
	 */
	public static boolean attack(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		if (!CombatState.isActive(player.getUUID())) {
			player.sendOverlayMessage(Component.literal("不在战斗模式"));
			return false;
		}
		if (Downed.isDowned(player) || CombatResources.isStunned(player)) {
			return false;
		}
		long now = level.getGameTime();
		if (remaining(player, now) > 0) {
			return false;
		}
		if (!CombatResources.spendStamina(player,
				ServerConfig.current().combat().melee().staminaCost())) {
			player.sendOverlayMessage(Component.literal("耐力不足 — 无法近战"));
			return false;
		}
		READY_AT.put(player.getUUID(), now + cooldownTicks(player));

		LivingEntity target = findTarget(player, level);
		if (target != null) {
			hit(player, level, target);
		} else {
			// A whiff still costs the swing and plays the sound, so the player can
			// hear that the swing happened rather than guessing at the cooldown.
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
					SoundSource.PLAYERS, 0.6f, 1.0f);
		}
		return true;
	}

	private static void hit(ServerPlayer player, ServerLevel level, LivingEntity target) {
		Vec3 eye = player.getEyePosition();
		Vec3 center = target.getBoundingBox().getCenter();
		// Where the blow lands: the target's centre at the attacker's eye height,
		// clipped to the hitbox, so a tall mob is hit high and a short one low.
		Vec3 hit = target.getBoundingBox().clip(eye, new Vec3(center.x, eye.y, center.z))
				.orElse(center);
		boolean weak = CriticalHit.isWeakPoint(target, hit);
		boolean crit = weak || player.getRandom().nextDouble() < CriticalHit.critChance(player, true);
		boolean backstab = CriticalHit.backstabMultiplier(target, player.position()) > 1.0;
		double multiplier = CriticalHit.multiplier(crit, backstab, CriticalHit.critDamageBonus(player));
		float finalDamage = (float) (damage(player) * multiplier);

		target.hurtServer(level, player.damageSources().playerAttack(player), finalDamage);
		level.sendParticles(crit ? ParticleTypes.CRIT : ParticleTypes.SWEEP_ATTACK,
				hit.x, hit.y, hit.z, crit ? 6 : 3, 0.15, 0.15, 0.15, 0.02);
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG,
				SoundSource.PLAYERS, 0.8f, 1.2f);
		NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.MOVE, 0.4));
		G2xmc.LOGGER.debug("quick melee hit {} crit={} weak={} backstab={} x{} = {}",
				target.getName().getString(), crit, weak, backstab, multiplier, finalDamage);
	}

	private static LivingEntity findTarget(ServerPlayer player, ServerLevel level) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		ServerConfig.Combat.Melee melee = ServerConfig.current().combat().melee();
		double reach = melee.reach();
		AABB box = player.getBoundingBox().inflate(reach);
		List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box,
				e -> e != player && e.isAlive() && e.isAttackable()
						&& player.hasLineOfSight(e) && e.distanceToSqr(player) <= reach * reach);
		candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
		for (LivingEntity candidate : candidates) {
			Vec3 to = candidate.position().add(0, candidate.getBbHeight() * 0.5, 0)
					.subtract(player.position());
			Vec3 horizontal = new Vec3(to.x, 0, to.z);
			Vec3 forward = new Vec3(look.x, 0, look.z);
			if (horizontal.lengthSqr() < 1e-6 || forward.lengthSqr() < 1e-6) {
				continue;
			}
			if (horizontal.normalize().dot(forward.normalize()) >= melee.minFacing()) {
				return candidate;
			}
		}
		return null;
	}

	public static long remaining(ServerPlayer player, long gameTime) {
		return Math.max(0L, READY_AT.getOrDefault(player.getUUID(), 0L) - gameTime);
	}

	public static int clear(UUID player) {
		return READY_AT.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = READY_AT.size();
		READY_AT.clear();
		return dropped;
	}
}
