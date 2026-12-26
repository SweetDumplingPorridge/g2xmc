package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.net.MotionCuePayload;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.skill.YukKit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Server-authoritative silent vault. The player crouches, faces an obstacle and
 * presses jump once; the server lifts the body over the obstacle and holds the
 * landing for a short recovery without immunity or noise. Walls up to 1.5
 * blocks are supported; thin obstacles are crossed to the far side instead of
 * the top.
 */
public final class TacticalVault {
	public static final int LIFT_TICKS = 6;
	public static final int SETTLE_TICKS = 4;
	public static final int TOTAL_TICKS = LIFT_TICKS + SETTLE_TICKS;
	public static final double NORMAL_STEP_HEIGHT = 0.6;
	public static final double MAX_SURFACE_HEIGHT = 1.5;
	public static final double LANDING_NOISE_LOUDNESS = 0.4;

	private static final double MIN_FORWARD = 0.75;
	private static final double MAX_FORWARD = 1.25;
	private static final double MAX_FAR_FORWARD = 2.25;
	private static final double FORWARD_PROBE_STEP = 0.05;
	private static final double SUPPORT_PROBE = 0.05;
	private static final double GROUND_PROBE = 0.08;
	private static final double EPS = 1.0E-9;
	private static final int JUMP_INTENT_TICKS = 4;
	private static final double NEAR_EDGE_PROBE = 0.75;
	// At crouch speed a short tap can lead the obstacle by about another 0.4 blocks.
	public static final int APPROACH_TICKS = 8;
	private static final double APPROACH_PROBE = 1.15;
	private static final double SCAN_STEP = 0.02;
	private static final double SCAN_RANGE = 3.0;
	private static final double PROBE_HALF = 0.01;
	private static final double THIN_DEPTH_LIMIT = 0.95;
	private static final double TOP_CLEARANCE = 0.02;
	private static final double LANDING_MARGIN = 0.02;
	private static final int HEIGHT_LEAD_STEP = 3;
	private static final double REDIRECT_DOT = 0.5;
	private static final double[] LATERAL_PROBES = {0.0, -0.2, 0.2};

	private static final class Vault {
		final Vec3 start;
		Vec3 target;
		final Vec3 direction;
		double apexY;
		boolean overSide;
		final Vec3 topTarget;
		int step;
		boolean moving;

		Vault(Vec3 start, Vec3 target, Vec3 direction, double apexY, boolean overSide, Vec3 topTarget) {
			this.start = start;
			this.target = target;
			this.direction = direction;
			this.apexY = apexY;
			this.overSide = overSide;
			this.topTarget = topTarget;
		}
	}

	private static final class WallScan {
		final double first;
		final double last;
		final Vec3 line;
		boolean fullFootprint;

		WallScan(double first, double last, Vec3 line) {
			this.first = first;
			this.last = last;
			this.line = line;
		}

		double depth() {
			return last - first;
		}

		double farDistance() {
			return last + PROBE_HALF;
		}
	}

	private static final class State {
		boolean lastJump;
		long pressUntil = -1;
		boolean explicit;
		boolean approaching;
		int jumpIntentTicks;
		boolean jumpAirborne;
		Vault active;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private TacticalVault() {
	}

	/** Save a crouch-jump edge if a release packet overwrites it before the server tick. */
	public static void rememberPress(ServerPlayer player, Input next) {
		if (vaultRequested(next, player.getLastClientInput().jump()) && CombatState.isActive(player.getUUID())) {
			State state = STATES.computeIfAbsent(player.getUUID(), key -> new State());
			state.pressUntil = Math.max(state.pressUntil, player.level().getGameTime() + 1);
		}
	}

