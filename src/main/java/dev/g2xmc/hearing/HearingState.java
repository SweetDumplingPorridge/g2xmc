package dev.g2xmc.hearing;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.world.phys.Vec3;

/**
 * The mutable per-body hearing state (S6-2, {@code DECISIONS D101}).
 *
 * <p>This is a plain value-owned-by-one-mob object; the static table that owns
 * instances is {@link HearingController} ({@code WeakHashMap<Mob, HearingState>}),
 * and every transition is computed by the pure {@link HearingStateMachine}, so a
 * unit test can drive a state with hand-fed memories and positions without a
 * world or an entity.
 *
 * <p>The state records the investigation phase and its own tick counter rather
 * than a wall-clock deadline: a GameTest level freezes {@code gameTime}, while
 * the controller's tick loop always runs.
 */
public final class HearingState {
	/** The current search phase inside SUSPICIOUS / SEARCHING / RETURN. */
	public enum Phase {
		NONE,
		WALK,
		DWELL,
		RETURN
	}

	/** One low-level clue remembered for the repeat window. */
	record Clue(long sequence, long tick) {
	}

	private AlertState state = AlertState.CALM;
	private Vec3 anchor;
	private Vec3 investigatePoint;
	private Phase phase = Phase.NONE;
	private int phaseTicks;
	private long lastConsumedSequence = -1L;
	/**
	 * Server tick of the last valid sound accepted by the state machine (S6-2
	 * D101 rev2). The machine compares this against the current observation tick
	 * so {@code HEARING_FIRST} arbitration is an explicit decision for the tick,
	 * not a side effect of resetting the vision counter.
	 */
	private long lastAcceptedHearingTick = Long.MIN_VALUE;
	final List<Clue> recentClues = new ArrayList<>();
	private UUID visionCandidate;
	private int visionProgress;
	private UUID targetId;
	private Vec3 lastConfirmedTargetPos;
	private int targetLostTicks;

	public AlertState state() {
		return state;
	}

	public Vec3 anchor() {
		return anchor;
	}

	public Vec3 investigatePoint() {
		return investigatePoint;
	}

	public Phase phase() {
		return phase;
	}

	public int phaseTicks() {
		return phaseTicks;
	}

	public long lastConsumedSequence() {
		return lastConsumedSequence;
	}

	/** Server tick of the last valid sound accepted for this body, or {@code Long.MIN_VALUE}. */
	public long lastAcceptedHearingTick() {
		return lastAcceptedHearingTick;
	}

	public int recentClueCount() {
		return recentClues.size();
	}

	public UUID visionCandidate() {
		return visionCandidate;
	}

	public int visionProgress() {
		return visionProgress;
	}

	public UUID targetId() {
		return targetId;
	}

	public Vec3 lastConfirmedTargetPos() {
		return lastConfirmedTargetPos;
	}

	public int targetLostTicks() {
		return targetLostTicks;
	}

	/**
	 * Where the investigate goal should walk this tick, or {@code null} when it
	 * should stand still (dwelling, calm or in combat).
	 */
	public Vec3 navigationPoint() {
		if (state == AlertState.RETURN) {
			return anchor;
		}
		if ((state == AlertState.SUSPICIOUS || state == AlertState.SEARCHING)
				&& phase == Phase.WALK) {
			return investigatePoint;
		}
		return null;
	}

	/** True for every state other than CALM. */
	public boolean isAlerted() {
		return state != AlertState.CALM;
	}

	void setState(AlertState state) {
		this.state = state;
	}

	void setAnchor(Vec3 anchor) {
		this.anchor = anchor;
	}

	void setInvestigatePoint(Vec3 investigatePoint) {
		this.investigatePoint = investigatePoint;
	}

	void setPhase(Phase phase) {
		this.phase = phase;
	}

	void setPhaseTicks(int phaseTicks) {
		this.phaseTicks = phaseTicks;
	}

	void incrementPhaseTicks() {
		phaseTicks++;
	}

	void setLastConsumedSequence(long sequence) {
		this.lastConsumedSequence = sequence;
	}

	void setLastAcceptedHearingTick(long tick) {
		this.lastAcceptedHearingTick = tick;
	}

	void setVisionCandidate(UUID visionCandidate) {
		this.visionCandidate = visionCandidate;
	}

	void setVisionProgress(int visionProgress) {
		this.visionProgress = visionProgress;
	}

	void resetVisionProgress() {
		this.visionCandidate = null;
		this.visionProgress = 0;
	}

	void setTargetId(UUID targetId) {
		this.targetId = targetId;
	}

	void setLastConfirmedTargetPos(Vec3 lastConfirmedTargetPos) {
		this.lastConfirmedTargetPos = lastConfirmedTargetPos;
	}

	void setTargetLostTicks(int targetLostTicks) {
		this.targetLostTicks = targetLostTicks;
	}

	void incrementTargetLostTicks() {
		targetLostTicks++;
	}

	void clearTarget() {
		this.targetId = null;
		this.lastConfirmedTargetPos = null;
		this.targetLostTicks = 0;
	}
}
