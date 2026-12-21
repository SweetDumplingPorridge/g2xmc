package dev.g2xmc.skill;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Server-authoritative skill execution: validate ownership, cooldown and cost,
 * then run the effect. The client only asks; it never applies state.
 */
public final class SkillExecutor {
	/** Talent id for 末日盛宴 (special_003). */
	public static final String SPECIAL_FEAST_TALENT_ID = "special_003";
	/** player -> skill -> game tick when the cooldown ends. */
	private static final Map<UUID, Map<String, Long>> COOLDOWNS = new HashMap<>();

	private SkillExecutor() {
	}

	/**
	 * 1% of a skill's base cooldown, rounded to the nearest tick, default minimum 1.
	 * Pure arithmetic so the rounding and minimum can be unit-tested.
	 */
	public static int specialFeastCooldownReduction(int baseCooldownTicks) {
		if (baseCooldownTicks <= 0) {
			return 0;
		}
		long rounded = (baseCooldownTicks + 50L) / 100L;
		return (int) Math.max(dev.g2xmc.data.GameplayData.foodPolicy().minimumCooldownTicks(), rounded);
	}

	/**
	 * Remaining cooldown after one food reduction, capped at the remaining time
	 * and never below zero. An already-expired cooldown stays at zero.
	 */
	public static long specialFeastShortenedRemaining(long remainingTicks, int baseCooldownTicks) {
		if (remainingTicks <= 0) {
			return 0;
		}
		long reduction = specialFeastCooldownReduction(baseCooldownTicks);
		if (reduction <= 0) {
			return remainingTicks;
		}
		return Math.max(0L, remainingTicks - reduction);
	}