	/** Separate intent for a tap or a dedicated vault key. The server still plans the entire path. */
	public static void request(ServerPlayer player) {
		if (!CombatState.isActive(player.getUUID()) || player.containerMenu != player.inventoryMenu
				|| !ActionGate.canActWhileNotStunned(player)) return;
		State state = STATES.computeIfAbsent(player.getUUID(), key -> new State());
		state.explicit = true;
		state.approaching = false;
		state.pressUntil = player.level().getGameTime() + APPROACH_TICKS;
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
		long now = player.level().getGameTime();
		long deadline = state.pressUntil;
		boolean explicit = state.explicit && deadline >= now;
		boolean advancing = input != null && input.shift() && input.forward() && !input.backward();
		boolean pressed = deadline >= now && (!state.approaching || advancing);
		state.explicit = state.approaching = false;
		state.pressUntil = -1;

		if (state.active != null) {
			advance(player, state, input);
			return;
		}

		trackLanding(player, state, jumpEdge);
		if (!pressed && !vaultRequested(input, previousJump)) {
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
			if (explicit) player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("g2xmc.vault.busy"));
			return;
		}
		Vault vault = plan(player, level);
		if (vault == null) {
			// The original deadline never slides forward. Releasing crouch or forward cancels
			// the buffered request, and ordinary jump packets cannot arm it on their own.
			if (explicit && advancing && now < deadline && approachingEdge(player)) {
				state.explicit = state.approaching = true;
				state.pressUntil = deadline;
				return;
			}
			if (explicit) player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("g2xmc.vault.blocked"));
			return;
		}
		state.jumpIntentTicks = 0;
		state.jumpAirborne = false;
		vault.moving = moving(input);
		state.active = vault;
		MotionCuePayload.send(player, MotionCuePayload.VAULT, TOTAL_TICKS);
		advance(player, state, input);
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
		return input != null && input.shift() && input.jump() && !previousJump;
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

	/** Exactly the same collision test is used before suppressing the local jump. */
	public static boolean canVault(Player player) {
		return plan(player, player.level()) != null;
	}

	/** Predict only a reachable obstacle, never suppress an ordinary jump on open ground. */
	public static boolean approachingEdge(Player player) {
		Vec3 direction = horizontalDirection(player);
		Level level = player.level();
		WallScan wall = scanWall(level, player, direction, player.getY(), APPROACH_PROBE);
		if (wall == null || wall.first - projectedHalfExtent(player.getBoundingBox(), direction)
				<= NEAR_EDGE_PROBE + EPS) return false;
		return scanTop(level, player, wall, direction, player.getY()) > 0;
	}

	private static Vault plan(Player player, Level level) {
		Vec3 direction = horizontalDirection(player);
		if (direction.lengthSqr() < EPS) {
			return null;
		}
		Vec3 start = player.position();
		WallScan wall = scanWall(level, player, direction, start.y, NEAR_EDGE_PROBE);
		if (wall == null) {
			return null;
		}
		double topHeight = scanTop(level, player, wall, direction, start.y);
		if (topHeight < 0.0) {
			return null;
		}
		Vec3 topTarget = findTopTarget(player, level, direction, topHeight, wall);
		if (!wall.fullFootprint && wall.depth() < THIN_DEPTH_LIMIT) {
			Vec3 farTarget = findFarTarget(player, level, direction, wall, start.y);
			// At a cliff edge there is no floor beyond a fence. Prefer its supported
			// top when possible, without silently forcing the player into the drop.
			if (farTarget != null) {
				return new Vault(start, farTarget, direction, start.y + topHeight + TOP_CLEARANCE, true, topTarget);
			}
		}
		if (topTarget == null) {
			return null;
		}
		return new Vault(start, topTarget, direction, topTarget.y, false, topTarget);
	}

	private static WallScan scanWall(Level level, Player player, Vec3 direction, double y0, double reach) {
		Vec3 lateral = new Vec3(-direction.z, 0.0, direction.x);
		double halfExtent = projectedHalfExtent(player.getBoundingBox(), direction);
		for (double offset : LATERAL_PROBES) {
			Vec3 line = new Vec3(player.getX() + lateral.x * offset, y0, player.getZ() + lateral.z * offset);
			double first = -1.0;
			double last = -1.0;
			for (double distance = 0.0; distance <= SCAN_RANGE + EPS; distance += SCAN_STEP) {
				if (first < 0 && distance - halfExtent > reach + EPS) break;
				double x = line.x + direction.x * distance;
				double z = line.z + direction.z * distance;
				boolean hit = hits(level, player, x, y0 + NORMAL_STEP_HEIGHT + EPS,
						y0 + MAX_SURFACE_HEIGHT, z);
				if (hit) {
					if (first < 0.0) {
						first = distance;
					}
					last = distance;
				} else if (first >= 0.0) {
					break;
				}
			}
			if (first < 0.0 || first - halfExtent > reach + EPS) {
				continue;
			}
			return new WallScan(first, last, line);
		}
		return null;
	}

