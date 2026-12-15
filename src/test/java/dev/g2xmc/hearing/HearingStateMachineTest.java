package dev.g2xmc.hearing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.noise.HearingMemory;
import dev.g2xmc.noise.NoiseKind;
import net.minecraft.world.phys.Vec3;

/** S6-2 (D101): pure hearing-first alert state machine. */
class HearingStateMachineTest {
	private static final Vec3 ORIGIN = new Vec3(0.0, 64.0, 0.0);

	private static HearingMemory memory(long sequence, double loudness, Vec3 position) {
		return new HearingMemory(position, 0L, sequence, NoiseKind.FIRE, loudness, 10.0);
	}

	private static ServerConfig.Hearing hearing(double suspicious, double searching, int window,
			int count, int walk, int dwell, int returnTicks, int targetLoss, double range, double fov,
			int confirm, HearingPriority priority) {
		return new ServerConfig.Hearing(suspicious, searching, window, count, walk, dwell, returnTicks,
				targetLoss, range, fov, confirm, priority);
	}

	private static ServerConfig.Hearing shortSearch(int walk, int dwell, int returnTicks) {
		return hearing(0.25, 0.90, 60, 2, walk, dwell, returnTicks, 20, 6.0, 70.0, 8,
				HearingPriority.HEARING_FIRST);
	}

	private static HearingState combatState(HearingStateMachine machine, Vec3 currentPos) {
		HearingState state = new HearingState();
		UUID candidate = UUID.randomUUID();
		Vec3 targetPos = new Vec3(3.0, 64.0, 0.0);
		for (int i = 0; i < machine.config().visionConfirmTicks(); i++) {
			machine.observeVision(state, candidate, targetPos, true, currentPos, i);
		}
		assertEquals(AlertState.COMBAT, state.state(), "precondition: vision confirmation enters COMBAT");
		assertEquals(candidate, state.targetId(), "precondition: COMBAT tracks the confirmed candidate");
		return state;
	}

	@Test
	void thresholdsUseLoudnessAndIncludeTheBoundaries() {
		HearingStateMachine machine = new HearingStateMachine(ServerConfig.Hearing.DEFAULTS);
		HearingState below = new HearingState();
		Vec3 point = new Vec3(1.0, 64.0, 0.0);

		assertFalse(machine.onHeard(below, memory(0, 0.249, point), ORIGIN, 0L).accepted(),
				"a below-suspicious memory must not be consumed");
		assertEquals(AlertState.CALM, below.state(), "below the low threshold the state stays CALM");
		assertEquals(-1L, below.lastConsumedSequence(), "an ignored quiet memory is not consumed");
		assertEquals(0, below.recentClueCount(), "an ignored quiet memory is not counted");

		HearingState low = new HearingState();
		assertTrue(machine.onHeard(low, memory(1, 0.25, point), ORIGIN, 0L).accepted(),
				"loudness == suspicious must be accepted");
		assertEquals(AlertState.SUSPICIOUS, low.state(), "the low threshold starts SUSPICIOUS");
		assertEquals(point, low.investigatePoint(), "the investigation point is the sound position");
		assertEquals(ORIGIN, low.anchor(), "the anchor is captured when leaving CALM");

		HearingState mid = new HearingState();
		machine.onHeard(mid, memory(2, 0.899, point), ORIGIN, 0L);
		assertEquals(AlertState.SUSPICIOUS, mid.state(),
				"just below the searching threshold stays SUSPICIOUS");

		HearingState loud = new HearingState();
		assertTrue(machine.onHeard(loud, memory(3, 0.90, point), ORIGIN, 0L).accepted(),
				"loudness == searching must be accepted");
		assertEquals(AlertState.SEARCHING, loud.state(),
				"loudness >= searching goes straight to SEARCHING");
	}

	@Test
	void sameSequenceIsConsumedOnlyOnce() {
		HearingStateMachine machine = new HearingStateMachine(ServerConfig.Hearing.DEFAULTS);
		HearingState state = new HearingState();
		Vec3 first = new Vec3(1.0, 64.0, 0.0);
		Vec3 moved = new Vec3(4.0, 64.0, 0.0);

		assertTrue(machine.onHeard(state, memory(7, 0.3, first), ORIGIN, 0L).accepted(),
				"first clue accepted");
		assertEquals(AlertState.SUSPICIOUS, state.state());
		assertEquals(1, state.recentClueCount(), "one clue counted");

		assertFalse(machine.onHeard(state, memory(7, 0.3, moved), ORIGIN, 1L).accepted(),
				"the same sequence must be refused even with a new position");
		assertEquals(AlertState.SUSPICIOUS, state.state(), "replaying the same sequence cannot upgrade");
		assertEquals(first, state.investigatePoint(), "a replayed sequence must not move the point");
		assertEquals(1, state.recentClueCount(), "a replayed sequence must not count twice");

		assertTrue(machine.onHeard(state, memory(8, 0.3, moved), ORIGIN, 2L).accepted(),
				"second clue accepted");
		assertEquals(AlertState.SEARCHING, state.state(),
				"two distinct sequences in the window upgrade to SEARCHING");
		assertEquals(moved, state.investigatePoint(), "the upgrade goes to the latest sound source");
	}