	/**
	 * 末日盛宴 (special_003): eating food shortens every live active-skill
	 * cooldown of the active character by 1% of its base cooldown, rounded to
	 * the nearest tick with a floor of one tick. Ultimates are not implemented
	 * in this build and are deliberately not invented here.
	 */
	public static void onSpecialFoodConsumed(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		if (profile.current().talentLevel(SPECIAL_FEAST_TALENT_ID) <= 0) {
			return;
		}
		Map<String, Long> cooldowns = COOLDOWNS.get(player.getUUID());
		if (cooldowns == null || cooldowns.isEmpty()) {
			return;
		}
		Characters.Def character = Characters.of(profile.active);
		long now = player.level().getGameTime();
		boolean changed = false;
		for (String skillId : character.skills()) {
			Long readyAt = cooldowns.get(skillId);
			if (readyAt == null || readyAt <= now) {
				continue;
			}
			Skills.Def def = Skills.of(skillId);
			if (def == null) {
				continue;
			}
			long left = readyAt - now;
			long shortened = specialFeastShortenedRemaining(left, def.cooldownTicks());
			if (shortened >= left) {
				continue;
			}
			if (shortened <= 0) {
				cooldowns.remove(skillId);
			} else {
				cooldowns.put(skillId, now + shortened);
			}
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
					new dev.g2xmc.net.SkillCooldownPayload(skillId,
							CooldownClock.ofTicks(shortened).remainingTicks()));
			changed = true;
		}
		if (changed && cooldowns.isEmpty()) {
			COOLDOWNS.remove(player.getUUID());
		}
	}

	public static boolean cast(ServerPlayer player, String skillId) {
		// Issue #25: a downed, dead or spectator player cannot cast. Previously no
		// skill entry checked this at all -- only dodge did -- so a client could send
		// a cast while bleeding out and the skill would run.
		//
		// The stagger check is the second half of the same rule: dodge
		// (CombatRoll), quick melee and the weapon actions all refuse while
		// CombatResources reports a stun, and a skill must not be the way around it.
		// Without this a staggered player could wind_dash out of the stagger or
		// raise iron_wall and ignore it, which is exactly what the stagger exists to
		// prevent.
		if (!ActionGate.canActWhileNotStunned(player)) {
			return false;
		}
		Skills.Def def = Skills.of(skillId);
		if (def == null) {
			return false;
		}
		PlayerProfile profile = Profiles.get(player);
		Characters.Def character = Characters.of(profile.active);
		if (!character.id().equals(def.owner()) || !character.skills().contains(skillId)) {
			player.sendSystemMessage(Component.literal("当前角色无法使用该技能"));
			return false;
		}
		if (!SkillProgression.isUnlocked(player, skillId)) {
			player.sendSystemMessage(Component.literal(
					"技能未解锁：" + def.name() + "（/g2 skill unlock " + skillId + "）"));
			return false;
		}
		long now = player.level().getGameTime();
		long readyAt = COOLDOWNS.getOrDefault(player.getUUID(), Map.of()).getOrDefault(skillId, 0L);
		if (now < readyAt) {
			int seconds = CooldownClock.ofTicks(readyAt - now).remainingSeconds();
			player.sendSystemMessage(Component.literal("冷却中：" + seconds + "s"));
			return false;
		}

		SkillChannels.Modifiers channels = SkillChannels.of(player);
		boolean ok = switch (dev.g2xmc.data.CharacterActions.current().action(skillId).effect()) {
			case "wind_dash" -> windDash(player);
			case "wind_blade" -> windBlade(player,
					channels.damage(SkillChannels.BASE_WIND_BLADE_DAMAGE));
			case "iron_wall" -> ironWall(player);
			case "shield_bash" -> shieldBash(player,
					channels.damage(SkillChannels.BASE_SHIELD_BASH_DAMAGE));
			default -> false;
		};

		if (ok) {
			int cooldownTicks = channels.cooldownTicks(def.cooldownTicks());
			COOLDOWNS.computeIfAbsent(player.getUUID(), key -> new HashMap<>())
					.put(skillId, now + cooldownTicks);
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
					new dev.g2xmc.net.SkillCooldownPayload(skillId, cooldownTicks));
		}
		return ok;
	}

	/**
	 * Remaining cooldowns of the skills this player could currently cast, in ticks.
	 *
	 * <p>The table above is server-side only and the client mirror starts empty on
	 * every connection. Without a resync at join, a player who relogged inside a
	 * cooldown saw a green "ready" line in the HUD while the server kept
	 * answering "冷却中".
	 */
	public static Map<String, Integer> remainingCooldowns(ServerPlayer player) {
		Map<String, Integer> pending = new java.util.LinkedHashMap<>();
		Characters.Def character = Characters.of(Profiles.get(player).active);
		for (String skillId : character.skills()) {
			long left = remaining(player, skillId);
			if (left > 0) {
				pending.put(skillId, CooldownClock.ofTicks(left).remainingTicks());
			}
		}
		return pending;
	}

	/** Pushes {@link #remainingCooldowns} to the client so the HUD matches the server. */
	public static void syncCooldowns(ServerPlayer player) {
		remainingCooldowns(player).forEach((skillId, ticks) ->
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
						new dev.g2xmc.net.SkillCooldownPayload(skillId, ticks)));
	}

	/**
	 * Forgets every recorded cooldown and returns how many players had one.
	 *
	 * <p>Keyed by player UUID, so the table outlives the player and, without a
	 * reset, the world session: nothing else removes an entry -- not a disconnect,
	 * not a save -- so a new world entered by the same account would start with the
	 * previous world's cooldowns still running.
	 */
	public static int clearCooldowns() {
		int dropped = COOLDOWNS.size();
		COOLDOWNS.clear();
		return dropped;
	}

	public static long remaining(ServerPlayer player, String skillId) {
		long now = player.level().getGameTime();
		long readyAt = COOLDOWNS.getOrDefault(player.getUUID(), Map.of()).getOrDefault(skillId, 0L);
		return Math.max(0, readyAt - now);
	}

	/**
	 * Whether a self-teleport may move the player right now.
	 *
	 * <p>A dash is a raw position write: on a mount the vehicle stays behind and the
	 * client is pulled back, and while sleeping the bed state is never released
	 * because teleportTo never goes through the wake-up path. Both are refused
	 * instead of repaired. Pure so the rule has a repeatable unit test.
	 */
	public static boolean mayTravel(boolean riding, boolean sleeping) {
		return !riding && !sleeping;
	}

	private static ServerLevel level(ServerPlayer player) {
		return (ServerLevel) player.level();
	}

	/** Dash six blocks along the view direction, with a short particle trail. */
	private static boolean windDash(ServerPlayer player) {
		if (!mayTravel(player.isPassenger(), player.isSleeping())) {
			player.sendSystemMessage(Component.literal("骑乘或睡眠时无法冲刺"));
			return false;
		}
		Vec3 look = player.getLookAngle();
		ServerLevel level = level(player);
		// Clip short steps with the full hitbox so a clear destination behind a wall
		// cannot permit a teleport. Never load chunks for a dash.
		Vec3 step = new Vec3(look.x * 6.0, Math.max(0, look.y * 4.0), look.z * 6.0).scale(1.0 / 24);
		Vec3 destination = player.position();
		AABB box = player.getBoundingBox();
		for (int i = 0; i < 24; i++) {
			AABB next = box.move(step);
			if (!level.getWorldBorder().isWithinBounds(next)
					|| !level.hasChunksAt((int) Math.floor(next.minX), (int) Math.floor(next.minZ),
							(int) Math.floor(next.maxX), (int) Math.floor(next.maxZ))) {
				break;
			}
			Vec3 clipped = Entity.collideBoundingBox(player, step, box, level,
					level.getEntityCollisions(player, box.expandTowards(step)));
			if (clipped.subtract(step).lengthSqr() > 1.0E-12 || !level.noCollision(player, next)) {
				break;
			}
			destination = destination.add(step);
			box = next;
		}
		if (destination.distanceToSqr(player.position()) < 1.0E-8) {
			return false;
		}
		double x = destination.x;
		double y = destination.y;
		double z = destination.z;
		player.teleportTo(x, y, z);
		level(player).sendParticles(ParticleTypes.CLOUD, x, y + 0.5, z, 24, 0.4, 0.4, 0.4, 0.02);
		level(player).playSound(null, x, y, z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9f, 1.2f);
		NoiseBus.emit(level(player), NoiseEvent.ofPlayer(player, NoiseKind.SKILL, 1.2));
		return true;
	}

	private static boolean canStrike(ServerPlayer player, LivingEntity target) {
		return target != player && target.isAlive() && !target.isSpectator()
				&& !player.isAlliedTo(target)
				&& (!(target instanceof Player other) || player.canHarmPlayer(other))
				&& player.hasLineOfSight(target);
	}

	/** Short-range cone hit in front of the player. */
	private static boolean windBlade(ServerPlayer player, float damage) {
		ServerLevel level = level(player);
		Vec3 look = player.getLookAngle();
		AABB box = player.getBoundingBox().inflate(9.0);
		List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
				e -> canStrike(player, e));
		int hits = 0;
		for (LivingEntity target : targets) {
			Vec3 to = target.position().subtract(player.position()).normalize();
			if (to.dot(look) < 0.75) {
				continue;
			}
			if (!target.hurtServer(level, player.damageSources().playerAttack(player), damage)) {
				continue;
			}
			target.push(look.x * 0.6, 0.2, look.z * 0.6);
			hits++;
			if (hits >= 3) {
				break;
			}
		}
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, player.getX() + look.x * 2, player.getY() + 1.2,
				player.getZ() + look.z * 2, 6, 0.6, 0.3, 0.6, 0);
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 0.9f);
		NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.SKILL, 1.0));
		return true;
	}

	/** Temporary shield: absorption plus resistance. */
	private static boolean ironWall(ServerPlayer player) {
		player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 120, 1));
		player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 120, 1));
		level(player).playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6f, 1.4f);
		NoiseBus.emit(level(player), NoiseEvent.ofPlayer(player, NoiseKind.SKILL, 0.8));
		return true;
	}

	/** Shield bash: damage and knock back everything in a short cone. */
	private static boolean shieldBash(ServerPlayer player, float damage) {
		ServerLevel level = level(player);
		Vec3 look = player.getLookAngle();
		AABB box = player.getBoundingBox().inflate(3.0);
		List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
				e -> canStrike(player, e));
		boolean any = false;
		for (LivingEntity target : targets) {
			Vec3 to = target.position().subtract(player.position()).normalize();
			if (to.dot(look) < 0.5) {
				continue;
			}
			if (!target.hurtServer(level, player.damageSources().playerAttack(player), damage)) {
				continue;
			}
			target.push(look.x * 1.2, 0.45, look.z * 1.2);
			any = true;
		}
		level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.0f, 0.8f);
		NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.SKILL, 1.4));
		G2xmc.LOGGER.debug("shield_bash by {} hit={}", player.getName().getString(), any);
		return true;
	}
}