	private static double scanTop(Level level, Player player, WallScan wall,
			Vec3 direction, double y0) {
		// Sample the front tread. A second step beyond the landing can be taller
		// and still belong to the same continuous run of collisions.
		double distance = wall.first + Math.min(.06, wall.depth() * .5);
		double x = wall.line.x + direction.x * distance;
		double z = wall.line.z + direction.z * distance;
		// Shape heights are world coordinates and may be negative, including the entire
		// below-sea-level test arena. Keep the sentinel in relative coordinates.
		AABB column = new AABB(x - PROBE_HALF, y0 + NORMAL_STEP_HEIGHT + EPS, z - PROBE_HALF,
				x + PROBE_HALF, y0 + MAX_SURFACE_HEIGHT + EPS, z + PROBE_HALF);
		double height = 0;
		for (var shape : level.getBlockCollisions(player, column)) {
			for (AABB part : shape.toAabbs()) {
				if (!part.intersects(column)) continue;
				height = Math.max(height, part.maxY - y0);
				// An oblique probe can clip a corner of an ordinary one-block step.
				if (part.getXsize() >= 1 - EPS && part.getZsize() >= 1 - EPS) wall.fullFootprint = true;
			}
		}
		return height > NORMAL_STEP_HEIGHT && height <= MAX_SURFACE_HEIGHT + EPS ? height : -1;
	}

	private static Vec3 findTopTarget(Player player, Level level,
			Vec3 direction, double topHeight, WallScan wall) {
		AABB box = player.getBoundingBox();
		Vec3 start = player.position();
		// On approach, centre the player on a solid ledge instead of just catching a toe.
		// A fence only uses this point if the player interrupts the crossing. Stop at
		// the first supported position there, without pushing farther across the rail.
		double landing = wall.fullFootprint ? Math.clamp(wall.first + .16, MIN_FORWARD, MAX_FORWARD)
				: Math.min(MIN_FORWARD, (wall.first + wall.last) * .5);
		for (double forward = landing; forward <= MAX_FORWARD + EPS; forward += FORWARD_PROBE_STEP) {
			Vec3 target = new Vec3(start.x + direction.x * forward, start.y + topHeight,
					start.z + direction.z * forward);
			if (validLanding(level, player, box, start, target)) {
				return target;
			}
		}
		return null;
	}

	private static Vec3 findFarTarget(Player player, Level level, Vec3 direction,
			WallScan wall, double y0) {
		AABB box = player.getBoundingBox();
		Vec3 start = player.position();
		double halfExtent = projectedHalfExtent(box, direction);
		double minForward = wall.farDistance() + halfExtent + LANDING_MARGIN;
		for (double forward = minForward; forward <= MAX_FAR_FORWARD + EPS; forward += FORWARD_PROBE_STEP) {
			Vec3 target = new Vec3(start.x + direction.x * forward, y0, start.z + direction.z * forward);
			// A heel still over the fence's base block does not make a safe far landing.
			Vec3 toe = target.add(direction.scale(.22));
			if (validLanding(level, player, box, start, target)
					&& hits(level, player, toe.x, y0 - SUPPORT_PROBE, y0, toe.z)) {
				return target;
			}
		}
		return null;
	}

	private static boolean validLanding(Level level, Player player, AABB box, Vec3 start, Vec3 target) {
		AABB targetBox = box.move(target.subtract(start));
		return withinBounds(level, targetBox)
				&& level.noCollision(player, targetBox)
				&& supported(level, player, targetBox)
				&& !occupied(level, player, targetBox);
	}

	private static boolean hits(Level level, Player player, double x,
			double yMin, double yMax, double z) {
		AABB probe = new AABB(x - PROBE_HALF, yMin, z - PROBE_HALF,
				x + PROBE_HALF, yMax, z + PROBE_HALF);
		return !level.noBlockCollision(player, probe);
	}

	private static double projectedHalfExtent(AABB box, Vec3 direction) {
		double halfX = (box.maxX - box.minX) * 0.5;
		double halfZ = (box.maxZ - box.minZ) * 0.5;
		return Math.abs(direction.x) * halfX + Math.abs(direction.z) * halfZ;
	}

	private static Vec3 horizontalDirection(Player player) {
		Vec3 look = player.getLookAngle();
		Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
		if (horizontal.lengthSqr() < 1.0E-4) {
			Vec3 facing = Vec3.directionFromRotation(0.0f, player.getYRot());
			horizontal = new Vec3(facing.x, 0.0, facing.z);
		}
		return horizontal.lengthSqr() < 1.0E-8 ? Vec3.ZERO : horizontal.normalize();
	}

	private static boolean withinBounds(Level level, AABB box) {
		if (!level.getWorldBorder().isWithinBounds(box)) {
			return false;
		}
		return level.hasChunksAt((int) Math.floor(box.minX), (int) Math.floor(box.minZ),
				(int) Math.floor(box.maxX), (int) Math.floor(box.maxZ));
	}

	private static boolean supported(Level level, Player player, AABB targetBox) {
		return !level.noBlockCollision(player, targetBox.move(0.0, -SUPPORT_PROBE, 0.0));
	}

