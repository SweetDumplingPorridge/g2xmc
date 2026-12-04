package dev.g2xmc.combat;

import java.util.Comparator;
import java.util.List;

import dev.g2xmc.G2xmc;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseKind;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Hitscan resolution for the slice.
 *
 * <p>The original game is hitscan (no projectile entity except one boss skill),
 * so bullets travel instantly and only the nearest visible target is hit.
 * The full design keeps the same entry point but swaps the resolver for the
 * Gun Core bridge.
 */
public final class Hitscan {
	private Hitscan() {
	}

	/** Fires one round. Returns true when a shot was actually consumed. */
	public static boolean fire(ServerPlayer player, float damage, double range, double noise) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		Vec3 end = eye.add(look.scale(range));

		AABB box = new AABB(eye, end).inflate(1.0);
		List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box,
				e -> e != player && e.isAlive() && player.hasLineOfSight(e));

		candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(eye)));
		if (!candidates.isEmpty()) {
			LivingEntity target = candidates.get(0);
			target.hurtServer(level, player.damageSources().playerAttack(player), damage);
			level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0, target.getZ(),
					6, 0.2, 0.2, 0.2, 0.1);
		}

		// Tracer particles from the muzzle towards the aim point.
		for (int i = 1; i <= 6; i++) {
			double t = i / 6.0;
			double x = eye.x + (end.x - eye.x) * t;
			double y = eye.y + (end.y - eye.y) * t;
			double z = eye.z + (end.z - eye.z) * t;
			level.sendParticles(ParticleTypes.END_ROD, x, y, z, 1, 0, 0, 0, 0);
		}

		level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.35f, 2.0f);
		NoiseBus.emit(level, player.position(), NoiseKind.FIRE, noise);
		G2xmc.LOGGER.debug("hitscan by {} targets={}", player.getName().getString(), candidates.size());
		return true;
	}
}
