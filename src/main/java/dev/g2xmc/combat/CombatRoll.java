package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Combat roll: a short burst of velocity with brief invulnerability.
 *
 * <p>Implemented on the server by setting the player's delta movement, not by a
 * Mixin into {@code LivingEntity#travel}. Fabric has no player-movement event,
 * and `AGENTS.md` §4 asks for a Mixin only after proving no API exists; the
 * velocity approach uses only vanilla public API and is therefore preferred for
 * the first version (review §3.3). Vanilla friction and collision still apply,
 * so the roll cannot tunnel through walls.
 *
 * <p>The invulnerability window is the original game's DEX 「翻滚无敌」 property
 * expressed in ticks. It uses {@code hurtTime} style immunity via
 * {@code invulnerableTime}: a short window is enough for the "i-frames" feel
 * without making the player permanently immune.
 */
public final class CombatRoll {
	/** Original DEX stat is in 1/4-second units; this is the per-roll base window. */
	public static final int INVULNERABLE_TICKS = 8;
	/** Horizontal speed in blocks/tick handed to the player. */
	public static final double ROLL_SPEED = 1.2;
	public static final int COOLDOWN_TICKS = 20;

	private static final Map<UUID, Long> READY_AT = new HashMap<>();

	private CombatRoll() {
	}

	/**
	 * Rolls in the player's current horizontal facing.
	 *
	 * @return {@code true} when a roll actually happened
	 */
	public static boolean roll(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		long now = level.getGameTime();
		long readyAt = READY_AT.getOrDefault(player.getUUID(), 0L);
		if (now < readyAt) {
			return false;
		}
		READY_AT.put(player.getUUID(), now + COOLDOWN_TICKS);

		Vec3 look = player.getLookAngle();
		Vec3 horizontal = new Vec3(look.x, 0, look.z);
		if (horizontal.lengthSqr() < 1.0E-4) {
			horizontal = Vec3.directionFromRotation(0, player.getYRot());
			horizontal = new Vec3(horizontal.x, 0, horizontal.z);
		}
		horizontal = horizontal.normalize().scale(ROLL_SPEED);

		// Keep any vertical motion (e.g. mid-air roll) but add a small hop so the
		// roll reads as an evasive move rather than a slide.
		double vy = Math.max(player.getDeltaMovement().y, 0.12);
		player.setDeltaMovement(horizontal.x, vy, horizontal.z);
		player.hurtMarked = true;
		player.invulnerableTime = Math.max(player.invulnerableTime, INVULNERABLE_TICKS);

		level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.2, player.getZ(),
				18, 0.3, 0.1, 0.3, 0.05);
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS,
				0.6f, 1.6f);
		return true;
	}

	public static long remaining(UUID player, long gameTime) {
		return Math.max(0L, READY_AT.getOrDefault(player, 0L) - gameTime);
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
