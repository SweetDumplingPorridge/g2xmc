package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.skill.YukKit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Server-authoritative silent one-block vault. The player crouches, faces an
 * obstacle, moves forward and presses jump once; the server lifts the body over
 * six ticks and holds the landing for four ticks without immunity or noise.
 */
public final class TacticalVault {
	public static final int LIFT_TICKS = 6;
	public static final int SETTLE_TICKS = 4;
	public static final int TOTAL_TICKS = LIFT_TICKS + SETTLE_TICKS;
	public static final double NORMAL_STEP_HEIGHT = 0.6;
	public static final double MAX_SURFACE_HEIGHT = 1.0;
	public static final double LANDING_NOISE_LOUDNESS = 0.4;

	private static final int HEIGHT_STEPS = 20;
	private static final double MIN_FORWARD = 0.75;
	private static final double MAX_FORWARD = 1.25;
	private static final double FORWARD_PROBE_STEP = 0.1;
	private static final double WALL_PROBE = 0.4;
	private static final double SUPPORT_PROBE = 0.05;
	private static final double GROUND_PROBE = 0.08;
	private static final double EPS = 1.0E-9;
	private static final int JUMP_INTENT_TICKS = 4;

	private static final class Vault {
		final Vec3 start;
		final Vec3 target;
		int step;

		Vault(Vec3 start, Vec3 target) {
			this.start = start;
			this.target = target;
		}
	}

	private static final class State {
		boolean lastJump;
		int jumpIntentTicks;
		boolean jumpAirborne;
		Vault active;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private TacticalVault() {
	}

	/** Called once per combat tick for every active, standing player. */
	public static void tick(ServerPlayer player) {
		if (player == null) {
			return;
		}
		State state = STATES.computeIfAbsent(player.getUUID(), key -> new State());
		Input input = player.getLastClientInput();
		boolean previousJump = state.lastJump;
		boolean jumpDown = input != null && input.jump();
		boolean jumpEdge = jumpDown && !previousJump;
		state.lastJump = jumpDown;

		if (state.active != null) {
			advance(player, state);
			return;
		}

		trackLanding(player, state, jumpEdge);
		if (!vaultRequested(input, previousJump)) {
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		if (!CombatState.isActive(player.getUUID()) || !ActionGate.canAct(player)
				|| CombatResources.isStunned(player) || YukKit.restricted(player)
				|| SlideState.busy(player) || !grounded(player) || player.isPassenger() || player.onClimbable()
				|| player.isSleeping() || player.isInWater()
				|| EmergencyTreatment.busy(player) || CombatEating.isEating(player)) {
			return;
		}
		Vault vault = plan(player, level);
		if (vault == null) {
			return;
		}
		state.jumpIntentTicks = 0;
		state.jumpAirborne = false;
		state.active = vault;
		advance(player, state);
	}

	/** True while this player is inside a vault, including its settle ticks. */
	public static boolean busy(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		State state = STATES.get(player.getUUID());
		return state != null && state.active != null;
	}

	/** Drops the action and its input edge state on exit, death, or disconnect. */
	public static void clear(UUID id) {
		if (id != null) {
			STATES.remove(id);
		}
	}

	/** Server-stop sweep; returns how many players were mid-vault. */
	public static int clearAll() {
		int dropped = 0;
		for (State state : STATES.values()) {
			if (state.active != null) {
				dropped++;
			}
		}
		STATES.clear();
		return dropped;
	}

	static boolean vaultRequested(Input input, boolean previousJump) {
		return input != null && input.forward() && input.shift() && input.jump() && !previousJump;
	}

	static double liftHeightFraction(int step) {
		if (step <= 0) {
			return 0.0;
		}
		if (step >= LIFT_TICKS) {
			return 1.0;
		}
		return Math.min(1.0, (double) step / LIFT_TICKS * 2.0);
	}

	static double liftForwardFraction(int step) {
		if (step <= 0) {
			return 0.0;
		}
		if (step >= LIFT_TICKS) {
			return 1.0;
		}
		double progress = (double) step / LIFT_TICKS;
		return Math.max(0.0, (progress - 0.5) * 2.0);
	}

	static boolean isSettleTick(int step) {
		return step > LIFT_TICKS && step <= TOTAL_TICKS;
	}

	private static void trackLanding(ServerPlayer player, State state, boolean jumpEdge) {
		boolean grounded = grounded(player);
		if (jumpEdge && (grounded || player.getDeltaMovement().y > 0.05)) {
			state.jumpIntentTicks = JUMP_INTENT_TICKS;
		} else if (state.jumpIntentTicks > 0) {
			state.jumpIntentTicks--;
		}
		if (!grounded) {
			if (state.jumpIntentTicks > 0 || state.jumpAirborne) {
				state.jumpAirborne = true;
				state.jumpIntentTicks = 0;
			}
			return;
		}
		if (state.jumpAirborne) {
			state.jumpAirborne = false;
			state.jumpIntentTicks = 0;
			if (CombatState.isActive(player.getUUID()) && player.level() instanceof ServerLevel level) {
				NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.MOVE, LANDING_NOISE_LOUDNESS));
			}
		}
	}

