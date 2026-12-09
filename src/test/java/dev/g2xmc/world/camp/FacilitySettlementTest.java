package dev.g2xmc.world.camp;

import static dev.g2xmc.world.camp.FacilityAuthorization.Facility.AMMO_RECYCLING_STATION;
import static dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.g2xmc.world.camp.FacilityAuthorization.CampAuthorizations;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityAuthorization.FeeKind;
import dev.g2xmc.world.camp.FacilityAuthorization.Quote;
import dev.g2xmc.world.camp.FacilityAuthorization.Refusal;
import dev.g2xmc.world.camp.FacilityAuthorization.WorldEntitlements;
import dev.g2xmc.world.camp.FacilitySettlement.Balance;
import dev.g2xmc.world.camp.FacilitySettlement.Effects;
import dev.g2xmc.world.camp.FacilitySettlement.Journal;
import dev.g2xmc.world.camp.FacilitySettlement.Ledger;
import dev.g2xmc.world.camp.FacilitySettlement.Mismatched;
import dev.g2xmc.world.camp.FacilitySettlement.Outcome;
import dev.g2xmc.world.camp.FacilitySettlement.Pending;
import dev.g2xmc.world.camp.FacilitySettlement.Record;
import dev.g2xmc.world.camp.FacilitySettlement.Recovery;
import dev.g2xmc.world.camp.FacilitySettlement.Settled;

/**
 * The settlement protocol: a crash between the two halves must be recoverable, and
 * recovery must never charge twice.
 *
 * <p>The ledger is a fake that tests can move independently of the caller, which is
 * what lets {@link #aStaleFreeQuoteIsRefusedOnceAnotherCampHasClaimed} prove the
 * PR #36 point: admission reads the authority, not a snapshot the caller has been
 * holding.
 */
class FacilitySettlementTest {
	private static final long STANDARD_FEE = 20;
	private static final UUID ALICE = new UUID(0, 10);
	private static final UUID BOB = new UUID(0, 11);
	private static final UUID WORLD_ID = new UUID(0, 1);

	private final FakeLedger ledger = new FakeLedger();
	private final CampAuthorizations north = new CampAuthorizations(new UUID(0, 2), Set.of());
	private final CampAuthorizations south = new CampAuthorizations(new UUID(0, 3), Set.of());

	/** The authority, mutable so a test can change the world under a held quote. */
	private static final class FakeLedger implements Ledger {
		private WorldEntitlements world = new WorldEntitlements(WORLD_ID, Set.of());
		private final Map<UUID, CampAuthorizations> camps = new HashMap<>();

		@Override
		public WorldEntitlements world() {
			return world;
		}

		@Override
		public CampAuthorizations camp(UUID campId) {
			return camps.getOrDefault(campId, new CampAuthorizations(campId, Set.of()));
		}

		void claim(Facility facility) {
			Set<Facility> next = new HashSet<>(world.claimed());
			next.add(facility);
			world = new WorldEntitlements(world.worldId(), next);
		}

		void authorize(UUID campId, Facility facility) {
			CampAuthorizations current = camp(campId);
			Set<Facility> next = new HashSet<>(current.authorized());
			next.add(facility);
			camps.put(campId, new CampAuthorizations(campId, next));
		}
	}

	/** Journal with the durability a real store would have: records survive a restart. */
	private static final class MemoryJournal implements Journal {
		private final Map<UUID, Record> records = new HashMap<>();

		@Override
		public Optional<Record> find(UUID settlementId) {
			return Optional.ofNullable(records.get(settlementId));
		}

		@Override
		public void save(Record record) {
			records.put(record.settlementId(), record);
		}

		@Override
		public List<Record> unfinished() {
			List<Record> out = new ArrayList<>();
			for (Record r : records.values()) {
				if (!r.complete()) {
					out.add(r);
				}
			}
			return out;
		}

		int size() {
			return records.size();
		}
	}

	/**
	 * Effects that record every application and can be told to fail.
	 *
	 * <p>Only a first-free purchase consumes the world entitlement, matching the
	 * interface contract. An earlier version added it unconditionally, which hid the
	 * fact that nothing asserted "a paid purchase does not consume the world claim".
	 */
	private static class CountingEffects implements Effects {
		private final Set<UUID> paid = new HashSet<>();
		private final Set<UUID> authorized = new HashSet<>();
		private final Set<UUID> gifted = new HashSet<>();

		int paymentCalls;
		int authorizationCalls;
		int giftCalls;
		long totalCharged;
		Set<Facility> claimedInLedger = Set.of();
		Set<Facility> authorizedInCamp = Set.of();

