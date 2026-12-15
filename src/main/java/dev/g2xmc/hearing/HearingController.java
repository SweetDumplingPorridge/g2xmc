package dev.g2xmc.hearing;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.noise.HearingMemory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side owner of the per-mob alert states and the tick controller
 * (S6-2, {@code DECISIONS D101}).
 *
 * <p>State lives in a {@link WeakHashMap} keyed by the mob, so a removed body
 * can be collected and {@link #clear()} / {@code ServerState.reset} end the
 * lifetime at server stop. All methods run on the logical server thread only.
 *
 * <p><b>Who is stepped each tick.</b> The controller never scans every entity in
 * the world: it advances (1) mobs that already have a tracked state and (2) mobs
 * inside a box around a living player sized to the configured weak-vision range
 * (the only way a CALM mob can start a vision confirmation). A state far from
 * every player still advances through its own tracked entry.
 *
 * <p><b>Sound never grants a target.</b> {@link #onHeard} updates the state
 * machine with the resolved sound position; only weak-vision confirmation (or
 * an existing COMBAT target) is allowed to call {@code Mob#setTarget}. The
 * hearing box is evaluated in {@code NoiseBus}; this class only receives the
 * bodies that were in it.
 */
public final class HearingController {
	/** Per-body state; weak keys so unloaded/removed bodies do not pin entries. */
	private static final Map<Mob, HearingState> STATES = new WeakHashMap<>();

	private static HearingStateMachine machine = new HearingStateMachine(
			ServerConfig.DEFAULTS.hearing());

	private HearingController() {
	}

	/** The state machine currently in force (config-dependent). */
	public static HearingStateMachine machine() {
		return machine;
	}

	/** Installs a machine built from {@code hearing}; called when config changes. */
	public static void reconfigure(ServerConfig.Hearing hearing) {
		machine = new HearingStateMachine(Objects.requireNonNull(hearing, "hearing config"));
	}

	/** The state tracked for {@code mob}, or {@code null} when it has none. */
	public static HearingState state(Mob mob) {
		return mob == null ? null : STATES.get(mob);
	}

	/**
	 * Feeds one heard sound to {@code mob}'s state machine. Called by
	 * {@code NoiseBus.emit} for every body inside the hearing box.
	 *
	 * @return whether the memory was accepted as a valid new clue
	 */
	public static boolean onHeard(Mob mob, HearingMemory memory, long now) {
		Objects.requireNonNull(mob, "mob");
		Objects.requireNonNull(memory, "hearing memory");
		HearingState existing = STATES.get(mob);
		HearingState state = existing != null ? existing : new HearingState();
		AlertState before = state.state();
		boolean accepted = machine.onHeard(state, memory, mob.position(), now);
		if (existing == null && state.state() != AlertState.CALM) {
			STATES.put(mob, state);
		}
		if (before == AlertState.COMBAT && state.state() != AlertState.COMBAT) {
			// An upgrading sound took priority over the chase: drop the target.
			mob.setTarget(null);
		}
		return accepted;
	}

	/**
	 * Advances every tracked body and discovers bodies near players for weak
	 * vision. Registered on {@code ServerTickEvents.END_SERVER_TICK}; tests may
	 * call it directly for deterministic multi-tick assertions.
	 */
	public static void tick(MinecraftServer server) {
		if (server == null) {
			return;
		}
		Set<Mob> stepped = new HashSet<>();
		for (Mob mob : new ArrayList<>(STATES.keySet())) {
			HearingState state = STATES.get(mob);
			if (state == null) {
				continue;
			}
			if (mob.isRemoved() || !mob.isAlive()) {
				STATES.remove(mob);
				continue;
			}
			if (mob.level().isClientSide()) {
				continue;
			}
			step(mob, state, stepped);
		}

		double range = machine.config().visionRange();
		if (range > 0.0) {
			double inflate = range + 2.0;
			for (ServerLevel level : server.getAllLevels()) {
				for (ServerPlayer player : level.players()) {
					if (!player.isAlive()) {
						continue;
					}
					AABB area = player.getBoundingBox().inflate(inflate);
					for (Mob mob : level.getEntitiesOfClass(Mob.class, area,
							candidate -> candidate.isAlive() && !candidate.isRemoved()
									&& candidate instanceof NecromorphMob)) {
						if (stepped.contains(mob)) {
							continue;
						}
						HearingState state = STATES.computeIfAbsent(mob,
								ignored -> new HearingState());
						step(mob, state, stepped);
					}
				}
			}
		}

		// Drop pristine CALM entries created only by the discovery scan; alerted
		// states (and their sequence memory) stay tracked until the body goes away.
		STATES.entrySet().removeIf(entry -> {
			Mob mob = entry.getKey();
			HearingState state = entry.getValue();
			return mob.isRemoved() || !mob.isAlive()
					|| (state.state() == AlertState.CALM && state.visionProgress() == 0
							&& state.lastConsumedSequence() < 0L && state.recentClueCount() == 0);
		});
	}

	private static void step(Mob mob, HearingState state, Set<Mob> stepped) {
		if (!stepped.add(mob)) {
			return;
		}
		if (!(mob.level() instanceof ServerLevel level)) {
			return;
		}
		ServerConfig.Hearing config = machine.config();

		if (state.state() == AlertState.COMBAT) {
			ServerPlayer target = state.targetId() == null ? null
					: level.getServer().getPlayerList().getPlayer(state.targetId());
			boolean valid = validTarget(mob, target);
			boolean visible = valid && mob.hasLineOfSight(target);
			HearingStateMachine.CombatResult result = machine.observeCombatTarget(state, valid,
					visible, valid ? target.position() : null);
			if (result == HearingStateMachine.CombatResult.LOST) {
				mob.setTarget(null);
			} else if (valid) {
				if (mob.getTargetUnchecked() != target) {
					mob.setTarget(target);
				}
			} else if (mob.getTargetUnchecked() != null) {
				// A dead/downed/removed target is never kept; the grace timer still counts
				// toward the move to the last confirmed position.
				mob.setTarget(null);
			}
			return;
		}

		Vec3 currentPos = mob.position();
		ServerPlayer candidate = weakVisibleTarget(mob, level, config);
		HearingStateMachine.VisionResult vision = machine.observeVision(state,
				candidate == null ? null : candidate.getUUID(),
				candidate == null ? null : candidate.position(), candidate != null, currentPos);
		if (vision == HearingStateMachine.VisionResult.CONFIRMED && candidate != null) {
			mob.setTarget(candidate);
			return;
		}
		machine.tickInvestigation(state, currentPos);
	}

	/**
	 * The nearest player passing weak vision: distance, horizontal FOV total
	 * angle, line of sight, alive and attackable (not creative/spectator/downed).
	 */
	private static ServerPlayer weakVisibleTarget(Mob mob, ServerLevel level,
			ServerConfig.Hearing config) {
		double range = config.visionRange();
		if (!(range > 0.0)) {
			return null;
		}
		double rangeSq = range * range;
		double fov = config.visionFovDegrees();
		ServerPlayer best = null;
		double bestSq = Double.MAX_VALUE;
		for (ServerPlayer player : level.players()) {
			if (!validTarget(mob, player)) {
				continue;
			}
			double distanceSq = player.distanceToSqr(mob);
			if (distanceSq > rangeSq) {
				continue;
			}
			if (!inFieldOfView(mob.getYRot(), mob.position(), player.position(), fov)) {
				continue;
			}
			if (!mob.hasLineOfSight(player)) {
				continue;
			}
			if (distanceSq < bestSq || (distanceSq == bestSq && best != null
					&& player.getUUID().compareTo(best.getUUID()) < 0)) {
				bestSq = distanceSq;
				best = player;
			}
		}
		return best;
	}

	private static boolean validTarget(Mob mob, ServerPlayer target) {
		return target != null && target.isAlive() && !target.isSpectator() && !target.isCreative()
				&& target.level() == mob.level() && mob.canAttack(target);
	}

	/**
	 * Horizontal field-of-view test. {@code fovDegrees} is the total angle (70
	 * means 35 degrees to either side of the mob's yaw); 360 sees every direction.
	 * Pure so unit tests can pin the geometry without a world.
	 */
	public static boolean inFieldOfView(double mobYRot, Vec3 mobPos, Vec3 targetPos, double fovDegrees) {
		if (fovDegrees >= 360.0) {
			return true;
		}
		double dx = targetPos.x - mobPos.x;
		double dz = targetPos.z - mobPos.z;
		if (dx * dx + dz * dz < 1.0E-9) {
			return true;
		}
		double targetYaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
		double delta = Mth.wrapDegrees(targetYaw - mobYRot);
		return Math.abs(delta) <= fovDegrees / 2.0;
	}

	/**
	 * Drops every tracked state.
	 *
	 * @return how many entries were dropped (a WeakHashMap's size is what is
	 *         currently tracked; the shutdown log only reports it honestly)
	 */
	public static int clear() {
		int dropped = STATES.size();
		STATES.clear();
		return dropped;
	}
}