	@Test
	void twoDistinctSequencesInsideTheWindowUpgradeAndBoundaryIsInclusive() {
		HearingStateMachine machine = new HearingStateMachine(ServerConfig.Hearing.DEFAULTS);
		HearingState state = new HearingState();
		Vec3 first = new Vec3(1.0, 64.0, 0.0);
		Vec3 second = new Vec3(2.0, 64.0, 0.0);

		machine.onHeard(state, memory(0, 0.3, first), ORIGIN, 100L);
		assertEquals(AlertState.SUSPICIOUS, state.state());
		machine.onHeard(state, memory(1, 0.3, second), ORIGIN, 160L);
		assertEquals(AlertState.SEARCHING, state.state(),
				"a clue exactly 60 ticks later is still inside the 60-tick window");
		assertEquals(second, state.investigatePoint(), "the upgrade investigates the newest clue");
		assertEquals(0, state.recentClueCount(), "crossing the repeat threshold resets the window");
	}

	@Test
	void aClueAfterTheWindowExpiresAndTheCountRestarts() {
		HearingStateMachine machine = new HearingStateMachine(ServerConfig.Hearing.DEFAULTS);
		HearingState state = new HearingState();
		Vec3 a = new Vec3(1.0, 64.0, 0.0);
		Vec3 b = new Vec3(2.0, 64.0, 0.0);
		Vec3 c = new Vec3(3.0, 64.0, 0.0);

		machine.onHeard(state, memory(0, 0.3, a), ORIGIN, 0L);
		machine.onHeard(state, memory(1, 0.3, b), ORIGIN, 61L);
		assertEquals(AlertState.SUSPICIOUS, state.state(),
				"a clue 61 ticks later is outside the window and must not upgrade");
		assertEquals(1, state.recentClueCount(), "the expired clue is dropped, only the new one counts");

		machine.onHeard(state, memory(2, 0.3, c), ORIGIN, 100L);
		assertEquals(AlertState.SEARCHING, state.state(),
				"two clues 39 ticks apart upgrade after the previous window expired");
		assertEquals(c, state.investigatePoint(), "the upgraded search uses the newest clue");
	}

	@Test
	void repeatCountIsConfigurable() {
		ServerConfig.Hearing config = hearing(0.25, 0.90, 60, 3, 160, 100, 160, 20, 6.0, 70.0, 8,
				HearingPriority.HEARING_FIRST);
		HearingStateMachine machine = new HearingStateMachine(config);
		HearingState state = new HearingState();
		Vec3 point = new Vec3(1.0, 64.0, 0.0);

		machine.onHeard(state, memory(0, 0.3, point), ORIGIN, 0L);
		machine.onHeard(state, memory(1, 0.3, point), ORIGIN, 10L);
		assertEquals(AlertState.SUSPICIOUS, state.state(),
				"with repeat.count=3, two quiet clues are not enough");
		machine.onHeard(state, memory(2, 0.3, point), ORIGIN, 20L);
		assertEquals(AlertState.SEARCHING, state.state(),
				"the third distinct quiet clue reaches the configured repeat count");
	}

	@Test
	void nonDefaultLoudnessThresholdsChangeTheTransitions() {
		ServerConfig.Hearing strict = hearing(0.5, 1.5, 60, 2, 160, 100, 160, 20, 6.0, 70.0, 8,
				HearingPriority.HEARING_FIRST);
		HearingStateMachine machine = new HearingStateMachine(strict);
		Vec3 point = new Vec3(1.0, 64.0, 0.0);

		HearingState ignored = new HearingState();
		assertFalse(machine.onHeard(ignored, memory(0, 0.3, point), ORIGIN, 0L).accepted(),
				"0.3 is below the configured 0.5 suspicious threshold");
		assertEquals(AlertState.CALM, ignored.state());

		HearingState suspicious = new HearingState();
		machine.onHeard(suspicious, memory(0, 1.0, point), ORIGIN, 0L);
		assertEquals(AlertState.SUSPICIOUS, suspicious.state(),
				"1.0 stays SUSPICIOUS when the searching threshold was raised to 1.5");

		HearingState searching = new HearingState();
		machine.onHeard(searching, memory(0, 1.5, point), ORIGIN, 0L);
		assertEquals(AlertState.SEARCHING, searching.state(),
				"1.5 reaches the configured searching threshold");
	}