		boolean failPayment;
		boolean failAuthorization;
		boolean failGift;
		boolean unavailableGift;

		@Override
		public boolean paymentApplied(UUID settlementId) {
			return paid.contains(settlementId);
		}

		@Override
		public void applyPayment(Record record) {
			if (failPayment) {
				throw new IllegalStateException("crash before payment landed");
			}
			paymentCalls++;
			paid.add(record.settlementId());
			totalCharged += record.fee();
		}

		@Override
		public boolean authorizationApplied(UUID settlementId) {
			return authorized.contains(settlementId);
		}

		@Override
		public void applyAuthorization(Record record) {
			if (failAuthorization) {
				throw new IllegalStateException("crash before authorization landed");
			}
			authorizationCalls++;
			authorized.add(record.settlementId());
			Set<Facility> camp = new HashSet<>(authorizedInCamp);
			camp.add(record.facility());
			authorizedInCamp = Set.copyOf(camp);
			if (record.kind() == FeeKind.FIRST_FREE) {
				Set<Facility> next = new HashSet<>(claimedInLedger);
				next.add(record.facility());
				claimedInLedger = Set.copyOf(next);
			}
		}

		@Override
		public boolean giftApplied(UUID settlementId) {
			return gifted.contains(settlementId);
		}

		@Override
		public void applyGift(Record record) {
			if (unavailableGift) {
				throw new Effects.Unavailable("chunk unloaded");
			}
			if (failGift) {
				throw new IllegalStateException("crash before the gift was dropped");
			}
			giftCalls++;
			gifted.add(record.settlementId());
		}
	}

	private Quote quote(CampAuthorizations camp, UUID payer, Facility facility) {
		return FacilityAuthorization.quote(ledger.world(), camp, payer, facility, STANDARD_FEE);
	}

	private static UUID id(int n) {
		return new UUID(1, n);
	}

	// --- basics ------------------------------------------------------------

	@Test
	void aFreeFirstPurchaseIsChargedNothingAndGrantsTheGift() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		Outcome outcome = FacilitySettlement.settle(id(1), quote(north, ALICE, WEAPON_VAULT), ledger,
				STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects);

