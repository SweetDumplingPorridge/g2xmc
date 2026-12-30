package dev.g2xmc.skill;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 铃仙 (res) kit: the escape roll, the rocket ultimate and the smoke passive.
 *
 * <p>Only the effects live here. Unlock checks and cooldown bookkeeping stay in
 * the caller, so {@link #cast} never starts a skill cooldown. Rank comes from
 * {@link KitTools#rank}; rank 0 is treated as rank I because the caller already
 * decided whether the ultimate may be used.
 *
 * <p>All state is per player and per server-thread; nothing is persisted.
 */
public final class ResKit {
	private static final String CHARACTER_ID = "res";

	private static final String KEY_Q_STAMINA = "res.q.stamina";
	private static final String KEY_Q_ROLL_DISTANCE = "res.q.rollDistance";
	private static final String KEY_Q_RADIUS = "res.q.radius";
	private static final String KEY_Q_STUN_TICKS = "res.q.stunTicks";
	private static final String KEY_Q_AGGRO_STUN_TICKS = "res.q.aggroStunTicks";
	private static final String KEY_Q_COOLDOWN_PER_STAT_SECONDS = "res.q.cooldownPerStatSeconds";

	private static final String KEY_G_BASE_DAMAGE = "res.g.baseDamage";
	private static final String KEY_G_RANGE = "res.g.range";
	private static final String KEY_G_RANGE_II = "res.g.range2";
	private static final String KEY_G_RADIUS = "res.g.radius";
	private static final String KEY_G_SELF_DAMAGE_CAP = "res.g.selfDamageCap";

	private static final String KEY_SMOKE_DURATION_TICKS = "res.smoke.durationTicks";
	private static final String KEY_SMOKE_COOLDOWN_TICKS = "res.smoke.cooldownTicks";
	private static final String KEY_SMOKE_RADIUS = "res.smoke.radius";
	private static final String KEY_SMOKE_AGGRO_CHANCE = "res.smoke.aggroChance";

	private static final class State {
		long smokeUntil;
		long viewUntil;
		boolean rocket;
		Vec3 smokeCenter;
		ResourceKey<Level> smokeDimension;
		long invulnerableUntil;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private ResKit() {
	}

	/**
	 * Executes Q ({@code ultimate == false}) or G ({@code ultimate == true}).
	 * The caller has already checked unlock, combat state and cooldown.
	 */
	public static boolean cast(ServerPlayer player, boolean ultimate) {
		if (player == null) {
			return false;
		}
		int rank = ultimate ? Math.max(1, KitTools.rank(player)) : 0;
		return cast(player, ultimate, rank);
	}

	/** Rank-injecting entry point for GameTests; production callers use the two-arg form. */
	static boolean cast(ServerPlayer player, boolean ultimate, int rank) {
		if (player == null || !player.isAlive() || !KitTools.is(player, CHARACTER_ID)) {
			return false;
		}
		boolean cast = ultimate ? castRocket(player, Math.max(1, rank)) : castEscape(player);
		if (cast && player.isAlive()) {
			State state = state(player);
			int duration = castDuration(ultimate);
			state.rocket = ultimate;
			state.viewUntil = KitTools.now(player) + duration;
		}
		return cast;
	}

	static boolean rocketPose(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && state.rocket;
	}

	static int castDuration(boolean rocket) {
		return Math.clamp(rocket ? ticks("res.g.view_ticks", 12) : ticks("res.q.view_ticks", 18), 1, 1200);
	}

	static boolean showingCast(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && state.viewUntil > KitTools.now(player);
	}

	/** Per-player tick: expires the smoke cover. */
	public static void tick(ServerPlayer player) {
		if (player == null) {
			return;
		}
		State state = STATES.get(player.getUUID());
		if (state == null) {
			return;
		}
		long now = KitTools.now(player);
		if (state.smokeUntil > 0 && now >= state.smokeUntil) {
			state.smokeUntil = 0;
			state.smokeCenter = null;
			state.smokeDimension = null;
		}
		if (state.invulnerableUntil > 0 && now >= state.invulnerableUntil) {
			state.invulnerableUntil = 0;
		}
		if (state.smokeUntil == 0 && state.invulnerableUntil == 0 && state.viewUntil <= now) {
			STATES.remove(player.getUUID());
		}
	}

	/** Clear the cloud on combat exit. Its cooldown lives on the player. */
	public static void clear(ServerPlayer player) {
		if (player != null) STATES.remove(player.getUUID());
	}

	/** Drops every piece of this kit's state for the player, cooldown included. */
	static void forget(ServerPlayer player) {
		if (player != null) {
			SkillTimers.begin(player, "res_smoke", 0);
			STATES.remove(player.getUUID());
		}
	}

	/**
	 * Passive smoke. Called before a hit is applied: returns {@code true} when the
	 * hit is cancelled and a five-second cloud is created.
	 */
	public static boolean smoke(ServerPlayer player) {
		if (player == null || !player.isAlive() || !KitTools.is(player, CHARACTER_ID)) {
			return false;
		}
		State state = state(player);
		long now = KitTools.now(player);
		if (SkillTimers.remaining(player, "res_smoke") > 0) {
			return false;
		}
		SkillTimers.begin(player, "res_smoke", ticks(KEY_SMOKE_COOLDOWN_TICKS, 2400.0));
		state.smokeUntil = now + ticks(KEY_SMOKE_DURATION_TICKS, 100.0);
		state.smokeCenter = player.position();
		state.smokeDimension = player.level().dimension();

		double radius = radius(KEY_SMOKE_RADIUS, 4.0);
		dropSmokeAggro(player, radius);
		ServerLevel level = (ServerLevel) player.level();
		level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.6, player.getZ(),
				60, radius * 0.5, 0.8, radius * 0.5, 0.02);
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
				SoundSource.PLAYERS, 0.5f, 0.8f);
		NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.SKILL, 0.6));
		return true;
	}

	/** True while the player stands in any active res smoke cloud. */
	public static boolean inSmoke(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		long now = KitTools.now(player);
		double radius = radius(KEY_SMOKE_RADIUS, 4.0);
		double radiusSqr = radius * radius;
		for (var entry : STATES.entrySet()) {
			State state = entry.getValue();
			if (state.smokeUntil <= now || state.smokeCenter == null || state.smokeDimension == null) {
				continue;
			}
			if (!player.level().dimension().equals(state.smokeDimension)) {
				continue;
			}
			if (player.position().distanceToSqr(state.smokeCenter) <= radiusSqr) {
				if (player.getUUID().equals(entry.getKey())) return true;
				var caster = player.level().getServer().getPlayerList().getPlayer(entry.getKey());
				if (caster != null && (caster.isAlliedTo(player) || !caster.canHarmPlayer(player))) return true;
			}
		}
		return false;
	}

	/** The kit's own invulnerability window, not the stagger immunity handled elsewhere. */
	public static boolean invulnerable(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		State state = STATES.get(player.getUUID());
		return state != null && state.invulnerableUntil > KitTools.now(player);
	}

	/**
	 * Cooldown the caller should record after a successful cast, in ticks.
	 * Q: {@code 60 - 0.1 * (INT + DEX)} seconds. G: 60 seconds.
	 */
	public static int cooldownTicks(ServerPlayer player, boolean ultimate) {
		if (player == null) {
			return 1;
		}
		int base = Skills.of(ultimate ? "res_ultimate" : "res_active").cooldownTicks();
		return ultimate ? base : activeCooldown(player, base);
	}

	static int activeCooldown(ServerPlayer player, int baseTicks) {
		return activeCooldown(baseTicks, KitTools.stat(player, "int") + KitTools.stat(player, "dex"));
	}

	static int activeCooldown(int baseTicks, int sum) {
		double perStat = KitTools.tune(KEY_Q_COOLDOWN_PER_STAT_SECONDS, 0.1);
		long discount = Math.round(perStat * sum * 20);
		return (int) Math.max(1L, baseTicks - discount);
	}

	static double rocketRange(int rank) {
		return rank >= 2 ? KitTools.tune(KEY_G_RANGE_II, 50.0) : KitTools.tune(KEY_G_RANGE, 30.0);
	}

	static int rocketCount(int rank) {
		return rank >= 3 ? 2 : 1;
	}

	private static boolean castEscape(ServerPlayer player) {
		double cost = KitTools.tune(KEY_Q_STAMINA, 200.0);
		if (!KitTools.spend(player, cost)) {
			player.sendOverlayMessage(Component.literal("耐力不足 — 无法后滚"));
			return false;
		}

		ServerLevel level = (ServerLevel) player.level();
		Vec3 center = player.position();
		double radius = radius(KEY_Q_RADIUS, 10.0);
		int stunTicks = ticks(KEY_Q_STUN_TICKS, 40.0);
		int aggroTicks = stunTicks + ticks(KEY_Q_AGGRO_STUN_TICKS, 20.0);

		for (LivingEntity target : KitTools.enemies(player, center, radius)) {
			if (isBoss(target)) {
				continue;
			}
			int duration = stunTicks;
			if (target instanceof Mob mob && mob.getTargetUnchecked() == player) {
				duration = aggroTicks;
				dropAggro(mob);
			}
			applyStun(target, duration);
		}

		rollBack(player);
		level.sendParticles(ParticleTypes.END_ROD, center.x, center.y + 1.0, center.z,
				24, 0.5, 0.5, 0.5, 0.05);
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
				SoundSource.PLAYERS, 0.8f, 1.6f);
		NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.SKILL, 1.0));
		return true;
	}

	static void rocketRecoil(ServerLevel level, LivingEntity caster, int rank, float amount) {
		if (rank >= 2) {
			amount = Math.min(amount, (float) (Math.max(0.0, KitTools.tune(KEY_G_SELF_DAMAGE_CAP, 50.0))
					* KitTools.tune("damageScale", 0.01)));
		}
		if (!(amount > 0)) return;
		int frames = caster.invulnerableTime;
		try {
			caster.invulnerableTime = 0;
			caster.hurtServer(level, level.damageSources().magic(), amount);
		} finally {
			caster.invulnerableTime = Math.max(frames, caster.invulnerableTime);
		}
	}

	private static boolean castRocket(ServerPlayer player, int rank) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		double range = rocketRange(rank);
		Vec3 end = level.clip(new ClipContext(eye, eye.add(look.scale(range)),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();

		double base = KitTools.tune(KEY_G_BASE_DAMAGE, 2800.0);
		if (rank >= 3) {
			base += 10.0 * (KitTools.stat(player, "int") + KitTools.stat(player, "dex"));
		}
		float amount = KitTools.damage(player, base, true);
		double radius = radius(KEY_G_RADIUS, 3.0);
		List<LivingEntity> targets = KitTools.enemies(player, end, radius);

		if (amount > 0.0f) {
			for (int shot = 0; shot < rocketCount(rank); shot++) {
				for (LivingEntity target : targets) {
					KitTools.hit(player, target, amount, DamageKind.MAGIC);
				}
			}
			for (LivingEntity target : targets) {
				if (!target.isAlive()) {
					continue;
				}
				Vec3 push = target.position().subtract(end);
				if (push.lengthSqr() < 1.0E-6) {
					push = look;
				}
				target.push(push.x * 0.2, 0.3, push.z * 0.2);
			}
		}

		// Point-blank detonation hurts the caster; rank II+ caps that self damage.
		if (player.distanceToSqr(end) <= radius * radius) {
			rocketRecoil(level, player, rank, amount);
		}

		for (int i = 1; i <= 12; i++) {
			double t = i / 12.0;
			level.sendParticles(ParticleTypes.END_ROD,
					eye.x + (end.x - eye.x) * t,
					eye.y + (end.y - eye.y) * t,
					eye.z + (end.z - eye.z) * t,
					1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 4, 1.0, 1.0, 1.0, 0.0);
		level.playSound(null, end.x, end.y, end.z, SoundEvents.GENERIC_EXPLODE.value(),
				SoundSource.PLAYERS, 1.0f, 1.0f);
		NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.FIRE, 2.0));
		return true;
	}

	private static boolean isBoss(LivingEntity target) {
		return target instanceof Mob mob && Necromorphs.isBoss(mob);
	}

	static void applyStun(LivingEntity target, int durationTicks) {
		if (durationTicks <= 0) {
			return;
		}
		target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, durationTicks, 0));
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, durationTicks, 6));
		target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, durationTicks, 1));
	}

	private static void dropAggro(Mob mob) {
		mob.setTarget(null);
		Necromorphs.clearTargetForHearing(mob);
	}

	private static void dropSmokeAggro(ServerPlayer player, double radius) {
		double chance = Math.max(0.0, Math.min(1.0, KitTools.tune(KEY_SMOKE_AGGRO_CHANCE, 0.5)));
		for (LivingEntity target : KitTools.enemies(player, player.position(), radius)) {
			if (!(target instanceof Mob mob) || isBoss(mob)) {
				continue;
			}
			if (mob.getTargetUnchecked() == player && player.getRandom().nextDouble() < chance) {
				dropAggro(mob);
			}
		}
	}

	/** Four-block safe back-step; collision uses the player's own hitbox. */
	private static void rollBack(ServerPlayer player) {
		Vec3 look = player.getLookAngle();
		Vec3 horizontal = new Vec3(-look.x, 0.0, -look.z);
		if (horizontal.lengthSqr() < 1.0E-8) {
			Vec3 fallback = Vec3.directionFromRotation(0.0f, player.getYRot());
			horizontal = new Vec3(-fallback.x, 0.0, -fallback.z);
		}
		if (horizontal.lengthSqr() < 1.0E-8) {
			horizontal = new Vec3(0.0, 0.0, -1.0);
		}
		horizontal = horizontal.normalize().scale(0.25);

		ServerLevel level = (ServerLevel) player.level();
		int steps = (int) Math.max(0L, Math.min(64L, Math.round(
				Math.max(0.0, KitTools.tune(KEY_Q_ROLL_DISTANCE, 4.0)) / 0.25)));
		Vec3 destination = player.position();
		AABB box = player.getBoundingBox();
		for (int i = 0; i < steps; i++) {
			AABB next = box.move(horizontal);
			if (!level.getWorldBorder().isWithinBounds(next)
					|| !level.hasChunksAt((int) Math.floor(next.minX), (int) Math.floor(next.minZ),
							(int) Math.floor(next.maxX), (int) Math.floor(next.maxZ))) {
				break;
			}
			Vec3 clipped = Entity.collideBoundingBox(player, horizontal, box, level,
					level.getEntityCollisions(player, box.expandTowards(horizontal)));
			if (clipped.subtract(horizontal).lengthSqr() > 1.0E-12 || !level.noCollision(player, next)) {
				break;
			}
			destination = destination.add(horizontal);
			box = next;
		}
		if (destination.distanceToSqr(player.position()) < 1.0E-8) {
			return;
		}
		player.teleportTo(destination.x, destination.y, destination.z);
		level.sendParticles(ParticleTypes.CLOUD, destination.x, destination.y + 0.2, destination.z,
				12, 0.3, 0.1, 0.3, 0.02);
	}

	private static State state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), key -> new State());
	}

	private static int ticks(String key, double fallback) {
		return (int) Math.max(0L, Math.round(KitTools.tune(key, fallback)));
	}

	private static double radius(String key, double fallback) {
		return Math.max(0.0, KitTools.tune(key, fallback));
	}
}
