package dev.g2xmc.hearing;

import java.util.Objects;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.noise.HearingMemory;
import net.minecraft.world.phys.Vec3;

/**
 * Pure hearing-first alert logic (S6-2, {@code DECISIONS D101}).
 *
 * <p>This class has no world, no entity and no static state: all input is a
 * {@link HearingState}, the resolved {@link HearingMemory} (sound) or a weak
 * vision observation, and the current position. The server-side
 * {@link HearingController} owns the per-mob state table and the world queries;
 * unit tests drive this class directly with injected {@link ServerConfig.Hearing}.
 *
 * <h2>Rules implemented here</h2>
 * <ul>
 *   <li><b>Thresholds are loudness, separate from kind weight.</b> The model has
 *       already resolved {@code loudness}; {@code >= suspicious} starts an
 *       investigation ({@code SUSPICIOUS}), {@code >= searching} jumps straight to
 *       {@code SEARCHING}. The kind weight only affects the radius the noise bus
 *       used to decide who heard it.</li>
 *   <li><b>Repeat upgrade.</b> {@code repeat.count} distinct sequences reaching
 *       the low threshold inside {@code repeat.windowTicks} upgrade to
 *       {@code SEARCHING} toward the newest source. The window expires by tick;
 *       a sequence already consumed is never consumed again.</li>
 *   <li><b>Search phases.</b> Walking to the point is capped by
 *       {@code search.walkTicks} (unreachable also times out); arrival dwells for
 *       {@code search.dwellTicks}; no new clue then returns to the anchor
 *       ({@code RETURN}), capped by {@code return.ticks}; arriving or timing out
 *       returns to {@code CALM}.</li>
 *   <li><b>Combat.</b> Only weak vision confirmation (or an existing target,
 *       held during the loss grace) keeps {@code COMBAT}. Losing sight is
 *       tolerated for {@code targetLoss.ticks}; a new sound that would upgrade
 *       alert during that grace or during the chase goes to the new source
 *       ({@code HEARING_FIRST}), while a single quiet clue does not interrupt.</li>
 *   <li><b>Weak vision.</b> {@code vision.confirmTicks} consecutive unobstructed
 *       ticks on the same visible candidate confirm {@code COMBAT}. A new valid
 *       sound resets the progress under {@code HEARING_FIRST}; under
 *       {@code VISION_FIRST} progress continues and vision can win the conflict.
 *       Visibility geometry (range/FOV/LOS) is evaluated by the controller, so
 *       tests can exercise both branches without a world.</li>
 * </ul>
 */
public final class HearingStateMachine {
	/** Distance at which the mob is considered to have reached a point. */
	public static final double ARRIVAL_DISTANCE = 2.0;

	/** Result of one weak-vision observation. */
	public enum VisionResult {
		/** No confirmation yet (progress advanced or was reset). */
		NONE,
		/** This tick completed the confirmation; the state is now COMBAT. */
		CONFIRMED
	}

	/** Result of one combat target observation. */
	public enum CombatResult {
		/** The state was not COMBAT. */
		NONE,
		/** Target valid and visible; the grace timer reset and the position is current. */
		VISIBLE,
		/** Target not visible but still inside the loss grace; keep holding. */
		HOLDING,
		/** Grace exhausted; the state moved to SEARCHING at the last confirmed position. */
		LOST
	}

	/**
	 * Explicit result of feeding one sound to the state machine (S6-2 D101
	 * rev3). The controller uses {@link #upgraded()} to decide whether an
	 * existing chase (including a vanilla retaliation target) yields to the
	 * sound, instead of guessing from a before/after state comparison.
	 */
	public enum HeardResult {
		/** Below the low threshold, or a sequence already consumed: nothing recorded. */
		IGNORED(false, false),
		/** A valid new clue recorded without an alert upgrade. */
		ACCEPTED(true, false),
		/** A valid new clue met the upgrade condition and the state moved to SEARCHING. */
		UPGRADED(true, true);

		private final boolean accepted;
		private final boolean upgraded;

		HeardResult(boolean accepted, boolean upgraded) {
			this.accepted = accepted;
			this.upgraded = upgraded;
		}

		/** Whether the memory was consumed as a valid new clue. */
		public boolean accepted() {
			return accepted;
		}

		/** Whether the sound met the upgrade condition and takes priority over a chase. */
		public boolean upgraded() {
			return upgraded;
		}
	}

	private final ServerConfig.Hearing config;

	public HearingStateMachine(ServerConfig.Hearing config) {
		this.config = Objects.requireNonNull(config, "hearing config");
	}

	public ServerConfig.Hearing config() {
		return config;
	}