	@Test
	void arrivingDwellsThenReturnsToTheAnchorAndCalms() {
		HearingStateMachine machine = new HearingStateMachine(shortSearch(160, 3, 160));
		HearingState state = new HearingState();

		machine.onHeard(state, memory(0, 0.3, ORIGIN), ORIGIN, 0L);
		assertEquals(AlertState.SUSPICIOUS, state.state());
		assertEquals(HearingState.Phase.WALK, state.phase());

		machine.tickInvestigation(state, ORIGIN);
		assertEquals(HearingState.Phase.DWELL, state.phase(),
				"the first tick at the investigation point enters the dwell phase");
		machine.tickInvestigation(state, ORIGIN);
		machine.tickInvestigation(state, ORIGIN);
		assertEquals(AlertState.SUSPICIOUS, state.state(), "still dwelling before the dwell ticks elapse");
		assertEquals(HearingState.Phase.DWELL, state.phase());
		machine.tickInvestigation(state, ORIGIN);
		assertEquals(AlertState.RETURN, state.state(),
				"after exactly dwellTicks without a clue the state returns");
		assertEquals(HearingState.Phase.RETURN, state.phase());

		machine.tickInvestigation(state, ORIGIN);
		assertEquals(AlertState.CALM, state.state(), "arriving at the anchor returns to CALM");
		assertNull(state.investigatePoint(), "CALM clears the investigation point");
		assertNull(state.anchor(), "CALM clears the anchor");
		assertEquals(0L, state.lastConsumedSequence(), "CALM keeps the consumed-sequence memory");
	}

	@Test
	void anUnreachableWalkTimesOutAndTheReturnTimesOutBackToCalm() {
		HearingStateMachine machine = new HearingStateMachine(shortSearch(5, 100, 4));
		HearingState state = new HearingState();
		Vec3 point = new Vec3(10.0, 64.0, 0.0);

		machine.onHeard(state, memory(0, 0.3, point), ORIGIN, 0L);
		for (int i = 0; i < 4; i++) {
			machine.tickInvestigation(state, ORIGIN);
			assertEquals(AlertState.SUSPICIOUS, state.state(),
					"the walk must not time out before walkTicks, failed at tick " + (i + 1));
		}
		machine.tickInvestigation(state, ORIGIN);
		assertEquals(AlertState.RETURN, state.state(),
				"an unreachable point times out at walkTicks and returns");
		assertEquals(HearingState.Phase.RETURN, state.phase());

		Vec3 awayFromAnchor = new Vec3(-5.0, 64.0, -5.0);
		for (int i = 0; i < 3; i++) {
			machine.tickInvestigation(state, awayFromAnchor);
			assertEquals(AlertState.RETURN, state.state(),
					"the return must not time out before returnTicks, failed at tick " + (i + 1));
		}
		machine.tickInvestigation(state, awayFromAnchor);
		assertEquals(AlertState.CALM, state.state(),
				"the return timeout returns to CALM even when the anchor is not reached");
	}

	@Test
	void returningCalmsImmediatelyOnArrivalBeforeTheTimeout() {
		HearingStateMachine machine = new HearingStateMachine(shortSearch(1, 0, 100));
		HearingState state = new HearingState();
		Vec3 point = new Vec3(10.0, 64.0, 0.0);

		machine.onHeard(state, memory(0, 0.3, point), ORIGIN, 0L);
		machine.tickInvestigation(state, ORIGIN);
		assertEquals(AlertState.RETURN, state.state(),
				"walkTicks=1 at an unreached point starts the return");
		machine.tickInvestigation(state, ORIGIN);
		assertEquals(AlertState.CALM, state.state(),
				"standing at the anchor calms on the first return tick, before returnTicks");
	}

	@Test
	void aNewClueDuringReturnRedirectsAndKeepsTheOriginalAnchor() {
		ServerConfig.Hearing config = hearing(0.25, 0.90, 60, 10, 1, 0, 100, 20, 6.0, 70.0, 8,
				HearingPriority.HEARING_FIRST);
		HearingStateMachine machine = new HearingStateMachine(config);
		HearingState state = new HearingState();
		Vec3 first = new Vec3(10.0, 64.0, 0.0);
		Vec3 second = new Vec3(-2.0, 64.0, 0.0);

		machine.onHeard(state, memory(0, 0.3, first), ORIGIN, 0L);
		machine.tickInvestigation(state, ORIGIN);
		assertEquals(AlertState.RETURN, state.state());

		machine.onHeard(state, memory(1, 0.3, second), ORIGIN, 10L);
		assertEquals(AlertState.SUSPICIOUS, state.state(),
				"a quiet clue during RETURN restarts a low-level investigation");
		assertEquals(second, state.investigatePoint(), "the new clue becomes the investigation point");
		assertEquals(ORIGIN, state.anchor(), "the original starting anchor is kept across the redirect");
		assertEquals(HearingState.Phase.WALK, state.phase(), "the search restarts in the walk phase");
	}

