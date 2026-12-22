package dev.g2xmc.skill;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.player.Profiles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * 风见幽香 (yuk) 主动与必杀。每玩家瞬态由本类持有，玩法数值通过 KitTools 统一接入。
 */
public final class YukKit {
	private static final String CHARACTER_ID = "yuk";
	private static final String KEY = "yuk.";

	private static final class State {
		boolean hasLast;
		double lastX;
		double lastY;
		double lastZ;
		long stillSince = -1;
		long regenBase = -1;
		long regenCount;
		long retaliateReadyAt;
		long laserNextAt;
		long ultimateEndAt;
		long ultimateStartAt;
		long standReduced;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private YukKit() {
	}

	private static double tune(String suffix, double fallback) {
		return KitTools.tune(KEY + suffix, fallback);
	}

	private static State state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), id -> new State());
	}

	public static boolean cast(ServerPlayer player, boolean ultimate) {
		if (!KitTools.is(player, CHARACTER_ID) || !player.isAlive() || player.isSpectator()) {
			return false;
		}
		if (ultimate) {
			return startUltimate(player);
		}
		return toggleLaser(player);
	}

	public static void tick(ServerPlayer player) {
		if (!KitTools.is(player, CHARACTER_ID) || !player.isAlive() || player.isSpectator()) {
			STATES.remove(player.getUUID());
			return;
		}
		State state = state(player);
		long now = KitTools.now(player);
		updateStance(player, state, now);
		tickLaser(player, state, now);
		tickUltimate(player, state, now);
		tickPassiveRegen(player, state, now);
	}

	public static void clear(ServerPlayer player) {
		if (player != null) {
			STATES.remove(player.getUUID());
		}
	}

	public static boolean invulnerable(ServerPlayer player) {
		return shooting(player);
	}

	public static boolean shooting(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && KitTools.is(player, CHARACTER_ID)
				&& player.isAlive() && !player.isSpectator()
				&& state.ultimateEndAt > KitTools.now(player);
	}

	public static boolean restricted(ServerPlayer player) {
		return shooting(player);
	}

	public static boolean laser(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && state.laserNextAt > 0 && KitTools.is(player, CHARACTER_ID)
				&& player.isAlive() && !player.isSpectator();
	}

	public static boolean fire(ServerPlayer player) {
		if (!shooting(player)) {
			return false;
		}
		int rank = KitTools.rank(player);
		float amount = KitTools.damage(player, tune("ultimate.base_damage", 200.0), true);
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		double range = Math.max(0.0, tune("ultimate.range", 100.0));
		double width = Math.max(0.1, tune("ultimate.width", 1.5));
		List<LivingEntity> targets = KitTools.enemies(player,
				eye.add(look.scale(range * 0.5)), range * 0.5 + width);
		for (LivingEntity target : targets) {
			if (!onBeam(player, eye, look, target, range, width)) {
				continue;
			}
			if (rank >= 3) {
				trueDamage(player, target, amount);
			} else {
				KitTools.hit(player, target, amount, DamageKind.RANGED);
			}
		}
		ServerLevel level = (ServerLevel) player.level();
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, player.getX() + look.x * 4.0,
				player.getY() + 1.2, player.getZ() + look.z * 4.0, 4, 0.2, 0.2, 0.2, 0.0);
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
				SoundSource.PLAYERS, 1.0f, 1.2f);
		return true;
	}

	public static void onHurt(ServerPlayer player) {
		if (!KitTools.is(player, CHARACTER_ID) || !player.isAlive() || player.isSpectator()) {
			return;
		}
		State state = STATES.get(player.getUUID());
		if (state == null || state.stillSince < 0 || CombatResources.isStunned(player)) {
			return;
		}
		long now = KitTools.now(player);
		if (now < state.retaliateReadyAt) {
			return;
		}
		double radius = Math.max(0.0, tune("retaliate.radius", 2.0));
		List<LivingEntity> targets = KitTools.enemies(player, player.position(), radius);
		if (targets.isEmpty()) {
			return;
		}
		state.retaliateReadyAt = now + Math.max(1L, Math.round(tune("retaliate.cooldown_ticks", 10.0)));
		float amount = KitTools.damage(player, tune("retaliate.damage", 300.0), false);
		double knockback = tune("retaliate.knockback", 0.8);
		Vec3 look = player.getLookAngle();
		for (LivingEntity target : targets) {
			if (!KitTools.hit(player, target, amount, DamageKind.MAGIC)) continue;
			Vec3 away = target.position().subtract(player.position());
			double dx = away.x;
			double dz = away.z;
			double length = Math.sqrt(dx * dx + dz * dz);
			if (length < 1.0E-4) {
				dx = look.x;
				dz = look.z;
				length = Math.sqrt(dx * dx + dz * dz);
			}
			if (length < 1.0E-4) {
				dx = 0.0;
				dz = 1.0;
				length = 1.0;
			}
			target.push(dx / length * knockback, 0.2, dz / length * knockback);
		}
		ServerLevel level = (ServerLevel) player.level();
		level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(),
				SoundSource.PLAYERS, 0.8f, 1.3f);
	}

	public static boolean blocks(ServerPlayer player, DamageSource source) {
		if (source == null || !laser(player)) {
			return false;
		}
		if (source.getEntity() == player || source.getDirectEntity() == player) {
			return false;
		}
		Vec3 sourcePosition = source.getSourcePosition();
		Entity direct = source.getDirectEntity();
		if (sourcePosition == null && direct != null) {
			sourcePosition = direct.position();
		}
		if (sourcePosition == null && source.getEntity() != null) {
			sourcePosition = source.getEntity().position();
		}
		if (sourcePosition == null) {
			return false;
		}
		double dx = sourcePosition.x - player.getX();
		double dz = sourcePosition.z - player.getZ();
		double length = Math.sqrt(dx * dx + dz * dz);
		if (length < 1.0E-4) {
			return false;
		}
		Vec3 look = player.getLookAngle();
		double lookLength = Math.sqrt(look.x * look.x + look.z * look.z);
		if (lookLength < 1.0E-4) {
			return false;
		}
		double cos = (dx * look.x + dz * look.z) / (length * lookLength);
		return cos >= tune("laser.front_cos", 0.0);
	}

	public static boolean braced(ServerPlayer player) {
		if (!KitTools.is(player, CHARACTER_ID) || !player.isAlive() || player.isSpectator()
				|| CombatResources.isStunned(player)) {
			return false;
		}
		State state = STATES.get(player.getUUID());
		if (state == null || state.stillSince < 0) {
			return false;
		}
		return KitTools.now(player) - state.stillSince >= braceTicks();
	}

	public static double stillBonus(ServerPlayer player) {
		if (!braced(player)) {
			return 0.0;
		}
		State state = STATES.get(player.getUUID());
		if (state == null) {
			return 0.0;
		}
		long extraSeconds = Math.max(0L, (KitTools.now(player) - state.stillSince - braceTicks()) / 20L);
		double bonus = extraSeconds * tune("still.stack_step", 0.02);
		double cap = Math.max(0.0, tune("still.stack_cap", 0.30));
		return Math.max(0.0, Math.min(cap, bonus));
	}

	public static double rangeBonus(ServerPlayer player) {
		return braced(player) ? Math.max(0.0, tune("still.range_bonus", 0.10)) : 0.0;
	}

	public static double recoilReduction(ServerPlayer player) {
		return braced(player) ? Math.max(0.0, tune("still.recoil_reduction", 0.10)) : 0.0;
	}

	public static double reloadBonus(ServerPlayer player) {
		if (!braced(player)) {
			return 0.0;
		}
		return Math.max(0.0, tune("still.reload_bonus", 0.20)) + stillBonus(player);
	}

	public static double fireRateBonus(ServerPlayer player) {
		double bonus = stillBonus(player);
		if (shooting(player) && KitTools.rank(player) >= 2) {
			bonus += Math.max(0.0, tune("ultimate.rank2_fire_rate", 0.25));
		}
		return bonus;
	}

	public static double ammoReserveBonus(ServerPlayer player) {
		if (!KitTools.is(player, CHARACTER_ID)) {
			return 0.0;
		}
		int level = Math.max(0, Profiles.get(player).current().level);
		return level * Math.max(0.0, tune("ammo_per_level", 0.01));
	}

	public static double staminaRegenBonus(ServerPlayer player) {
		if (!KitTools.is(player, CHARACTER_ID) || !outdoors(player) || !night(player)) {
			return 0.0;
		}
		return Math.max(0.0, tune("night.stamina_bonus", 0.25));
	}

	private static boolean toggleLaser(ServerPlayer player) {
		State state = state(player);
		long now = KitTools.now(player);
		if (state.laserNextAt > 0) {
			state.laserNextAt = 0;
			return true;
		}
		if (shooting(player) || !ActionGate.canActWhileNotStunned(player)) {
			return false;
		}
		if (!KitTools.spend(player, Math.max(0.0, tune("laser.stamina", 50.0)))) {
			return false;
		}
		state.laserNextAt = now + laserIntervalTicks();
		fireLaser(player);
		return true;
	}

	private static void tickLaser(ServerPlayer player, State state, long now) {
		if (state.laserNextAt <= 0) {
			return;
		}
		if (!ActionGate.canActWhileNotStunned(player)) {
			state.laserNextAt = 0;
			return;
		}
		if (now < state.laserNextAt) {
			return;
		}
		if (!KitTools.spend(player, Math.max(0.0, tune("laser.stamina", 50.0)))) {
			state.laserNextAt = 0;
			return;
		}
		fireLaser(player);
		state.laserNextAt = now + laserIntervalTicks();
	}

	private static void fireLaser(ServerPlayer player) {
		double base = tune("laser.base_damage", 300.0);
		double perStat = tune("laser.per_stat", 3.0);
		int sum = KitTools.stat(player, "vit") + KitTools.stat(player, "pow");
		float amount = KitTools.damage(player, base + perStat * sum, false);
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		double range = Math.max(0.0, tune("laser.range", 40.0));
		double width = Math.max(0.1, tune("laser.width", 2.0));
		List<LivingEntity> targets = KitTools.enemies(player,
				eye.add(look.scale(range * 0.5)), range * 0.5 + width);
		for (LivingEntity target : targets) {
			if (onBeam(player, eye, look, target, range, width)) {
				KitTools.hit(player, target, amount, DamageKind.MAGIC);
			}
		}
	}

	private static boolean startUltimate(ServerPlayer player) {
		if (shooting(player) || !ActionGate.canActWhileNotStunned(player)) {
			return false;
		}
		dev.g2xmc.combat.CombatBackpack.close(player);
		State state = state(player);
		long now = KitTools.now(player);
		state.laserNextAt = 0;
		long duration = Math.max(1L, Math.round(tune("ultimate.duration_ticks", 200.0)));
		if (KitTools.rank(player) >= 3) {
			duration += Math.max(0L, Math.round(tune("ultimate.rank3_extra_ticks", 100.0)));
		}
		state.ultimateStartAt = now;
		state.ultimateEndAt = now + duration;
		state.standReduced = 0;
		ServerLevel level = (ServerLevel) player.level();
		level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 1.0, player.getZ(),
				24, 0.4, 0.5, 0.4, 0.02);
		level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND,
				SoundSource.PLAYERS, 0.8f, 1.2f);
		return true;
	}

	private static void tickUltimate(ServerPlayer player, State state, long now) {
		if (state.ultimateEndAt <= 0) {
			return;
		}
		if (now >= state.ultimateEndAt) {
			state.ultimateEndAt = 0;
			state.standReduced = 0;
			return;
		}
		if (KitTools.rank(player) < 2 || !braced(player)) {
			state.standReduced = 0;
			return;
		}
		long stepTicks = Math.max(1L, Math.round(tune("ultimate.rank2_tick_step", 40.0)));
		long standStart = Math.max(state.stillSince, state.ultimateStartAt);
		long steps = Math.max(0L, (now - standStart) / stepTicks);
		while (state.standReduced < steps) {
			state.standReduced++;
			double seconds = Math.max(0.0, tune("ultimate.rank2_cd_per_stat_seconds", 0.03))
					* (KitTools.stat(player, "vit") + KitTools.stat(player, "pow"));
			int ticks = (int) Math.round(seconds * 20.0);
			if (ticks > 0) {
				KitTools.reduce(player, ticks);
			}
		}
	}

	private static void tickPassiveRegen(ServerPlayer player, State state, long now) {
		if (!braced(player) || !outdoors(player)) {
			state.regenBase = -1;
			state.regenCount = 0;
			return;
		}
		long interval = Math.max(1L, Math.round(tune("still.regen_interval_ticks", 20.0)));
		if (state.regenBase < 0) {
			state.regenBase = now;
			state.regenCount = 0;
		}
		long expected = 1L + Math.max(0L, (now - state.regenBase) / interval);
		double health = Math.max(0.0, tune("still.regen_health", 2.0));
		double rawStamina = Math.max(0.0, tune("still.regen_stamina", 20.0));
		double nightMultiplier = 1.0 + staminaRegenBonus(player);
		while (state.regenCount < expected) {
			state.regenCount++;
			if (health > 0.0) {
				KitTools.heal(player, health);
			}
			double restore = rawStamina * nightMultiplier;
			if (restore > 0.0) {
				dev.g2xmc.combat.CombatResources.restoreStamina(player, restore * KitTools.tune("staminaScale", 0.1));
			}
		}
	}

	private static void updateStance(ServerPlayer player, State state, long now) {
		Vec3 position = player.position();
		if (!state.hasLast) {
			state.hasLast = true;
			state.lastX = position.x;
			state.lastY = position.y;
			state.lastZ = position.z;
			state.stillSince = now;
			return;
		}
		double dx = position.x - state.lastX;
		double dy = position.y - state.lastY;
		double dz = position.z - state.lastZ;
		state.lastX = position.x;
		state.lastY = position.y;
		state.lastZ = position.z;
		double epsilon = Math.max(0.0, tune("still.epsilon", 0.05));
		boolean moved = dx * dx + dy * dy + dz * dz > epsilon * epsilon;
		boolean stunned = CombatResources.isStunned(player);
		if (moved || stunned) {
			state.stillSince = -1;
			state.regenBase = -1;
			state.regenCount = 0;
		} else if (state.stillSince < 0) {
			state.stillSince = now;
		}
	}

	private static boolean onBeam(ServerPlayer player, Vec3 eye, Vec3 look, LivingEntity target,
			double range, double width) {
		Vec3 center = target.getBoundingBox().getCenter();
		Vec3 relative = center.subtract(eye);
		double along = relative.dot(look);
		if (along < 0.0 || along > range) {
			return false;
		}
		double radius = width + target.getBbWidth() * 0.5;
		Vec3 perpendicular = relative.subtract(look.scale(along));
		return perpendicular.lengthSqr() <= radius * radius;
	}

	private static void trueDamage(ServerPlayer player, LivingEntity target, float amount) {
		if (amount <= 0.0f) {
			return;
		}
		ServerLevel level = (ServerLevel) player.level();
		DamageSource source = level.damageSources().source(DamageKind.RANGED.damageType(), player, player);
		target.invulnerableTime = 0;
		target.hurtServer(level, source, amount);
	}

	private static long braceTicks() {
		return Math.max(1L, Math.round(tune("still.brace_ticks", 20.0)));
	}

	private static long laserIntervalTicks() {
		return Math.max(1L, Math.round(tune("laser.interval_ticks", 4.0)));
	}

	private static boolean outdoors(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		int x = player.blockPosition().getX();
		int y = player.blockPosition().getY();
		int z = player.blockPosition().getZ();
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) <= y;
	}

	private static boolean night(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		long time = Level.OVERWORLD.equals(level.dimension())
				? Math.floorMod(level.getDefaultClockTime(), 24000L)
				: level.getGameTime() % 24000L;
		return time >= 13000L && time <= 23000L;
	}
}