		Record record = assertInstanceOf(Settled.class, outcome).record();
		assertEquals(FeeKind.FIRST_FREE, record.kind());
		assertEquals(0L, record.fee());
		assertTrue(record.giftDue());
		assertTrue(record.complete());
		assertEquals(Set.of(WEAPON_VAULT), effects.claimedInLedger);
		assertEquals(0L, effects.totalCharged, "a first-free purchase takes no money");
		assertEquals(1, effects.giftCalls);
	}

	@Test
	void aPaidPurchaseIsChargedAndLeavesTheWorldEntitlementAlone() {
		ledger.claim(WEAPON_VAULT);
		CountingEffects effects = new CountingEffects();
		MemoryJournal journal = new MemoryJournal();

		Outcome outcome = FacilitySettlement.settle(id(2), quote(north, ALICE, WEAPON_VAULT), ledger,
				STANDARD_FEE, new Balance(ALICE, 100), true, journal, effects);

		Record record = assertInstanceOf(Settled.class, outcome).record();
		assertEquals(FeeKind.STANDARD, record.kind());
		assertEquals(STANDARD_FEE, record.fee());
		assertFalse(record.giftDue(), "a paid purchase never grants the workstation gift");
		assertEquals(STANDARD_FEE, effects.totalCharged);
		assertEquals(0, effects.giftCalls);
		assertEquals(Set.of(), effects.claimedInLedger,
				"the double starts empty, so a paid purchase has to leave it empty");
	}

	@Test
	void aRefusedQuoteWritesNothing() {
		ledger.claim(WEAPON_VAULT);
		Quote paid = quote(north, ALICE, WEAPON_VAULT);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		Outcome outcome = FacilitySettlement.settle(id(3), paid, ledger, STANDARD_FEE,
				new Balance(ALICE, 5), false, journal, effects);

		assertEquals(Refusal.INSUFFICIENT_BALANCE,
				assertInstanceOf(FacilitySettlement.Refused.class, outcome).reason());
		assertEquals(0, journal.size(), "a refusal must not leave an intent behind");
		assertEquals(0, effects.paymentCalls);
		assertEquals(0, effects.authorizationCalls);
	}

	// --- PR #36: the admission boundary reads the authority -----------------

	/**
	 * The hole the reservation could not close, and the one this fix is about.
	 *
	 * <p>B holds a free quote while the ledger was still unclaimed. A's purchase then
	 * claims the world entitlement. B's <em>same</em> quote must now be stale: it is
	 * refused, charges nothing, drops no second gift, and B can only buy by getting a
	 * fresh quote — which is priced as paid.
	 */
	@Test
	void aStaleFreeQuoteIsRefusedOnceAnotherCampHasClaimed() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		// B prices its purchase while the world entitlement is still unclaimed.
		Quote bobsFreeQuote = quote(south, BOB, WEAPON_VAULT);
		assertEquals(FeeKind.FIRST_FREE, bobsFreeQuote.kind());

		// Meanwhile A buys first and completes.
		assertInstanceOf(Settled.class, FacilitySettlement.settle(id(70), quote(north, ALICE, WEAPON_VAULT),
				ledger, STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects));
		ledger.claim(WEAPON_VAULT);
		int giftsBefore = effects.giftCalls;

		// B retries with the same quote it has been holding.
		Outcome stale = FacilitySettlement.settle(id(71), bobsFreeQuote, ledger, STANDARD_FEE,
				new Balance(BOB, 100), true, journal, effects);

		assertEquals(Refusal.STALE_QUOTE,
				assertInstanceOf(FacilitySettlement.Refused.class, stale).reason(),
				"a free quote priced before the claim must not be honoured afterwards");
		assertEquals(0L, effects.totalCharged, "a stale quote charges nothing");
		assertEquals(giftsBefore, effects.giftCalls, "and drops no second gift");
		assertEquals(1, journal.size(), "only A's intent exists; the stale request wrote none");

		// Only a fresh quote lets B buy, and it is now a paid purchase.
		Outcome fresh = FacilitySettlement.settle(id(72), quote(south, BOB, WEAPON_VAULT), ledger,
				STANDARD_FEE, new Balance(BOB, 100), true, journal, effects);
		Record bought = assertInstanceOf(Settled.class, fresh).record();
		assertEquals(FeeKind.STANDARD, bought.kind());
		assertEquals(STANDARD_FEE, bought.fee());
		assertFalse(bought.giftDue());
	}

	@Test
	void anUnfinishedFreeIntentBlocksAnotherCampsFreeRequestForTheSameFacility() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failAuthorization = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(30), quote(north, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));
		assertEquals(1, journal.unfinished().size());

		effects.failAuthorization = false;
		Outcome blocked = FacilitySettlement.settle(id(31), quote(south, BOB, WEAPON_VAULT), ledger,
				STANDARD_FEE, new Balance(BOB, 0), true, journal, effects);

		Pending pending = assertInstanceOf(Pending.class, blocked);
		assertEquals(1, journal.size(), "the blocked request must not add an intent of its own");
		assertEquals(id(30), pending.blockingSettlement());
	}

	@Test
	void aStuckKeyDoesNotBlockADifferentFacility() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failAuthorization = true;
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(32), quote(north, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));

		effects.failAuthorization = false;
		Outcome outcome = FacilitySettlement.settle(id(33), quote(north, ALICE, AMMO_RECYCLING_STATION),
				ledger, STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects);

		assertInstanceOf(Settled.class, outcome, "one stuck entry must not hold up unrelated ones");
	}

	// --- PR #32: retry, balance owner --------------------------------------

	@Test
	void retryingACompletedIdChargesOnce() {
		ledger.claim(WEAPON_VAULT);
		Quote paid = quote(north, ALICE, WEAPON_VAULT);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		UUID settlementId = id(10);

		assertInstanceOf(Settled.class, FacilitySettlement.settle(settlementId, paid, ledger,
				STANDARD_FEE, new Balance(ALICE, 100), false, journal, effects));
		Outcome second = FacilitySettlement.settle(settlementId, paid, ledger, STANDARD_FEE,
				new Balance(ALICE, 100), false, journal, effects);

		assertInstanceOf(Settled.class, second, "a completed id returns its receipt");
		assertEquals(1, effects.paymentCalls);
		assertEquals(STANDARD_FEE, effects.totalCharged, "the player pays once, not twice");
		assertEquals(1, journal.size(), "and the journal keeps one record, not two");
	}

	@Test
	void aBalanceFromSomeoneElseIsRejected() {
		ledger.claim(WEAPON_VAULT);
		Quote aliceQuote = quote(north, ALICE, WEAPON_VAULT);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		assertThrows(IllegalArgumentException.class, () -> FacilitySettlement.settle(
				id(11), aliceQuote, ledger, STANDARD_FEE, new Balance(BOB, 1_000_000L),
				false, journal, effects),
				"a quote priced for Alice must not be approved against Bob's money");
		assertEquals(0, journal.size());
		assertEquals(0, effects.paymentCalls);
	}

	// --- PR #34: resume, mismatch ------------------------------------------

	@Test
	void retryingAnUnfinishedIdResumesInsteadOfAnsweringDuplicate() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failGift = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(40), quote(north, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));
		assertEquals(0, effects.giftCalls);
		assertEquals(1, journal.unfinished().size());

		effects.failGift = false;
		Outcome retried = FacilitySettlement.settle(id(40), quote(north, ALICE, WEAPON_VAULT), ledger,
				STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects);

		Settled settled = assertInstanceOf(Settled.class, retried,
				"an unfinished id is resumed, not treated as done");
		assertTrue(settled.record().complete());
		assertEquals(1, effects.paymentCalls, "resuming must not charge a second time");
		assertEquals(1, effects.giftCalls);
		assertTrue(journal.unfinished().isEmpty());
	}

	@Test
	void reusingAnIdForADifferentPurchaseIsRefusedWithoutLeakingTheOldRecord() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		UUID settlementId = id(41);

		assertInstanceOf(Settled.class, FacilitySettlement.settle(settlementId,
				quote(north, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));

		Outcome reused = FacilitySettlement.settle(settlementId,
				quote(north, ALICE, AMMO_RECYCLING_STATION), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects);

		Mismatched mismatched = assertInstanceOf(Mismatched.class, reused,
				"a mismatched request must not be told its own purchase succeeded");
		assertEquals(settlementId, mismatched.settlementId());
	}

	// --- PR #34: effects are the only writer -------------------------------

	@Test
	void settlingTwoFacilitiesKeepsTheEarlierAuthorization() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		assertInstanceOf(Settled.class, FacilitySettlement.settle(id(50), quote(north, ALICE, WEAPON_VAULT),
				ledger, STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects));
		// The first purchase's effects wrote both halves; the test mirrors that into the
		// fake ledger so the second purchase sees the current state.
		ledger.claim(WEAPON_VAULT);
		ledger.authorize(north.campId(), WEAPON_VAULT);

		assertInstanceOf(Settled.class, FacilitySettlement.settle(id(51),
				quote(ledger.camp(north.campId()), ALICE, AMMO_RECYCLING_STATION),
				ledger, STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects));

		assertEquals(Set.of(WEAPON_VAULT, AMMO_RECYCLING_STATION), effects.authorizedInCamp,
				"buying a second facility must not drop the first authorization");
		assertEquals(Set.of(WEAPON_VAULT, AMMO_RECYCLING_STATION), effects.claimedInLedger);
	}

	@Test
	void recoveryNeedsNoFollowUpWriteFromTheCaller() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects crashing = new CountingEffects();
		crashing.failGift = true;
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(60), quote(north, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, crashing));

		CountingEffects effects = new CountingEffects();
		FacilitySettlement.recover(journal, effects);

		assertEquals(Set.of(WEAPON_VAULT), effects.claimedInLedger);
		assertEquals(Set.of(WEAPON_VAULT), effects.authorizedInCamp);
		assertEquals(1, effects.giftCalls);
		assertTrue(journal.unfinished().isEmpty());
	}

	// --- recovery: two unfinished records, one of each outcome --------------

	/**
	 * The test the review asked for: two records still unfinished when recovery runs,
	 * one completing and one not — proven in the same pass, not by completing the
	 * second beforehand.
	 */
	@Test
	void recoveryCompletesOneUnfinishedRecordWhileAnotherStaysBlocked() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failGift = true;

		// Two separate intents, both unfinished, different facilities so neither blocks
		// the other's reservation.
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(80), quote(north, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(81), quote(north, ALICE, AMMO_RECYCLING_STATION), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));
		assertEquals(2, journal.unfinished().size(), "both must be unfinished before recovery runs");

		CountingEffects recoveryEffects = new CountingEffects() {
			@Override
			public void applyGift(Record record) {
				if (record.settlementId().equals(id(81))) {
					throw new Effects.Unavailable("chunk still unloaded");
				}
				super.applyGift(record);
			}
		};
		Recovery recovery = FacilitySettlement.recover(journal, recoveryEffects);

		assertTrue(recovery.completed().contains(id(80)), "the available record completes");
		assertTrue(recovery.failed().containsKey(id(81)), "the unavailable one is reported, not hidden");
		assertFalse(recovery.allDone());
		assertEquals(Set.of(id(81)), recovery.retryable(),
				"an Unavailable effect is a retry, not a permanent failure");
		assertEquals(Set.of(), recovery.permanent());
		assertEquals(1, journal.unfinished().size(), "the blocked record stays in the journal");
	}

	@Test
	void recoverySeparatesPermanentFailuresFromRetryableOnes() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects crashing = new CountingEffects();
		crashing.failGift = true;
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(82), quote(north, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, crashing));

		CountingEffects broken = new CountingEffects();
		broken.failGift = true;
		Recovery recovery = FacilitySettlement.recover(journal, broken);

		assertEquals(Set.of(id(82)), recovery.permanent(),
				"a bare exception is reported as needing a human, not an infinite retry");
		assertEquals(Set.of(), recovery.retryable());
		assertEquals("crash before the gift was dropped", recovery.failed().get(id(82)).reason());
	}

	@Test
	void recoveryNeverReleasesAnIntentThatMayHaveCharged() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failAuthorization = true;
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(83), quote(north, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));

		CountingEffects alwaysBroken = new CountingEffects();
		alwaysBroken.failAuthorization = true;
		FacilitySettlement.recover(journal, alwaysBroken);
		FacilitySettlement.recover(journal, alwaysBroken);

		assertEquals(1, journal.unfinished().size(),
				"a record that may have charged is never dropped by recovery");
	}

	// --- interruption and recovery -----------------------------------------

	@Test
	void anInterruptionAfterTheIntentButBeforeAnyEffectIsFinishedByRecovery() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failPayment = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(20), quote(north, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));
		assertEquals(1, journal.unfinished().size(),
				"the intent must survive the crash, or there is nothing to recover");

		effects.failPayment = false;
		Recovery recovery = FacilitySettlement.recover(journal, effects);
		assertTrue(recovery.allDone());
		assertEquals(Set.of(id(20)), recovery.completed());
		assertEquals(0L, effects.totalCharged);
		assertEquals(1, effects.giftCalls);
	}

	@Test
	void aPaidPurchaseInterruptedAfterTheChargeDoesNotChargeAgain() {
		ledger.claim(WEAPON_VAULT);
		Quote paid = quote(north, ALICE, WEAPON_VAULT);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failAuthorization = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(22), paid, ledger, STANDARD_FEE, new Balance(ALICE, 100), false, journal, effects));
		assertEquals(STANDARD_FEE, effects.totalCharged, "the charge really landed before the crash");

		effects.failAuthorization = false;
		FacilitySettlement.recover(journal, effects);

		assertEquals(1, effects.paymentCalls, "recovery must not debit the player again");
		assertEquals(STANDARD_FEE, effects.totalCharged,
				"the player paid once, not twice, for one authorization");
		assertEquals(Set.of(), effects.claimedInLedger,
				"and a paid recovery must still not claim the world entitlement");
	}

	@Test
	void anInterruptionBeforeTheGiftDropsExactlyOne() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failGift = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(23), quote(north, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));
		assertEquals(0, effects.giftCalls);

		effects.failGift = false;
		FacilitySettlement.recover(journal, effects);
		FacilitySettlement.recover(journal, effects);

		assertEquals(1, effects.giftCalls,
				"the workstation is dropped once, no matter how many times recovery runs");
		assertEquals(0, journal.unfinished().size());
	}

	@Test
	void recoveryOnACleanJournalDoesNothing() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		FacilitySettlement.settle(id(24), quote(north, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects);

		int before = effects.paymentCalls + effects.authorizationCalls + effects.giftCalls;
		Recovery recovery = FacilitySettlement.recover(journal, effects);
		assertTrue(recovery.allDone());
		assertTrue(recovery.completed().isEmpty());
		assertEquals(before, effects.paymentCalls + effects.authorizationCalls + effects.giftCalls,
				"a completed settlement must not be re-applied on startup");
	}

	@Test
	void aRecordCannotClaimAGiftOnAPaidPurchase() {
		assertThrows(IllegalArgumentException.class,
				() -> new Record(UUID.randomUUID(), WORLD_ID, north.campId(), ALICE,
						WEAPON_VAULT, FeeKind.STANDARD, STANDARD_FEE, true, false),
				"the record refuses an impossible combination rather than trusting the caller");
		assertThrows(IllegalArgumentException.class,
				() -> new Record(UUID.randomUUID(), WORLD_ID, north.campId(), ALICE,
						WEAPON_VAULT, FeeKind.FIRST_FREE, -1, false, false));
	}

	@Test
	void aBalanceCannotBeNegative() {
		assertThrows(IllegalArgumentException.class, () -> new Balance(ALICE, -1));
	}
}