	/**
	 * Feeds one new resolved sound to {@code state} when the body has no
	 * existing target. Convenience overload for callers and tests that only
	 * exercise the state machine; delegates to
	 * {@link #onHeard(HearingState, HearingMemory, Vec3, long, boolean)}.
	 */
	public HeardResult onHeard(HearingState state, HearingMemory memory, Vec3 currentPos, long now) {
		return onHeard(state, memory, currentPos, now, false);
	}

	/**
	 * Feeds one new resolved sound to {@code state}.
	 *
	 * <p>An existing target — including a vanilla retaliation target set by
	 * {@code HurtByTargetGoal} while the state is still {@code CALM} — counts as
	 * an existing chase. When the upgrade condition holds (loudness at or above
	 * the searching threshold, or distinct low-level sequences reaching
	 * {@code repeat.count} inside the window) the sound takes priority and the
	 * state enters {@code SEARCHING} at the sound source; the result is
	 * {@link HeardResult#UPGRADED} so the controller clears the old target. A
	 * single quiet clue that does not upgrade leaves the chase and its target
	 * alone, while still recording the clue and sequence for the repeat window.
	 *
	 * @param hasExistingTarget whether the body already has a target (chase)
	 * @return {@link HeardResult#IGNORED} for a quiet below-threshold memory or a
	 *         sequence already consumed; {@link HeardResult#ACCEPTED} when the
	 *         clue was recorded without an alert upgrade; {@link HeardResult#UPGRADED}
	 *         when the sound takes priority and the state is now {@code SEARCHING}
	 */
	public HeardResult onHeard(HearingState state, HearingMemory memory, Vec3 currentPos, long now,
			boolean hasExistingTarget) {
		Objects.requireNonNull(state, "hearing state");
		Objects.requireNonNull(memory, "hearing memory");
		Objects.requireNonNull(currentPos, "current position");
		if (memory.sequence() <= state.lastConsumedSequence()) {
			// A memory is consumed once: replaying the same sequence (or an older one)
			// must not count again toward the repeat window or restart a search.
			return HeardResult.IGNORED;
		}
		double loudness = memory.loudness();
		if (loudness < config.loudnessSuspicious()) {
			return HeardResult.IGNORED;
		}
		state.setLastConsumedSequence(memory.sequence());
		state.setLastAcceptedHearingTick(now);
		if (config.priority() == HearingPriority.HEARING_FIRST) {
			// A valid new sound resets the vision confirmation progress: hearing first.
			state.resetVisionProgress();
		}

		state.recentClues.removeIf(clue -> now - clue.tick() > config.repeatWindowTicks());
		state.recentClues.add(new HearingState.Clue(memory.sequence(), now));
		boolean loudEnough = loudness >= config.loudnessSearching();
		boolean repeated = state.recentClues.size() >= config.repeatCount();
		boolean upgrade = loudEnough || repeated;
		boolean chasing = state.state() == AlertState.COMBAT || hasExistingTarget;

		if (chasing) {
			if (state.state() == AlertState.COMBAT
					&& config.priority() == HearingPriority.VISION_FIRST) {
				// Vision first: while chasing a confirmed target a sound does not pull the
				// body away from it. Consume the sequence, but do not accumulate clues in
				// the repeat window: they never interrupt this chase and would otherwise be
				// carried into the next search as a stale repeat count.
				state.recentClues.clear();
				return HeardResult.ACCEPTED;
			}
			if (!upgrade) {
				// A single quiet clue does not interrupt a chase (COMBAT or an existing
				// retaliation target). Keep the current state and target, keep the clue in
				// the repeat window, and let the controller leave the target untouched.
				return HeardResult.ACCEPTED;
			}
			// An alert-upgrading sound takes priority over the existing chase.
			state.recentClues.clear();
			enterInvestigation(state, AlertState.SEARCHING, memory.position(), currentPos);
			return HeardResult.UPGRADED;
		}

		AlertState next;
		if (state.state() == AlertState.SEARCHING) {
			next = AlertState.SEARCHING;
		} else if (upgrade) {
			next = AlertState.SEARCHING;
		} else {
			next = AlertState.SUSPICIOUS;
		}
		if (upgrade) {
			state.recentClues.clear();
		}
		enterInvestigation(state, next, memory.position(), currentPos);
		return upgrade ? HeardResult.UPGRADED : HeardResult.ACCEPTED;
	}