	private static boolean occupied(Level level, Player player, AABB box) {
		return !level.getEntitiesOfClass(LivingEntity.class, box,
				entity -> entity != player && entity.isAlive() && !entity.isSpectator()).isEmpty();
	}

	private static void advance(ServerPlayer player, State state, Input input) {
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
			boolean interrupt = moving(input) && (!vault.moving || redirected(player, input, vault.direction));
			if (!moving(input)) vault.moving = false;
			if (vault.overSide && vault.step >= HEIGHT_LEAD_STEP && interrupt) {
				settleOnTop(player, state, vault);
				return;
			}
			if (!tryMove(player, level, liftPosition(vault))) {
				stop(player, state);
				return;
			}
		} else if (vault.overSide) {
			if (!tryMove(player, level, settlePosition(vault))) {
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

	private static Vec3 liftPosition(Vault vault) {
		if (vault.overSide) {
			if (vault.step <= HEIGHT_LEAD_STEP) {
				double fraction = (double) vault.step / HEIGHT_LEAD_STEP;
				return new Vec3(vault.start.x,
						vault.start.y + (vault.apexY - vault.start.y) * fraction,
						vault.start.z);
			}
			double progress = (double) (vault.step - HEIGHT_LEAD_STEP) / (LIFT_TICKS - HEIGHT_LEAD_STEP);
			return new Vec3(
					vault.start.x + (vault.target.x - vault.start.x) * progress,
					vault.apexY,
					vault.start.z + (vault.target.z - vault.start.z) * progress);
		}
		double height = liftHeightFraction(vault.step);
		double forward = liftForwardFraction(vault.step);
		return new Vec3(
				vault.start.x + (vault.target.x - vault.start.x) * forward,
				vault.start.y + (vault.target.y - vault.start.y) * height,
				vault.start.z + (vault.target.z - vault.start.z) * forward);
	}

	private static Vec3 settlePosition(Vault vault) {
		double progress = (double) (vault.step - LIFT_TICKS) / SETTLE_TICKS;
		progress = Math.max(0.0, Math.min(1.0, progress));
		double y = vault.apexY + (vault.target.y - vault.apexY) * progress;
		return new Vec3(vault.target.x, y, vault.target.z);
	}

	private static void settleOnTop(ServerPlayer player, State state, Vault vault) {
		if (vault.topTarget == null || !(player.level() instanceof ServerLevel level)) {
			stop(player, state);
			return;
		}
		Vec3 top = vault.topTarget;
		AABB targetBox = player.getBoundingBox().move(top.subtract(player.position()));
		if (!withinBounds(level, targetBox) || !level.noCollision(player, targetBox)
				|| !supported(level, player, targetBox) || occupied(level, player, targetBox)
				|| !tryMove(player, level, top)) {
			stop(player, state);
			return;
		}
		vault.target = top;
		vault.apexY = top.y;
		vault.overSide = false;
		vault.step = LIFT_TICKS;
		stopMotion(player);
	}

	private static boolean moving(Input input) {
		return input != null && (input.forward() || input.backward() || input.left() || input.right());
	}

	private static boolean redirected(ServerPlayer player, Input input, Vec3 vaultDirection) {
		if (input == null) {
			return false;
		}
		double front = (input.forward() ? 1.0 : 0.0) - (input.backward() ? 1.0 : 0.0);
		double side = (input.right() ? 1.0 : 0.0) - (input.left() ? 1.0 : 0.0);
		if (front == 0.0 && side == 0.0) {
			return false;
		}
		Vec3 forward = yawForward(player.getYRot());
		Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
		Vec3 desired = forward.scale(front).add(right.scale(side));
		if (desired.lengthSqr() < EPS) {
			return false;
		}
		return desired.normalize().dot(vaultDirection) < REDIRECT_DOT;
	}

	private static Vec3 yawForward(float yaw) {
		Vec3 facing = Vec3.directionFromRotation(0.0f, yaw);
		Vec3 horizontal = new Vec3(facing.x, 0.0, facing.z);
		if (horizontal.lengthSqr() < 1.0E-8) {
			return new Vec3(0.0, 0.0, 1.0);
		}
		return horizontal.normalize();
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
		if (state.active.step < TOTAL_TICKS) MotionCuePayload.send(player, MotionCuePayload.VAULT, 0);
		state.active = null;
		stopMotion(player);
	}

	private static void stopMotion(ServerPlayer player) {
		player.setDeltaMovement(Vec3.ZERO);
		player.hurtMarked = true;
	}
}
