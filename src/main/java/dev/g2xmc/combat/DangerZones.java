package dev.g2xmc.combat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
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
 *
 * <h2>Ownership: one list per dimension</h2>
 * A zone belongs to the level that created it. The countdown, the strike and the
 * client broadcast all read that one list. Before the split there was a single
 * global list while the server tick loop visits every level, so a zone advanced
 * once per level (three times faster with overworld + nether + end loaded) and
 * could strike in a different dimension at the same coordinates.
 */
public final class DangerZones {
	/** Telegraph duration in ticks; the client draws the shrinking ring over it. */
	public static final int TELEGRAPH_TICKS = 30;
	public static final double DEFAULT_RADIUS = 4.0;
	public static final double STRIKE_DAMAGE = 4.0;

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

	/** Zones per dimension; see the class comment for why this is not one list. */
	private static final Map<ResourceKey<Level>, List<Zone>> ACTIVE = new HashMap<>();

	private DangerZones() {
	}

	private static List<Zone> zones(ServerLevel level) {
		return ACTIVE.computeIfAbsent(level.dimension(), key -> new ArrayList<>());
	}

	/**
	 * Announces a zone under {@code target}. Damage is applied by {@link #tick}
	 * once the telegraph elapses, so there is telegraph time to move away.
	 */
	public static Zone announce(ServerLevel level, LivingEntity caster, Vec3 center, double radius) {
		Zone zone = new Zone(center, radius, caster.getUUID(),
				ServerConfig.current().combat().dangerZone().telegraphTicks());
		List<Zone> owned = zones(level);
		owned.add(zone);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y + 0.2, center.z,
				12, radius * 0.4, 0.05, radius * 0.4, 0.0);
		level.playSound(null, caster.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE,
				0.9f, 0.7f);
		dev.g2xmc.net.DangerZonePayload.broadcast(level, List.copyOf(owned));
		return zone;
	}

	/**
	 * Advances this level's zones by one server tick: decrements countdowns and
	 * strikes the zones that reached zero. Called once per server tick for each
	 * level, and only touches the zones that level owns.
	 */
	public static void tick(ServerLevel level) {
		List<Zone> owned = ACTIVE.get(level.dimension());
		if (owned == null || owned.isEmpty()) {
			return;
		}
		boolean changed = false;
		for (Zone zone : List.copyOf(owned)) {
			zone.ticksRemaining--;
			if (!zone.isExpired()) {
				continue;
			}
			owned.remove(zone);
			changed = true;
			strike(level, zone);
		}
		if (changed) {
			dev.g2xmc.net.DangerZonePayload.broadcast(level, List.copyOf(owned));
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
			victim.hurtServer(level, level.damageSources().generic(),
					(float) ServerConfig.current().combat().dangerZone().damage());
		}
		level.sendParticles(ParticleTypes.EXPLOSION, zone.center().x, zone.center().y + 0.3, zone.center().z,
				4, zone.radius() * 0.5, 0.1, zone.radius() * 0.5, 0.0);
		level.playSound(null, net.minecraft.core.BlockPos.containing(zone.center()),
				SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.8f, 0.9f);
		// S5 (D94): the strike resolves with an explosion, so it emits the same event
		// kind as a bomber detonation through the same bus. The caster is the source;
		// the zone itself carries no player attribution by design.
		dev.g2xmc.noise.NoiseBus.emit(level, dev.g2xmc.noise.NoiseEvent.of(level,
				dev.g2xmc.noise.NoiseKind.EXPLOSION, zone.center(), java.util.Optional.of(zone.caster()),
				dev.g2xmc.noise.NoiseEvent.EXPLOSION_BASE_LOUDNESS, dev.g2xmc.noise.NoiseEvent.MAX_MULTIPLIER));
	}

	/** Zones owned by one level, for the payload and for tests. */
	public static List<Zone> active(ServerLevel level) {
		List<Zone> owned = ACTIVE.get(level.dimension());
		return owned == null ? List.of() : Collections.unmodifiableList(owned);
	}

	/** Every zone across all dimensions; diagnostics and tests that predate the split. */
	public static List<Zone> active() {
		List<Zone> all = new ArrayList<>();
		for (List<Zone> owned : ACTIVE.values()) {
			all.addAll(owned);
		}
		return Collections.unmodifiableList(all);
	}

	/** Drops every zone in every dimension; used on server stop. */
	public static int clear() {
		int dropped = 0;
		for (List<Zone> owned : ACTIVE.values()) {
			dropped += owned.size();
		}
		ACTIVE.clear();
		return dropped;
	}

	/** Drops one level's zones, so a test cannot inherit another test's data. */
	public static int clear(ServerLevel level) {
		List<Zone> owned = ACTIVE.remove(level.dimension());
		return owned == null ? 0 : owned.size();
	}
}
