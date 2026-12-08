package dev.g2xmc.noise;

import java.util.List;

import dev.g2xmc.G2xmc;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Minimal noise bus of the slice. The full design replaces {@link #radius}
 * with a pluggable NoiseModel; the call sites and the "noise attracts infected"
 * behaviour stay the same.
 */
public final class NoiseBus {
	/** Ticks of the last emission, per level, used by the debug command. */
	private static Vec3 lastPosition = Vec3.ZERO;
	private static double lastRadius;

	private NoiseBus() {
	}

	public static void emit(ServerLevel level, Vec3 position, NoiseKind kind, double loudness) {
		double radius = radius(loudness, kind);
		lastPosition = position;
		lastRadius = radius;

		if (level.getGameTime() % 4 == 0) {
			level.sendParticles(ParticleTypes.NOTE, position.x, position.y + 1.0, position.z,
					3, 0.2, 0.2, 0.2, 0.0);
		}

		AABB area = AABB.ofSize(position, radius * 2, radius, radius * 2);
		List<Mob> mobs = level.getEntitiesOfClass(Mob.class, area, mob -> mob.isAlive());
		for (Mob mob : mobs) {
			if (!mob.entityTags().contains("g2_infected")) {
				continue;
			}
			Player nearest = level.players().stream()
					.filter(Player::isAlive)
					.filter(p -> p.distanceToSqr(mob) <= radius * radius)
					.min((a, b) -> Double.compare(a.distanceToSqr(mob), b.distanceToSqr(mob)))
					.orElse(null);
			if (nearest != null && nearest.isAlive()) {
				mob.setTarget(nearest);
			}
		}
		G2xmc.LOGGER.debug("noise {} loudness={} radius={} at {}", kind, loudness, radius, position);
	}

	/** Placeholder linear model: 8 blocks per unit of loudness, per-kind weight. */
	public static double radius(double loudness, NoiseKind kind) {
		double weight = switch (kind) {
			case FIRE -> 1.4;
			case RELOAD -> 0.6;
			case MOVE -> 0.5;
			case BLOCK -> 0.8;
			case SKILL -> 1.0;
			case HURT -> 0.7;
		};
		return Math.max(0.0, loudness * weight * 8.0);
	}

	public static Vec3 lastPosition() {
		return lastPosition;
	}

	public static double lastRadius() {
		return lastRadius;
	}

	/**
	 * Drops the last-emission record.
	 *
	 * <p>Called from {@code ServerState.reset} so the debug readout cannot show a
	 * position from a previous run (D34: every static table needs an end-of-life
	 * statement). Deliberately <b>not</b> called when a single player disconnects —
	 * this is one server-scoped record, not per-player state, so one player leaving
	 * must not wipe what the others' debug command reads.
	 *
	 * @return 1 when a record was actually dropped, 0 when there was nothing to drop,
	 *         so the shutdown log does not claim it discarded something it never had
	 */
	public static int clear() {
		boolean had = lastRadius != 0.0 || !lastPosition.equals(Vec3.ZERO);
		lastPosition = Vec3.ZERO;
		lastRadius = 0.0;
		return had ? 1 : 0;
	}
}