	@Test
	void weakVisionNeedsContinuousUnobstructedTicksOnTheSameCandidate() {
		HearingStateMachine machine = new HearingStateMachine(ServerConfig.Hearing.DEFAULTS);
		HearingState state = new HearingState();
		UUID candidate = UUID.randomUUID();
		Vec3 targetPos = new Vec3(3.0, 64.0, 0.0);

		for (int i = 1; i <= 7; i++) {
			HearingStateMachine.VisionResult result = machine.observeVision(state, candidate,
					targetPos, true, ORIGIN, i);
			assertEquals(HearingStateMachine.VisionResult.NONE, result,
					"must not confirm before 8 ticks, confirmed at " + i);
			assertEquals(i, state.visionProgress(), "progress advances one per visible tick");
			assertEquals(AlertState.CALM, state.state(), "still calm while confirming");
		}
		machine.observeVision(state, candidate, targetPos, false, ORIGIN, 8L);
		assertEquals(0, state.visionProgress(), "a missed tick resets the confirmation progress");
		assertNull(state.visionCandidate(), "a missed tick forgets the candidate");

		for (int i = 0; i < 7; i++) {
			assertEquals(HearingStateMachine.VisionResult.NONE,
					machine.observeVision(state, candidate, targetPos, true, ORIGIN, 9L + i),
					"the full 8-tick sequence must restart after an interruption");
		}
		assertEquals(HearingStateMachine.VisionResult.CONFIRMED,
				machine.observeVision(state, candidate, targetPos, true, ORIGIN, 16L),
				"the eighth consecutive visible tick confirms weak vision");
		assertEquals(AlertState.COMBAT, state.state(), "confirmation enters COMBAT");
		assertEquals(candidate, state.targetId(), "COMBAT records the confirmed candidate");
		assertEquals(targetPos, state.lastConfirmedTargetPos(), "the confirmed position is remembered");
		assertEquals(ORIGIN, state.anchor(), "confirmation from CALM captures the anchor");

		HearingState changing = new HearingState();
		UUID other = UUID.randomUUID();
		machine.observeVision(changing, candidate, targetPos, true, ORIGIN, 0L);
		machine.observeVision(changing, candidate, targetPos, true, ORIGIN, 1L);
		machine.observeVision(changing, other, targetPos, true, ORIGIN, 2L);
		assertEquals(1, changing.visionProgress(),
				"a different visible candidate restarts the confirmation progress");
		assertEquals(other, changing.visionCandidate(), "the new candidate is tracked");
	}

	@Test
	void hearingFirstResetsVisionProgressAndWinsTheConflict() {
		HearingStateMachine machine = new HearingStateMachine(ServerConfig.Hearing.DEFAULTS);
		HearingState state = new HearingState();
		UUID candidate = UUID.randomUUID();
		Vec3 targetPos = new Vec3(3.0, 64.0, 0.0);
		for (int i = 0; i < 7; i++) {
			machine.observeVision(state, candidate, targetPos, true, ORIGIN, i);
		}
		assertEquals(7, state.visionProgress(), "precondition: one tick from confirmation");

		Vec3 noisePos = new Vec3(-4.0, 64.0, 0.0);
		assertTrue(machine.onHeard(state, memory(0, 0.3, noisePos), ORIGIN, 7L).accepted());
		assertEquals(AlertState.SUSPICIOUS, state.state(),
				"with HEARING_FIRST a valid sound beats an almost-confirmed sighting");
		assertEquals(0, state.visionProgress(), "the sound reset vision confirmation progress");
		assertNull(state.visionCandidate(), "the sound forgot the partially seen candidate");
		assertNull(state.targetId(), "hearing never sets a target");
		assertEquals(noisePos, state.investigatePoint(), "the body investigates the sound position");

		HearingStateMachine.VisionResult next = machine.observeVision(state, candidate, targetPos,
				true, ORIGIN, 8L);
		assertEquals(HearingStateMachine.VisionResult.NONE, next,
				"the next tick restarts vision at progress 1, not confirmation");
		assertEquals(1, state.visionProgress());
		assertEquals(AlertState.SUSPICIOUS, state.state(),
				"the state stays investigating the sound, not COMBAT");
	}

	/**
	 * S6-2 D101 rev2 (P2-B): {@code vision.confirmTicks=1} is a legal config. A
	 * sound accepted in this tick must still own the same-tick arbitration under
	 * {@code HEARING_FIRST}: vision may record progress but must not confirm
	 * {@code COMBAT} or clear the sound's investigation point. On the next tick
	 * with no new sound, vision may confirm normally.
	 */
	@Test
	void hearingFirstBlocksSameTickVisionConfirmationWithConfirmTicksOne() {
		ServerConfig.Hearing config = hearing(0.25, 0.90, 60, 2, 160, 100, 160, 20, 6.0, 70.0, 1,
				HearingPriority.HEARING_FIRST);
		HearingStateMachine machine = new HearingStateMachine(config);
		HearingState state = new HearingState();
		UUID candidate = UUID.randomUUID();
		Vec3 targetPos = new Vec3(3.0, 64.0, 0.0);
		Vec3 noisePos = new Vec3(-4.0, 64.0, 0.0);
		long tick = 42L;

		assertTrue(machine.onHeard(state, memory(0, 0.3, noisePos), ORIGIN, tick).accepted(),
				"precondition: the sound is accepted as a valid clue");
		assertEquals(tick, state.lastAcceptedHearingTick(),
				"the accepted sound tick must be recorded explicitly for arbitration");
		assertEquals(AlertState.SUSPICIOUS, state.state(),
				"precondition: a quiet sound starts SUSPICIOUS");
		assertEquals(noisePos, state.investigatePoint(),
				"precondition: the investigation point is the sound position");

		assertEquals(HearingStateMachine.VisionResult.NONE,
				machine.observeVision(state, candidate, targetPos, true, ORIGIN, tick),
				"HEARING_FIRST must not let same-tick vision confirm over the accepted sound "
						+ "with vision.confirmTicks=1");
		assertEquals(AlertState.SUSPICIOUS, state.state(),
				"the same-tick sighting must not turn the investigation into COMBAT");
		assertEquals(noisePos, state.investigatePoint(),
				"the same-tick sighting must not clear the sound investigation point");
		assertNull(state.targetId(), "the same-tick sighting must not record a COMBAT target");

		assertEquals(HearingStateMachine.VisionResult.CONFIRMED,
				machine.observeVision(state, candidate, targetPos, true, ORIGIN, tick + 1L),
				"the next tick without a new sound may confirm vision with confirmTicks=1");
		assertEquals(AlertState.COMBAT, state.state(),
				"vision confirmation on the following tick enters COMBAT");
		assertEquals(candidate, state.targetId(), "the confirmed candidate becomes the target id");
		assertNull(state.investigatePoint(),
				"COMBAT confirmation on the following tick clears the investigation point");
	}

