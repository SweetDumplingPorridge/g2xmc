package dev.g2xmc.entity;

import java.util.EnumSet;
import java.util.Objects;

import dev.g2xmc.hearing.AlertState;
import dev.g2xmc.hearing.HearingController;
import dev.g2xmc.hearing.HearingState;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * Walks a necromorph to its investigation point while it is
 * {@code SUSPICIOUS}/{@code SEARCHING}, holds position while it is
 * {@code DWELL}, and returns to its anchor while it is {@code RETURN}
 * (S6-2, {@code DECISIONS D101}).
 *
 * <p>The goal is a <b>reader</b> of {@link HearingState}: it never decides a
 * transition, never calls {@code setTarget}, and returns {@code false} in
 * {@code COMBAT} or when a target is present, so melee/ranged/swell goals keep
 * control during a chase. It runs at priority 1 (below float, above ordinary
 * patrol/attack goals when those are inactive) and only takes the
 * {@code MOVE}/{@code LOOK} flags so it does not suppress unrelated AI when the
 * state is calm.
 *
 * <p><b>DWELL holds the movement flags.</b> In 26.2 a running goal's locked
 * {@code MOVE}/{@code LOOK} can only be replaced by
 * {@code WrappedGoal#canBeReplacedBy}, which requires
 * {@code this.isInterruptable() && candidate.getPriority() < this.getPriority()}
 * (strictly lower priority number). Because this goal keeps running at priority
 * 1 during {@code DWELL} (instead of returning {@code false} when there is no
 * navigation point), a same-priority or lower-priority wander goal such as
 * {@code WaterAvoidingRandomStrollGoal} (priority 7) cannot start. The goal
 * stops the current path but never zeroes {@code deltaMovement}, so normal
 * navigation and physics still apply. {@code isInterruptable()} therefore stays
 * the vanilla {@code true}; combat goals get control through the explicit
 * {@code activeState()} bail-out (a target or {@code COMBAT} releases the
 * flags), not by fighting over a non-interruptible lock.
 */
public final class InvestigateNoiseGoal extends Goal {
	private static final double SPEED = 1.0;
	private static final int RECALC_TICKS = 10;

	private final Mob mob;
	private int ticksUntilRecalc;

	public InvestigateNoiseGoal(Mob mob) {
		this.mob = Objects.requireNonNull(mob, "mob");
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
	}

	private HearingState activeState() {
		HearingState state = HearingController.state(mob);
		if (state == null) {
			return null;
		}
		if (state.state() == AlertState.CALM || state.state() == AlertState.COMBAT) {
			return null;
		}
		if (mob.getTargetUnchecked() != null) {
			return null;
		}
		return state;
	}

	/**
	 * Active while the body is alerted, not in combat, and either has a point to
	 * walk to ({@code WALK}/{@code RETURN}) or is dwelling. {@code DWELL} keeps the
	 * goal running so the {@code MOVE}/{@code LOOK} flags stay locked.
	 */
	@Override
	public boolean canUse() {
		HearingState state = activeState();
		return state != null
				&& (state.navigationPoint() != null || state.phase() == HearingState.Phase.DWELL);
	}

	@Override
	public boolean canContinueToUse() {
		return canUse();
	}

	@Override
	public void start() {
		ticksUntilRecalc = 0;
		move();
	}

	@Override
	public void tick() {
		HearingState state = activeState();
		if (state == null) {
			return;
		}
		if (state.navigationPoint() == null) {
			holdAt(state);
			return;
		}
		if (--ticksUntilRecalc <= 0 || mob.getNavigation().isDone()) {
			move();
		}
	}

	@Override
	public void stop() {
		mob.getNavigation().stop();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	private void move() {
		HearingState state = activeState();
		if (state == null) {
			return;
		}
		Vec3 point = state.navigationPoint();
		if (point == null) {
			holdAt(state);
			return;
		}
		mob.getLookControl().setLookAt(point.x, point.y, point.z);
		mob.getNavigation().moveTo(point.x, point.y, point.z, SPEED);
		ticksUntilRecalc = RECALC_TICKS;
	}

	/**
	 * DWELL: stop pathfinding and look at the investigation point while the goal
	 * keeps owning {@code MOVE}/{@code LOOK}. Physics and motion stay untouched
	 * (no {@code setDeltaMovement(0)}): the body simply has no path to follow and
	 * no wander goal can take the flags away until the state leaves DWELL.
	 */
	private void holdAt(HearingState state) {
		if (!mob.getNavigation().isDone()) {
			mob.getNavigation().stop();
		}
		Vec3 point = state.investigatePoint();
		if (point != null) {
			mob.getLookControl().setLookAt(point.x, point.y, point.z);
		}
	}
}
