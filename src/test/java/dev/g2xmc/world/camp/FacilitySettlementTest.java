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
 * <p>Covers what the reviews required. From PR #32: retries reuse the settlement id,
 * a balance has to belong to the payer the quote was priced for, and recovery has a
 * declared ordering. From PR #34: the reservation is enforced rather than merely
 * documented, an unfinished id resumes instead of answering "duplicate", a
 * mismatched id is refused outright, a stuck key blocks only itself, and the effects
 * are the only writer.
 */
class FacilitySettlementTest {
	private static final long STANDARD_FEE = 20;
	private static final UUID ALICE = new UUID(0, 10);
	private static final UUID BOB = new UUID(0, 11);

	private final WorldEntitlements world = new WorldEntitlements(new UUID(0, 1), Set.of());
	private final CampAuthorizations north = new CampAuthorizations(new UUID(0, 2), Set.of());
	private final CampAuthorizations south = new CampAuthorizations(new UUID(0, 3), Set.of());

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
			// Snapshot, as the interface requires: recover() saves while iterating.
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
	 * <p>The world claim is only added for a first-free purchase, matching the
	 * interface contract and the facility actually bought. An earlier version added it
	 * unconditionally, which hid the fact that nothing asserted "a paid purchase does
	 * not consume the world entitlement".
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
			// Only a first-free purchase consumes the world entitlement.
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
			if (failGift) {
				throw new IllegalStateException("crash before the gift was dropped");
			}
			giftCalls++;
			gifted.add(record.settlementId());
		}
	}

	private Quote firstFreeQuote(long fee) {
		return FacilityAuthorization.quote(world, north, ALICE, WEAPON_VAULT, fee);
	}

	private Quote paidQuote(WorldEntitlements claimed, CampAuthorizations camp, UUID payer, Facility facility) {
		return FacilityAuthorization.quote(claimed, camp, payer, facility, STANDARD_FEE);
	}

	private static UUID id(int n) {
		return new UUID(1, n);
	}

	// --- basics ------------------------------------------------------------

	@Test
	void aFreeFirstPurchaseIsChargedNothingAndGrantsTheGift() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		Outcome outcome = FacilitySettlement.settle(id(1), firstFreeQuote(STANDARD_FEE),
				world, north, STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects);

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
		WorldEntitlements alreadyClaimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote paid = paidQuote(alreadyClaimed, north, ALICE, WEAPON_VAULT);
		assertEquals(FeeKind.STANDARD, paid.kind());

		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		Outcome outcome = FacilitySettlement.settle(id(2), paid, alreadyClaimed, north, STANDARD_FEE,
				new Balance(ALICE, 100), true, journal, effects);

		Record record = assertInstanceOf(Settled.class, outcome).record();
		assertEquals(STANDARD_FEE, record.fee());
		assertFalse(record.giftDue(), "a paid purchase never grants the workstation gift");
		assertEquals(STANDARD_FEE, effects.totalCharged);
		assertEquals(0, effects.giftCalls);
		assertEquals(Set.of(), effects.claimedInLedger,
				"the double starts empty, so a paid purchase has to leave it empty");
	}

	@Test
	void aRefusedQuoteWritesNothing() {
		WorldEntitlements claimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote paid = paidQuote(claimed, north, ALICE, WEAPON_VAULT);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		Outcome outcome = FacilitySettlement.settle(id(3), paid, claimed, north, STANDARD_FEE,
				new Balance(ALICE, 5), false, journal, effects);

		assertEquals(Refusal.INSUFFICIENT_BALANCE,
				assertInstanceOf(FacilitySettlement.Refused.class, outcome).reason());
		assertEquals(0, journal.size(), "a refusal must not leave an intent behind");
		assertEquals(0, effects.paymentCalls);
		assertEquals(0, effects.authorizationCalls);
	}

	// --- PR #32: retry, balance owner --------------------------------------

	@Test
	void retryingACompletedIdChargesOnce() {
		WorldEntitlements claimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote paid = paidQuote(claimed, north, ALICE, WEAPON_VAULT);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		UUID settlementId = id(10);

		Outcome first = FacilitySettlement.settle(settlementId, paid, claimed, north, STANDARD_FEE,
				new Balance(ALICE, 100), false, journal, effects);
		Outcome second = FacilitySettlement.settle(settlementId, paid, claimed, north, STANDARD_FEE,
				new Balance(ALICE, 100), false, journal, effects);

		assertInstanceOf(Settled.class, first);
		assertInstanceOf(Settled.class, second, "a completed id returns its receipt");
		assertEquals(1, effects.paymentCalls);
		assertEquals(STANDARD_FEE, effects.totalCharged, "the player pays once, not twice");
		assertEquals(1, journal.size(), "and the journal keeps one record, not two");
	}

	@Test
	void aBalanceFromSomeoneElseIsRejected() {
		WorldEntitlements claimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote aliceQuote = paidQuote(claimed, north, ALICE, WEAPON_VAULT);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		assertThrows(IllegalArgumentException.class, () -> FacilitySettlement.settle(
				id(11), aliceQuote, claimed, north, STANDARD_FEE,
				new Balance(BOB, 1_000_000L), false, journal, effects),
				"a quote priced for Alice must not be approved against Bob's money");
		assertEquals(0, journal.size());
		assertEquals(0, effects.paymentCalls);
	}

	// --- PR #34 fix 1: the reservation is enforced -------------------------

	@Test
	void anUnfinishedFreeIntentBlocksAnotherCampsFreeRequestForTheSameFacility() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failAuthorization = true;

		// The free intent is recorded, then the authorization fails.
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(30), firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));
		assertEquals(1, journal.unfinished().size());

		// Another camp asks for the same facility while the world entitlement is still
		// unspent in the ledger -- exactly the state that used to admit a second free
		// purchase.
		effects.failAuthorization = false;
		Quote southFree = FacilityAuthorization.quote(world, south, BOB, WEAPON_VAULT, STANDARD_FEE);
		Outcome blocked = FacilitySettlement.settle(id(31), southFree, world, south, STANDARD_FEE,
				new Balance(BOB, 0), true, journal, effects);

		Pending pending = assertInstanceOf(Pending.class, blocked);
		assertEquals(1, journal.size(), "the blocked request must not add an intent of its own");
		assertEquals(id(30), pending.blocking().settlementId(),
				"the pending answer names the intent that owns the key");
	}

	@Test
	void aStuckKeyDoesNotBlockADifferentFacility() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failAuthorization = true;
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(32), firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));

		effects.failAuthorization = false;
		Quote other = FacilityAuthorization.quote(world, north, ALICE, AMMO_RECYCLING_STATION, STANDARD_FEE);
		Outcome outcome = FacilitySettlement.settle(id(33), other, world, north, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects);

		assertInstanceOf(Settled.class, outcome, "one stuck entry must not hold up unrelated ones");
	}

	@Test
	void recoveryReportsOneBlockedEntryWhileTheOtherCompletes() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failAuthorization = true;
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(34), firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));

		Quote other = FacilityAuthorization.quote(world, north, ALICE, AMMO_RECYCLING_STATION, STANDARD_FEE);
		effects.failAuthorization = false;
		assertInstanceOf(Settled.class, FacilitySettlement.settle(id(35), other, world, north,
				STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects));

		// Recovery runs with the first entry still unable to complete.
		CountingEffects recoveryEffects = new CountingEffects() {
			@Override
			public void applyAuthorization(Record record) {
				if (record.settlementId().equals(id(34))) {
					throw new IllegalStateException("still blocked");
				}
				super.applyAuthorization(record);
			}
		};
		Recovery recovery = FacilitySettlement.recover(journal, recoveryEffects);

		assertTrue(recovery.blocked().contains(id(34)), "the unavailable entry is reported, not hidden");
		assertFalse(recovery.blocked().contains(id(35)), "a completable entry still completes");
		assertTrue(recovery.completed().isEmpty(),
				"nothing was unfinished except the blocked one, so nothing else completes");
		assertEquals(1, journal.unfinished().size());
	}

	// --- PR #34 fix 2: unfinished resumes, mismatched is refused -----------

	@Test
	void retryingAnUnfinishedIdResumesInsteadOfAnsweringDuplicate() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failGift = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(40), firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));
		assertEquals(0, effects.giftCalls);
		assertEquals(1, journal.unfinished().size());

		// The client retries after its response was lost; the quote may even have aged.
		effects.failGift = false;
		Outcome retried = FacilitySettlement.settle(id(40), firstFreeQuote(STANDARD_FEE),
				world, north, STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects);

		Settled settled = assertInstanceOf(Settled.class, retried,
				"an unfinished id is resumed, not treated as done");
		assertTrue(settled.record().complete());
		assertEquals(1, effects.paymentCalls, "resuming must not charge a second time");
		assertEquals(1, effects.giftCalls);
		assertTrue(journal.unfinished().isEmpty());
	}

	@Test
	void reusingAnIdForADifferentPurchaseIsRefused() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		UUID settlementId = id(41);

		assertInstanceOf(Settled.class, FacilitySettlement.settle(settlementId,
				firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));

		Quote different = FacilityAuthorization.quote(world, north, ALICE, AMMO_RECYCLING_STATION, STANDARD_FEE);
		Outcome reused = FacilitySettlement.settle(settlementId, different, world, north, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects);

		assertInstanceOf(Mismatched.class, reused,
				"a mismatched request must not be told its own purchase succeeded");
	}

	// --- PR #34 fix 3: effects are the only writer -------------------------

	@Test
	void settlingTwoFacilitiesKeepsTheEarlierAuthorization() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		assertInstanceOf(Settled.class, FacilitySettlement.settle(id(50), firstFreeQuote(STANDARD_FEE),
				world, north, STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects));

		// The caller must re-read the ledger for the second purchase, because the first
		// set's effects wrote it -- there is no snapshot to store instead.
		WorldEntitlements afterFirst = new WorldEntitlements(world.worldId(), effects.claimedInLedger);
		CampAuthorizations campAfterFirst = new CampAuthorizations(north.campId(), effects.authorizedInCamp);
		Quote second = FacilityAuthorization.quote(afterFirst, campAfterFirst, ALICE,
				AMMO_RECYCLING_STATION, STANDARD_FEE);
		assertInstanceOf(Settled.class, FacilitySettlement.settle(id(51), second, afterFirst, campAfterFirst,
				STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects));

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
				id(60), firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, crashing));

		CountingEffects effects = new CountingEffects();
		FacilitySettlement.recover(journal, effects);

		// The effects applied everything; Settled has no snapshot fields, so there is
		// nothing for the caller to write a second time.
		assertEquals(Set.of(WEAPON_VAULT), effects.claimedInLedger);
		assertEquals(Set.of(WEAPON_VAULT), effects.authorizedInCamp);
		assertEquals(1, effects.giftCalls);
		assertTrue(journal.unfinished().isEmpty());
	}

	// --- interruption and recovery -----------------------------------------

	@Test
	void anInterruptionAfterTheIntentButBeforeAnyEffectIsFinishedByRecovery() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failPayment = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(20), firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE,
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
		WorldEntitlements claimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote paid = paidQuote(claimed, north, ALICE, WEAPON_VAULT);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failAuthorization = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(22), paid, claimed, north, STANDARD_FEE, new Balance(ALICE, 100),
				false, journal, effects));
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
				id(23), firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE,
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
		FacilitySettlement.settle(id(24), firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE,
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
				() -> new Record(UUID.randomUUID(), world.worldId(), north.campId(), ALICE,
						WEAPON_VAULT, FeeKind.STANDARD, STANDARD_FEE, true, false),
				"the record refuses an impossible combination rather than trusting the caller");
		assertThrows(IllegalArgumentException.class,
				() -> new Record(UUID.randomUUID(), world.worldId(), north.campId(), ALICE,
						WEAPON_VAULT, FeeKind.FIRST_FREE, -1, false, false));
	}

	@Test
	void aBalanceCannotBeNegative() {
		assertThrows(IllegalArgumentException.class, () -> new Balance(ALICE, -1));
	}
}