	/**
	 * S6-2 D101 rev2 (P2-B contrast): the same legal
	 * {@code vision.confirmTicks=1} + same-tick sound under {@code VISION_FIRST}
	 * lets vision win the configured priority and confirm {@code COMBAT}.
	 */
	@Test
	void visionFirstConfirmsSameTickWithConfirmTicksOne() {
		ServerConfig.Hearing config = hearing(0.25, 0.90, 60, 2, 160, 100, 160, 20, 6.0, 70.0, 1,
				HearingPriority.VISION_FIRST);
		HearingStateMachine machine = new HearingStateMachine(config);
		HearingState state = new HearingState();
		UUID candidate = UUID.randomUUID();
		Vec3 targetPos = new Vec3(3.0, 64.0, 0.0);
		Vec3 noisePos = new Vec3(-4.0, 64.0, 0.0);
		long tick = 42L;

		assertTrue(machine.onHeard(state, memory(0, 0.3, noisePos), ORIGIN, tick).accepted(),
				"precondition: the sound is accepted under VISION_FIRST too");
		assertEquals(AlertState.SUSPICIOUS, state.state(),
				"precondition: the sound records its investigation");
		assertEquals(noisePos, state.investigatePoint(),
				"precondition: the sound position is the investigation point");

		assertEquals(HearingStateMachine.VisionResult.CONFIRMED,
				machine.observeVision(state, candidate, targetPos, true, ORIGIN, tick),
				"VISION_FIRST lets same-tick vision confirm with vision.confirmTicks=1");
		assertEquals(AlertState.COMBAT, state.state(),
				"under VISION_FIRST the same-tick sighting enters COMBAT");
		assertEquals(candidate, state.targetId(), "the confirmed candidate is the COMBAT target");
		assertNull(state.investigatePoint(),
				"COMBAT clears the sound investigation point under VISION_FIRST");
	}

	@Test
	void visionFirstKeepsProgressAndWinsTheConflict() {
		ServerConfig.Hearing config = hearing(0.25, 0.90, 60, 2, 160, 100, 160, 20, 6.0, 70.0, 8,
				HearingPriority.VISION_FIRST);
		HearingStateMachine machine = new HearingStateMachine(config);
		HearingState state = new HearingState();
		UUID candidate = UUID.randomUUID();
		Vec3 targetPos = new Vec3(3.0, 64.0, 0.0);
		for (int i = 0; i < 7; i++) {
			machine.observeVision(state, candidate, targetPos, true, ORIGIN, i);
		}

		Vec3 noisePos = new Vec3(-4.0, 64.0, 0.0);
		machine.onHeard(state, memory(0, 0.3, noisePos), ORIGIN, 7L);
		assertEquals(AlertState.SUSPICIOUS, state.state(),
				"the sound still records an investigation under VISION_FIRST");
		assertEquals(7, state.visionProgress(), "VISION_FIRST does not reset vision progress");

		assertEquals(HearingStateMachine.VisionResult.CONFIRMED,
				machine.observeVision(state, candidate, targetPos, true, ORIGIN, 8L),
				"the eighth visible tick confirms before the sound investigation takes over");
		assertEquals(AlertState.COMBAT, state.state(),
				"VISION_FIRST lets vision win the conflict");
		assertEquals(candidate, state.targetId(), "vision confirmation sets the COMBAT target id");
		assertNull(state.investigatePoint(), "COMBAT clears the sound investigation point");

		machine.onHeard(state, memory(1, 0.95, new Vec3(8.0, 64.0, 0.0)), ORIGIN, 9L);
		assertEquals(AlertState.COMBAT, state.state(),
				"under VISION_FIRST even a loud sound does not override a confirmed target");
		assertEquals(candidate, state.targetId(), "the confirmed target is kept");
		assertEquals(0, state.recentClueCount(),
				"a sound heard during a VISION_FIRST chase must not linger in the repeat window");

		// A quiet sound during the chase is consumed but does not count toward the
		// repeat window either; after losing the target a single new clue counts once.
		machine.onHeard(state, memory(2, 0.3, new Vec3(-2.0, 64.0, 0.0)), ORIGIN, 10L);
		assertEquals(0, state.recentClueCount(),
				"a quiet clue during a VISION_FIRST chase must not accumulate in the repeat window");
		for (int i = 0; i < machine.config().targetLossTicks(); i++) {
			machine.observeCombatTarget(state, true, false, null);
		}
		assertEquals(AlertState.SEARCHING, state.state(),
				"losing the target after the grace starts a search");
		machine.onHeard(state, memory(3, 0.3, new Vec3(0.0, 64.0, 5.0)), ORIGIN, 11L);
		assertEquals(1, state.recentClueCount(),
				"a clue after the chase starts a fresh repeat window instead of counting stale combat clues");
	}