	/**
	 * Advances the investigation timers by one controller tick. Does nothing in
	 * CALM or COMBAT (combat target loss is {@link #observeCombatTarget}).
	 */
	public void tickInvestigation(HearingState state, Vec3 currentPos) {
		Objects.requireNonNull(state, "hearing state");
		Objects.requireNonNull(currentPos, "current position");
		if (state.state() == AlertState.COMBAT || state.state() == AlertState.CALM) {
			return;
		}
		if (state.state() == AlertState.RETURN) {
			state.incrementPhaseTicks();
			if (arrived(currentPos, state.anchor()) || state.phaseTicks() >= config.returnTicks()) {
				goCalm(state);
			}
			return;
		}

		// SUSPICIOUS / SEARCHING share the search phases; they differ in how they
		// were reached and in their priority/upgrade meaning.
		switch (state.phase()) {
			case WALK -> {
				state.incrementPhaseTicks();
				if (arrived(currentPos, state.investigatePoint())) {
					if (config.searchDwellTicks() == 0) {
						startReturn(state, currentPos);
					} else {
						state.setPhase(HearingState.Phase.DWELL);
						state.setPhaseTicks(0);
					}
				} else if (state.phaseTicks() >= config.searchWalkTicks()) {
					// Unreachable points time out exactly like a slow walk.
					startReturn(state, currentPos);
				}
			}
			case DWELL -> {
				state.incrementPhaseTicks();
				if (state.phaseTicks() >= config.searchDwellTicks()) {
					startReturn(state, currentPos);
				}
			}
			default -> {
				state.setPhase(HearingState.Phase.WALK);
				state.setPhaseTicks(0);
			}
		}
	}

	/**
	 * Records one weak-vision observation for a non-COMBAT state.
	 *
	 * <p>Under {@code HEARING_FIRST}, a valid sound accepted earlier in the same
	 * server tick owns that tick's arbitration: vision progress is still observed,
	 * but it cannot confirm {@code COMBAT} over the sound and clear its
	 * investigation point. The gate is the explicit
	 * {@link HearingState#lastAcceptedHearingTick()} comparison, so a legal
	 * {@code vision.confirmTicks=1} cannot win the same tick through the reset
	 * counter; the next tick without a new sound may confirm normally.
	 *
	 * @param candidateId the visible candidate's UUID, or {@code null} when none
	 * @param candidatePos the candidate's position when visible
	 * @param visible whether a candidate passed range + FOV + line-of-sight
	 * @param currentPos the mob's position, used as the anchor if this confirms from CALM
	 * @param now the server tick of this observation, compared with the accepted sound tick
	 */
	public VisionResult observeVision(HearingState state, UUID candidateId, Vec3 candidatePos,
			boolean visible, Vec3 currentPos, long now) {
		Objects.requireNonNull(state, "hearing state");
		Objects.requireNonNull(currentPos, "current position");
		if (state.state() == AlertState.COMBAT) {
			return VisionResult.NONE;
		}
		if (!visible || candidateId == null || candidatePos == null) {
			state.resetVisionProgress();
			return VisionResult.NONE;
		}
		if (state.visionCandidate() == null || !state.visionCandidate().equals(candidateId)) {
			state.setVisionCandidate(candidateId);
			state.setVisionProgress(1);
		} else {
			state.setVisionProgress(Math.min(state.visionProgress() + 1,
					config.visionConfirmTicks()));
		}
		if (state.visionProgress() >= config.visionConfirmTicks()) {
			if (config.priority() == HearingPriority.HEARING_FIRST
					&& state.lastAcceptedHearingTick() == now) {
				// A valid priority sound was accepted in this same tick. Hearing owns the
				// arbitration this tick: keep the progress, do not confirm and do not clear
				// the investigation point; the next tick can confirm if nothing new is heard.
				return VisionResult.NONE;
			}
			if (state.anchor() == null) {
				state.setAnchor(currentPos);
			}
			state.setTargetId(candidateId);
			state.setLastConfirmedTargetPos(candidatePos);
			state.setTargetLostTicks(0);
			state.setState(AlertState.COMBAT);
			state.setInvestigatePoint(null);
			state.setPhase(HearingState.Phase.NONE);
			state.setPhaseTicks(0);
			state.resetVisionProgress();
			return VisionResult.CONFIRMED;
		}
		return VisionResult.NONE;
	}

