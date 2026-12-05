package dev.g2xmc.combat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Telegraph -> strike danger zones.
 *
 * <p>A "danger zone" is an area an enemy is about to hit: it is announced with a
 * countdown (the telegraph) and only then resolves. The review asked for
 * "可以看到 boss 攻击的危险区域", and since no Boss framework is authorized yet
 * (PLAN §7 decision 3), the caster is an elite necromorph using a slam attack.
 *
 * <p>The server owns the whole lifecycle: it stores pending zones, broadcasts a
 * {@link net.g2xmc.net.DangerZonePayload} so the client can draw them, and
 * applies damage when the countdown reaches zero. The client only renders.
 *
 * <p>The countdown is an explicit tick counter decremented once per server tick,
 * not an absolute {@code gameTime} deadline: {@code gameTime} does not advance in
 * every context (a GameTest level freezes it), while the server tick event always
 * fires. A tick counter also matches the unit the renderer draws with.
 */
public final class DangerZones {
	/** Telegraph duration in ticks; the client draws the shrinking ring over it. */
	public static final int TELEGRAPH_TICKS = 30;
	public static final double DEFAULT_RADIUS = 4.0;

	/** Mutable because the countdown advances every tick. */
	public static final class Zone {
		private final Vec3 center;
		private final double radius;
		private final UUID caster;
		private int ticksRemaining;

		private Zone(Vec3 center, double radius, UUID caster, int ticksRemaining) {
			this.center = center;
			this.radius = radius;
			this.caster = caster;
			this.ticksRemaining = ticksRemaining;
		}

		public Vec3 center() {
			return center;
		}

		public double radius() {
			return radius;
		}

		public UUID caster() {
			return caster;
		}

		public int ticksRemaining() {
			return ticksRemaining;
		}

		public boolean isExpired() {
			return ticksRemaining <= 0;
		}
	}

	private static final List<Zone> ACTIVE = new ArrayList<>();

	private DangerZones() {
	}

	/**
	 * Announces a zone under {@code target}. Damage is applied by {@link #tick}
	 * once the telegraph elapses, so there is telegraph time to move away.
	 */
	public static Zone announce(ServerLevel level, LivingEntity caster, Vec3 center, double radius) {
		Zone zone = new Zone(center, radius, caster.getUUID(), TELEGRAPH_TICKS);
		ACTIVE.add(zone);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y + 0.2, center.z,
				12, radius * 0.4, 0.05, radius * 0.4, 0.0);
		level.playSound(null, caster.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE,
				0.9f, 0.7f);
		dev.g2xmc.net.DangerZonePayload.broadcast(level, ACTIVE);
		return zone;
	}

	/**
	 * Advances the zones by one server tick: decrements countdowns and strikes the
	 * zones that reached zero. Called once per server tick for each level.
	 */
	public static void tick(ServerLevel level) {
		if (ACTIVE.isEmpty()) {
			return;
		}
		boolean changed = false;
		for (Zone zone : List.copyOf(ACTIVE)) {
			zone.ticksRemaining--;
			if (!zone.isExpired()) {
				continue;
			}
			ACTIVE.remove(zone);
			changed = true;
			strike(level, zone);
		}
		if (changed) {
			dev.g2xmc.net.DangerZonePayload.broadcast(level, ACTIVE);
		}
	}

	private static void strike(ServerLevel level, Zone zone) {
		// A slam hits whatever is standing in the circle: players and mobs alike.
		// The caster is skipped so it cannot hurt itself.
		AABB area = AABB.ofSize(zone.center(), zone.radius() * 2, zone.radius() * 2, zone.radius() * 2);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, area)) {
			if (victim.getUUID().equals(zone.caster())) {
				continue;
			}
			if (victim.position().distanceTo(zone.center()) > zone.radius()) {
				continue;
			}
			victim.hurtServer(level, level.damageSources().generic(), 4.0f);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, zone.center().x, zone.center().y + 0.3, zone.center().z,
				4, zone.radius() * 0.5, 0.1, zone.radius() * 0.5, 0.0);
		level.playSound(null, net.minecraft.core.BlockPos.containing(zone.center()),
				SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.8f, 0.9f);
	}

	public static List<Zone> active() {
		return Collections.unmodifiableList(ACTIVE);
	}

	/** Drops every zone; used on server stop and between test cases. */
	public static int clear() {
		int dropped = ACTIVE.size();
		ACTIVE.clear();
		return dropped;
	}
}