	@Test
	void combatHoldsThroughTheLossGraceThenSearchesTheLastConfirmedPosition() {
		HearingStateMachine machine = new HearingStateMachine(ServerConfig.Hearing.DEFAULTS);
		HearingState state = combatState(machine, ORIGIN);
		Vec3 moved = new Vec3(4.0, 64.0, 1.0);
		assertEquals(HearingStateMachine.CombatResult.VISIBLE,
				machine.observeCombatTarget(state, true, true, moved),
				"a visible target refreshes the last confirmed position");
		assertEquals(moved, state.lastConfirmedTargetPos());

		for (int i = 1; i < 20; i++) {
			assertEquals(HearingStateMachine.CombatResult.HOLDING,
					machine.observeCombatTarget(state, true, false, null),
					"line of sight loss must be tolerated for 20 ticks, failed at " + i);
			assertEquals(AlertState.COMBAT, state.state());
			assertEquals(i, state.targetLostTicks());
		}
		assertEquals(HearingStateMachine.CombatResult.LOST,
				machine.observeCombatTarget(state, true, false, null),
				"the twentieth missing tick drops the target");
		assertEquals(AlertState.SEARCHING, state.state(),
				"losing the target after the grace moves to SEARCHING");
		assertNull(state.targetId(), "COMBAT target id is cleared on loss");
		assertEquals(moved, state.investigatePoint(),
				"the search goes to the last confirmed position, not an unseen live position");
		assertEquals(HearingState.Phase.WALK, state.phase(), "the search starts walking");
	}

	@Test
	void targetLossTicksIsConfigurable() {
		ServerConfig.Hearing config = hearing(0.25, 0.90, 60, 2, 160, 100, 160, 2, 6.0, 70.0, 8,
				HearingPriority.HEARING_FIRST);
		HearingStateMachine machine = new HearingStateMachine(config);
		HearingState state = combatState(machine, ORIGIN);
		assertEquals(HearingStateMachine.CombatResult.HOLDING,
				machine.observeCombatTarget(state, true, false, null));
		assertEquals(HearingStateMachine.CombatResult.LOST,
				machine.observeCombatTarget(state, true, false, null),
				"targetLoss.ticks=2 loses the target on the second missing tick");
		assertEquals(AlertState.SEARCHING, state.state());
	}

	@Test
	void aLoudSoundBreaksCombatButAQuietClueDoesNot() {
		HearingStateMachine machine = new HearingStateMachine(ServerConfig.Hearing.DEFAULTS);
		HearingState state = combatState(machine, ORIGIN);
		UUID target = state.targetId();
		Vec3 quiet = new Vec3(2.0, 64.0, 0.0);
		Vec3 loud = new Vec3(-8.0, 64.0, 0.0);

		assertEquals(HearingStateMachine.HeardResult.ACCEPTED,
				machine.onHeard(state, memory(0, 0.3, quiet), ORIGIN, 0L),
				"a single quiet clue is accepted but must not report an upgrade");
		assertEquals(AlertState.COMBAT, state.state(),
				"a single quiet clue must not interrupt the chase");
		assertEquals(target, state.targetId(), "the current target is kept");
		assertEquals(0, state.targetLostTicks(), "the quiet clue does not touch the loss timer");

		assertEquals(HearingStateMachine.HeardResult.UPGRADED,
				machine.onHeard(state, memory(1, 0.95, loud), ORIGIN, 1L),
				"an upgrading loud sound explicitly reports an upgrade");
		assertEquals(AlertState.SEARCHING, state.state(),
				"an upgrading loud sound takes priority over the chase");
		assertNull(state.targetId(), "the old target is dropped when investigating the new source");
		assertEquals(loud, state.investigatePoint(), "the new sound source is the investigation point");
	}