	/**
	 * Gives a hit priority over every other alert state (S6-3, {@code D102}).
	 *
	 * <p>A hit exposes the attacker's position (Splinter Cell: Blacklist style
	 * perception: getting shot immediately escalates to combat and marks where
	 * the attacker was last known). Whatever the previous state was —
	 * {@code CALM}, {@code SUSPICIOUS}, {@code SEARCHING}, {@code COMBAT}
	 * (possibly chasing another attacker) or {@code RETURN} — the state becomes
	 * {@code COMBAT} with the attacker as the target and its current position as
	 * the last confirmed position. The loss timer restarts at zero so a new
	 * attacker is not dropped by a grace that belonged to someone else.
	 *
	 * <p>The investigation phase, vision confirmation progress and repeat clue
	 * window are cleared: a hit overrides any search, and stale sound clues must
	 * not upgrade the new combat state later. The anchor is kept when already
	 * set (so after losing sight the body searches the attacker's last known
	 * position and then returns to where it started) and captured from
	 * {@code currentPos} only when this is the first alert. The consumed sound
	 * sequence is deliberately preserved: the hit is not a sound, and replaying
	 * a sequence already consumed must still be ignored.
	 */
	public void onAttacked(HearingState state, UUID attackerId, Vec3 attackerPos, Vec3 currentPos) {
		Objects.requireNonNull(state, "hearing state");
		Objects.requireNonNull(attackerId, "attacker id");
		Objects.requireNonNull(attackerPos, "attacker position");
		Objects.requireNonNull(currentPos, "current position");
		if (state.anchor() == null) {
			state.setAnchor(currentPos);
		}
		state.setState(AlertState.COMBAT);
		state.setInvestigatePoint(null);
		state.setPhase(HearingState.Phase.NONE);
		state.setPhaseTicks(0);
		state.resetVisionProgress();
		state.recentClues.clear();
		state.setTargetId(attackerId);
		state.setLastConfirmedTargetPos(attackerPos);
		state.setTargetLostTicks(0);
	}

	/**
	 * Records one COMBAT target observation. {@code targetValid} is false when the
	 * target is gone/dead/no longer attackable; {@code targetVisible} is its line
	 * of sight. While not visible the loss grace counts up; reaching
	 * {@code targetLoss.ticks} drops the target and starts a SEARCHING walk to the
	 * last confirmed position.
	 */
	public CombatResult observeCombatTarget(HearingState state, boolean targetValid,
			boolean targetVisible, Vec3 targetPos) {
		Objects.requireNonNull(state, "hearing state");
		if (state.state() != AlertState.COMBAT) {
			return CombatResult.NONE;
		}
		if (targetValid && targetVisible) {
			state.setTargetLostTicks(0);
			if (targetPos != null) {
				state.setLastConfirmedTargetPos(targetPos);
			}
			return CombatResult.VISIBLE;
		}
		state.incrementTargetLostTicks();
		if (state.targetLostTicks() >= config.targetLossTicks()) {
			Vec3 searchPoint = state.lastConfirmedTargetPos();
			if (searchPoint == null) {
				searchPoint = state.investigatePoint();
			}
			if (state.anchor() == null && searchPoint != null) {
				state.setAnchor(searchPoint);
			}
			state.setTargetId(null);
			state.setLastConfirmedTargetPos(null);
			state.setTargetLostTicks(0);
			state.setState(AlertState.SEARCHING);
			state.setInvestigatePoint(searchPoint);
			state.setPhase(HearingState.Phase.WALK);
			state.setPhaseTicks(0);
			return CombatResult.LOST;
		}
		return CombatResult.HOLDING;
	}

	private void enterInvestigation(HearingState state, AlertState next, Vec3 point, Vec3 currentPos) {
		if (state.anchor() == null) {
			state.setAnchor(currentPos);
		}
		state.setState(next);
		state.setInvestigatePoint(point);
		state.setPhase(HearingState.Phase.WALK);
		state.setPhaseTicks(0);
		state.setTargetId(null);
		state.setLastConfirmedTargetPos(null);
		state.setTargetLostTicks(0);
	}

	private void startReturn(HearingState state, Vec3 currentPos) {
		if (state.anchor() == null) {
			state.setAnchor(currentPos);
		}
		state.setState(AlertState.RETURN);
		state.setPhase(HearingState.Phase.RETURN);
		state.setPhaseTicks(0);
	}

	private void goCalm(HearingState state) {
		state.setState(AlertState.CALM);
		state.setPhase(HearingState.Phase.NONE);
		state.setPhaseTicks(0);
		state.setInvestigatePoint(null);
		state.setAnchor(null);
		state.setTargetId(null);
		state.setLastConfirmedTargetPos(null);
		state.setTargetLostTicks(0);
		state.recentClues.clear();
	}

	private static boolean arrived(Vec3 currentPos, Vec3 point) {
		if (point == null) {
			return false;
		}
		return currentPos.distanceToSqr(point) <= ARRIVAL_DISTANCE * ARRIVAL_DISTANCE;
	}
}
