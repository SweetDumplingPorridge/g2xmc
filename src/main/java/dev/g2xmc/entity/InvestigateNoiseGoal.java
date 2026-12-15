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
 * {@code SUSPICIOUS}/{@code SEARCHING}, and back to its anchor while it is
 * {@code RETURN} (S6-2, {@code DECISIONS D101}).
 *
 * <p>The goal is a <b>reader</b> of {@link HearingState}: it never decides a
 * transition, never calls {@code setTarget}, and returns {@code false} in
 * {@code COMBAT} or when a target is present, so melee/ranged/swell goals keep
 * control during a chase. It runs at priority 1 (below float, above ordinary
 * patrol/attack goals when those are inactive) and only takes the
 * {@code MOVE}/{@code LOOK} flags so it does not suppress unrelated AI when the
 * state is calm.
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

	@Override
	public boolean canUse() {
		HearingState state = activeState();
		return state != null && state.navigationPoint() != null;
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
			mob.getNavigation().stop();
			return;
		}
		mob.getLookControl().setLookAt(point.x, point.y, point.z);
		mob.getNavigation().moveTo(point.x, point.y, point.z, SPEED);
		ticksUntilRecalc = RECALC_TICKS;
	}
}