	/**
	 * S6-2 D101 rev3: an existing target (a vanilla retaliation target while CALM)
	 * counts as a chase. A single quiet clue is recorded for the repeat window but
	 * must not create a fake SUSPICIOUS/SEARCHING state; a loud sound or a second
	 * distinct quiet sequence in the window explicitly upgrades to SEARCHING.
	 */
	@Test
	void existingTargetCountsAsChaseAndOnlyAnUpgradeEntersSearching() {
		HearingStateMachine machine = new HearingStateMachine(ServerConfig.Hearing.DEFAULTS);
		HearingState state = new HearingState();
		Vec3 first = new Vec3(2.0, 64.0, 0.0);
		Vec3 second = new Vec3(-3.0, 64.0, 0.0);
		Vec3 loud = new Vec3(0.0, 64.0, 5.0);

		assertEquals(HearingStateMachine.HeardResult.ACCEPTED,
				machine.onHeard(state, memory(0, 0.3, first), ORIGIN, 0L, true),
				"a quiet clue during an existing chase is accepted without upgrading");
		assertEquals(AlertState.CALM, state.state(),
				"a quiet clue must not create a fake search while a target is held");
		assertNull(state.investigatePoint(), "a quiet clue must not set an investigation point");
		assertEquals(1, state.recentClueCount(), "the quiet clue is still kept for the repeat window");
		assertEquals(0L, state.lastConsumedSequence(), "the quiet clue consumes its sequence");

		assertEquals(HearingStateMachine.HeardResult.IGNORED,
				machine.onHeard(state, memory(0, 0.3, second), ORIGIN, 1L, true),
				"the same sequence must be refused and consumed only once");
		assertEquals(AlertState.CALM, state.state());
		assertEquals(1, state.recentClueCount(), "the replay must not count again");

		assertEquals(HearingStateMachine.HeardResult.UPGRADED,
				machine.onHeard(state, memory(1, 0.3, second), ORIGIN, 2L, true),
				"a second distinct quiet sequence in the window explicitly upgrades");
		assertEquals(AlertState.SEARCHING, state.state(),
				"the repeat threshold moves an existing chase to SEARCHING");
		assertEquals(second, state.investigatePoint(), "the upgrade investigates the newest clue");
		assertEquals(0, state.recentClueCount(), "crossing the repeat threshold resets the window");

		HearingState fresh = new HearingState();
		assertEquals(HearingStateMachine.HeardResult.UPGRADED,
				machine.onHeard(fresh, memory(2, 0.95, loud), ORIGIN, 0L, true),
				"a loud sound explicitly upgrades over an existing target");
		assertEquals(AlertState.SEARCHING, fresh.state());
		assertEquals(loud, fresh.investigatePoint(), "the loud sound becomes the investigation point");
		assertNull(fresh.targetId(), "the state machine clears any tracked target fields");
	}

	@Test
	void visionConfirmTicksIsConfigurable() {
		ServerConfig.Hearing config = hearing(0.25, 0.90, 60, 2, 160, 100, 160, 20, 6.0, 70.0, 2,
				HearingPriority.HEARING_FIRST);
		HearingStateMachine machine = new HearingStateMachine(config);
		HearingState state = new HearingState();
		UUID candidate = UUID.randomUUID();
		Vec3 targetPos = new Vec3(1.0, 64.0, 0.0);
		assertEquals(HearingStateMachine.VisionResult.NONE,
				machine.observeVision(state, candidate, targetPos, true, ORIGIN, 0L));
		assertEquals(HearingStateMachine.VisionResult.CONFIRMED,
				machine.observeVision(state, candidate, targetPos, true, ORIGIN, 1L),
				"vision.confirmTicks=2 confirms on the second visible tick");
		assertEquals(AlertState.COMBAT, state.state());
	}

	/**
	 * S6-3 D102: a hit is the highest-priority transition. From every alert state
	 * it moves to COMBAT toward the attacker, records the attacker position as the
	 * last confirmed position, restarts the loss timer, clears the investigation
	 * phase/vision progress/repeat clues, keeps an existing anchor (or captures
	 * the current position when there was none) and preserves the consumed sound
	 * sequence.
	 */
	@Test
	void aHitEntersCombatWithTheAttackerFromEveryAlertState() {
		HearingStateMachine machine = new HearingStateMachine(ServerConfig.Hearing.DEFAULTS);
		UUID attacker = UUID.randomUUID();
		Vec3 attackerPos = new Vec3(-4.0, 64.0, 2.0);
		Vec3 movedPos = new Vec3(9.0, 64.0, 9.0);
		Vec3 noise = new Vec3(2.0, 64.0, 0.0);

		// CALM: no anchor yet, so the hit captures the mob's position.
		HearingState calm = new HearingState();
		UUID sighting = UUID.randomUUID();
		for (int i = 0; i < 3; i++) {
			machine.observeVision(calm, sighting, attackerPos, true, ORIGIN, i);
		}
		assertEquals(3, calm.visionProgress(), "precondition: partial vision progress exists");
		assertNull(calm.anchor(), "precondition: CALM has no anchor");
		machine.onAttacked(calm, attacker, attackerPos, movedPos);
		assertHitState(calm, attacker, attackerPos, movedPos, "CALM");

		// SUSPICIOUS: one recorded clue and an anchor from the sound position.
		HearingState suspicious = new HearingState();
		machine.onHeard(suspicious, memory(4, 0.3, noise), ORIGIN, 0L);
		assertEquals(AlertState.SUSPICIOUS, suspicious.state());
		assertEquals(1, suspicious.recentClueCount(), "precondition: one clue recorded");
		machine.onAttacked(suspicious, attacker, attackerPos, movedPos);
		assertHitState(suspicious, attacker, attackerPos, ORIGIN, "SUSPICIOUS");
		assertEquals(4L, suspicious.lastConsumedSequence(),
				"a hit must preserve the consumed sound sequence");

		// SEARCHING: a loud clue started the search.
		HearingState searching = new HearingState();
		machine.onHeard(searching, memory(5, 0.95, noise), ORIGIN, 0L);
		assertEquals(AlertState.SEARCHING, searching.state());
		assertEquals(5L, searching.lastConsumedSequence(), "precondition: sequence 5 consumed");
		machine.onAttacked(searching, attacker, attackerPos, movedPos);
		assertHitState(searching, attacker, attackerPos, ORIGIN, "SEARCHING");

		// COMBAT: an existing chase of another target.
		HearingState combat = combatState(machine, ORIGIN);
		machine.onAttacked(combat, attacker, attackerPos, movedPos);
		assertHitState(combat, attacker, attackerPos, ORIGIN, "COMBAT");

		// RETURN: a short search timed out to the return walk.
		HearingStateMachine shortMachine = new HearingStateMachine(shortSearch(1, 0, 5));
		HearingState returning = new HearingState();
		shortMachine.onHeard(returning, memory(6, 0.3, noise), ORIGIN, 0L);
		shortMachine.tickInvestigation(returning, ORIGIN);
		assertEquals(AlertState.RETURN, returning.state(), "precondition: timed out to RETURN");
		machine.onAttacked(returning, attacker, attackerPos, movedPos);
		assertHitState(returning, attacker, attackerPos, ORIGIN, "RETURN");
	}