	private static boolean grounded(ServerPlayer player) {
		if (player.isPassenger()) {
			return false;
		}
		if (player.onGround()) {
			return true;
		}
		if (player.getDeltaMovement().y > 0.1 || !(player.level() instanceof ServerLevel level)) {
			return false;
		}
		return !level.noCollision(player, player.getBoundingBox().move(0.0, -GROUND_PROBE, 0.0));
	}

	private static Vault plan(ServerPlayer player, ServerLevel level) {
		Vec3 direction = horizontalDirection(player);
		if (direction.lengthSqr() < EPS) {
			return null;
		}
		AABB box = player.getBoundingBox();
		Vec3 probe = new Vec3(direction.x * WALL_PROBE, 0.0, direction.z * WALL_PROBE);
		if (level.noCollision(player, box.move(probe))) {
			return null;
		}
		int minHeight = (int) Math.round(NORMAL_STEP_HEIGHT / MAX_SURFACE_HEIGHT * HEIGHT_STEPS) + 1;
		for (int forwardIndex = 0; ; forwardIndex++) {
			double forward = MIN_FORWARD + FORWARD_PROBE_STEP * forwardIndex;
			if (forward > MAX_FORWARD + EPS) {
				break;
			}
			for (int heightIndex = minHeight; heightIndex <= HEIGHT_STEPS; heightIndex++) {
				double height = MAX_SURFACE_HEIGHT * heightIndex / HEIGHT_STEPS;
				Vec3 target = new Vec3(
						player.getX() + direction.x * forward,
						player.getY() + height,
						player.getZ() + direction.z * forward);
				AABB targetBox = box.move(target.subtract(player.position()));
				if (!withinBounds(level, targetBox)
						|| !level.noCollision(player, targetBox)
						|| !supported(level, player, targetBox)
						|| occupied(level, player, targetBox)) {
					continue;
				}
				return new Vault(player.position(), target);
			}
		}
		return null;
	}

	private static Vec3 horizontalDirection(ServerPlayer player) {
		Vec3 look = player.getLookAngle();
		Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
		if (horizontal.lengthSqr() < 1.0E-4) {
			Vec3 facing = Vec3.directionFromRotation(0.0f, player.getYRot());
			horizontal = new Vec3(facing.x, 0.0, facing.z);
		}
		return horizontal.lengthSqr() < 1.0E-8 ? Vec3.ZERO : horizontal.normalize();
	}

	private static boolean withinBounds(ServerLevel level, AABB box) {
		if (!level.getWorldBorder().isWithinBounds(box)) {
			return false;
		}
		return level.hasChunksAt((int) Math.floor(box.minX), (int) Math.floor(box.minZ),
				(int) Math.floor(box.maxX), (int) Math.floor(box.maxZ));
	}

	private static boolean supported(ServerLevel level, ServerPlayer player, AABB targetBox) {
		return !level.noCollision(player, targetBox.move(0.0, -SUPPORT_PROBE, 0.0));
	}

	private static boolean occupied(ServerLevel level, ServerPlayer player, AABB box) {
		return !level.getEntitiesOfClass(LivingEntity.class, box,
				entity -> entity != player && entity.isAlive() && !entity.isSpectator()).isEmpty();
	}

	private static void advance(ServerPlayer player, State state) {
		Vault vault = state.active;
		if (vault == null) {
			return;
		}
		if (!CombatState.isActive(player.getUUID()) || !player.isAlive() || player.isSpectator()
				|| Downed.isDowned(player) || CombatResources.isStunned(player) || YukKit.restricted(player)
				|| player.isPassenger() || !(player.level() instanceof ServerLevel level)) {
			stop(player, state);
			return;
		}
		vault.step++;
		if (vault.step <= LIFT_TICKS) {
			double height = liftHeightFraction(vault.step);
			double forward = liftForwardFraction(vault.step);
			Vec3 desired = new Vec3(
					vault.start.x + (vault.target.x - vault.start.x) * forward,
					vault.start.y + (vault.target.y - vault.start.y) * height,
					vault.start.z + (vault.target.z - vault.start.z) * forward);
			if (!tryMove(player, level, desired)) {
				stop(player, state);
				return;
			}
		} else {
			stopMotion(player);
		}
		if (vault.step >= TOTAL_TICKS) {
			stop(player, state);
		}
	}

	private static boolean tryMove(ServerPlayer player, ServerLevel level, Vec3 desired) {
		Vec3 delta = desired.subtract(player.position());
		if (delta.lengthSqr() < EPS) {
			stopMotion(player);
			return true;
		}
		AABB next = player.getBoundingBox().move(delta);
		if (!withinBounds(level, next) || !level.noCollision(player, next)
				|| occupied(level, player, next)) {
			stopMotion(player);
			return false;
		}
		player.teleportTo(desired.x, desired.y, desired.z);
		stopMotion(player);
		return true;
	}

	private static void stop(ServerPlayer player, State state) {
		state.active = null;
		stopMotion(player);
	}

	private static void stopMotion(ServerPlayer player) {
		player.setDeltaMovement(Vec3.ZERO);
		player.hurtMarked = true;
	}
}
