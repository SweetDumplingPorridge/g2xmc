package dev.g2xmc.combat;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.skill.AyaKit;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Direction, ground and collision rules for the roll and slide actions. */
final class SlideMotion {
	static final int ROLL_TICKS = CombatRoll.ROLL_TICKS;
	static final int SLIDE_TICKS = CombatRoll.SLIDE_TICKS;
	/** Fraction of peak speed kept on the final active tick of the curve. */
	static final double END_SPEED_FRACTION = 0.2;
	private static final double GROUND_PROBE = 0.08;
	private static final double WALL_PROBE = 0.25;
	private static final double EPS = 1.0E-9;

	private SlideMotion() {
	}

	static int actionTicks(ServerPlayer player, boolean slide) {
		ServerConfig.Combat.Roll config = ServerConfig.current().combat().roll();
		if (slide) return AyaKit.slideTicks(player, config.slideTicks());
		var input = player.getLastClientInput();
		boolean lateral = input.left() != input.right() && !input.forward() && !input.backward();
		return lateral ? Math.max(1, Math.round(config.rollTicks() * 16f / 18f)) : config.rollTicks();
	}

	/** Decelerating per-tick speed shared by the roll and slide curves. */
	static double curveSpeed(int elapsed, int totalTicks, double peakSpeed) {
		if (totalTicks <= 1) {
			return peakSpeed;
		}
		double progress = Math.max(0.0, Math.min(1.0, (double) elapsed / (totalTicks - 1)));
		return peakSpeed * (1.0 - (1.0 - END_SPEED_FRACTION) * progress);
	}

	static void moveAlong(ServerPlayer player, Vec3 direction, double speed) {
		Vec3 motion = player.getDeltaMovement();
		player.setDeltaMovement(direction.x * speed, Math.min(0.0, motion.y), direction.z * speed);
		player.hurtMarked = true;
	}

	/** True while standing on a surface, even before the entity's first tick. */
	static boolean grounded(ServerPlayer player) {
		if (player.isPassenger()) {
			return false;
		}
		if (player.onGround()) {
			return true;
		}
		if (player.getDeltaMovement().y > 0.1) {
			return false;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		AABB probe = player.getBoundingBox().move(0.0, -GROUND_PROBE, 0.0);
		return !level.noCollision(player, probe);
	}

	/**
	 * Eight-way direction from the last movement input, relative to the view yaw.
	 * With no input it falls back to the current motion (slide) or view direction.
	 */
	static Vec3 direction(ServerPlayer player, boolean slide) {
		Vec3 forward = yawForward(player.getYRot());
		if (slide) {
			Vec3 motion = player.getDeltaMovement();
			Vec3 horizontal = new Vec3(motion.x, 0.0, motion.z);
			if (horizontal.lengthSqr() > 1.0E-6) {
				return horizontal.normalize();
			}
		}
		Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
		Input input = player.getLastClientInput();
		double front = input == null ? 0.0 : (input.forward() ? 1.0 : 0.0) - (input.backward() ? 1.0 : 0.0);
		double side = input == null ? 0.0 : (input.right() ? 1.0 : 0.0) - (input.left() ? 1.0 : 0.0);
		if (front != 0.0 || side != 0.0) {
			Vec3 chosen = forward.scale(front).add(right.scale(side));
			if (chosen.lengthSqr() > EPS) {
				return chosen.normalize();
			}
		}
		Vec3 look = player.getLookAngle();
		Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
		if (horizontal.lengthSqr() > 1.0E-6) {
			return horizontal.normalize();
		}
		return forward;
	}

	private static Vec3 yawForward(float yaw) {
		Vec3 direction = Vec3.directionFromRotation(0.0f, yaw);
		Vec3 horizontal = new Vec3(direction.x, 0.0, direction.z);
		if (horizontal.lengthSqr() < 1.0E-8) {
			return new Vec3(0.0, 0.0, 1.0);
		}
		return horizontal.normalize();
	}

	/** True when the next step along {@code direction} is blocked by a wall. */
	static boolean wallAhead(ServerPlayer player, Vec3 direction) {
		if (!(player.level() instanceof ServerLevel level) || direction.lengthSqr() < EPS) {
			return false;
		}
		Vec3 step = new Vec3(direction.x * WALL_PROBE, 0.0, direction.z * WALL_PROBE);
		AABB box = player.getBoundingBox();
		Vec3 clipped = Entity.collideBoundingBox(player, step, box, level,
				level.getEntityCollisions(player, box.expandTowards(step)));
		return clipped.lengthSqr() < step.lengthSqr() - EPS;
	}

	/** Ice keeps momentum far longer in vanilla, so the action speed is capped. */
	static boolean onIce(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		BlockPos below = player.blockPosition().below();
		BlockState state = level.getBlockState(below);
		return state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE)
				|| state.is(Blocks.BLUE_ICE) || state.is(Blocks.FROSTED_ICE);
	}

	static void capHorizontal(ServerPlayer player, double maxSpeed) {
		Vec3 motion = player.getDeltaMovement();
		double speed = Math.hypot(motion.x, motion.z);
		if (speed <= maxSpeed || speed < EPS) {
			return;
		}
		double scale = maxSpeed / speed;
		player.setDeltaMovement(motion.x * scale, motion.y, motion.z * scale);
		player.hurtMarked = true;
	}

	static void stopHorizontal(ServerPlayer player) {
		Vec3 motion = player.getDeltaMovement();
		player.setDeltaMovement(0.0, motion.y, 0.0);
		player.hurtMarked = true;
	}
}