	private static void assertHitState(HearingState state, UUID attacker, Vec3 attackerPos,
			Vec3 expectedAnchor, String from) {
		assertEquals(AlertState.COMBAT, state.state(), from + ": a hit must enter COMBAT");
		assertEquals(attacker, state.targetId(), from + ": the attacker becomes the target");
		assertEquals(attackerPos, state.lastConfirmedTargetPos(),
				from + ": the attacker position is the last confirmed position");
		assertEquals(0, state.targetLostTicks(), from + ": the loss timer restarts at zero");
		assertEquals(expectedAnchor, state.anchor(),
				from + ": an existing anchor is kept, otherwise the mob position is captured");
		assertNull(state.investigatePoint(), from + ": the hit clears the investigation point");
		assertEquals(HearingState.Phase.NONE, state.phase(),
				from + ": the hit clears the investigation phase");
		assertEquals(0, state.phaseTicks(), from + ": the hit clears the phase timer");
		assertEquals(0, state.visionProgress(), from + ": the hit clears vision progress");
		assertNull(state.visionCandidate(), from + ": the hit clears the vision candidate");
		assertEquals(0, state.recentClueCount(), from + ": the hit clears stale repeat clues");
	}

	/**
	 * S6-3 D102: a second attacker replaces the target, moves the last known
	 * position to the new attacker and resets the loss grace; losing sight then
	 * searches the new last known position, not the old chase's.
	 */
	@Test
	void aSecondAttackerReplacesTheTargetAndResetsTheLossTimer() {
		HearingStateMachine machine = new HearingStateMachine(ServerConfig.Hearing.DEFAULTS);
		HearingState state = combatState(machine, ORIGIN);
		UUID first = state.targetId();
		for (int i = 0; i < 5; i++) {
			machine.observeCombatTarget(state, true, false, null);
		}
		assertEquals(5, state.targetLostTicks(), "precondition: the old target is inside the grace");

		UUID second = UUID.randomUUID();
		assertFalse(second.equals(first), "precondition: two distinct attackers");
		Vec3 secondPos = new Vec3(-4.0, 64.0, 2.0);
		Vec3 mobPos = new Vec3(1.0, 64.0, 1.0);
		machine.onAttacked(state, second, secondPos, mobPos);
		assertEquals(AlertState.COMBAT, state.state(), "the new hit keeps COMBAT");
		assertEquals(second, state.targetId(), "the second attacker replaces the old target");
		assertEquals(secondPos, state.lastConfirmedTargetPos(),
				"the last confirmed position moves to the second attacker");
		assertEquals(0, state.targetLostTicks(), "the loss timer resets for the new attacker");
		assertEquals(ORIGIN, state.anchor(), "the existing anchor is preserved");

		for (int i = 1; i < 20; i++) {
			assertEquals(HearingStateMachine.CombatResult.HOLDING,
					machine.observeCombatTarget(state, true, false, null),
					"the new target keeps the 20-tick loss grace, failed at " + i);
		}
		assertEquals(HearingStateMachine.CombatResult.LOST,
				machine.observeCombatTarget(state, true, false, null),
				"the 20th missing tick drops the new target too");
		assertEquals(AlertState.SEARCHING, state.state(), "losing the new target searches");
		assertEquals(secondPos, state.investigatePoint(),
				"the search goes to the second attacker's last known position");
	}
}
