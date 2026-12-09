package dev.g2xmc.world.camp;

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
import dev.g2xmc.world.camp.FacilitySettlement.Duplicate;
import dev.g2xmc.world.camp.FacilitySettlement.Effects;
import dev.g2xmc.world.camp.FacilitySettlement.Journal;
import dev.g2xmc.world.camp.FacilitySettlement.Outcome;
import dev.g2xmc.world.camp.FacilitySettlement.Record;
import dev.g2xmc.world.camp.FacilitySettlement.Settled;

/**
 * The settlement protocol: a crash between the two halves must be recoverable, and
 * recovery must never charge twice.
 *
 * <p>Also covers the three API shapes PR #32 required: a retry reuses the
 * settlement id and does not charge twice, a balance has to belong to the payer the
 * quote was priced for, and recovery is declared to run before new settlements.
 */
class FacilitySettlementTest {
	private static final long STANDARD_FEE = 20;
	private static final UUID ALICE = new UUID(0, 10);
	private static final UUID BOB = new UUID(0, 11);

	private final WorldEntitlements world = new WorldEntitlements(new UUID(0, 1), Set.of());
	private final CampAuthorizations north = new CampAuthorizations(new UUID(0, 2), Set.of());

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
	 * Effects that record every application, and can be told to fail on the nth call.
	 *
	 * <p>The world claim is only added for a first-free purchase, matching the
	 * interface contract. An earlier version added it unconditionally, which hid the
	 * fact that no test covered "a paid purchase does not consume the world
	 * entitlement".
	 */
	private static final class CountingEffects implements Effects {
		private final Set<UUID> paid = new HashSet<>();
		private final Set<UUID> authorized = new HashSet<>();
		private final Set<UUID> gifted = new HashSet<>();

		int paymentCalls;
		int authorizationCalls;
		int giftCalls;
		long totalCharged;
		Set<Facility> claimedInLedger = Set.of();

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

	private Quote paidQuote(WorldEntitlements claimed, UUID payer) {
		return FacilityAuthorization.quote(claimed, north, payer, WEAPON_VAULT, STANDARD_FEE);
	}

	private static UUID id(int n) {
		return new UUID(1, n);
	}

	@Test
	void aFreeFirstPurchaseIsChargedNothingAndGrantsTheGift() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		Outcome outcome = FacilitySettlement.settle(id(1), firstFreeQuote(STANDARD_FEE),
				world, north, STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects);

		Settled settled = assertInstanceOf(Settled.class, outcome);
		assertEquals(FeeKind.FIRST_FREE, settled.record().kind());
		assertEquals(0L, settled.record().fee());
		assertTrue(settled.record().giftDue());
		assertTrue(settled.record().complete());
		assertEquals(Set.of(WEAPON_VAULT), settled.resultingWorld().claimed(),
				"the caller must be told what to commit, without re-reading the ledger");
		assertEquals(0L, effects.totalCharged, "a first-free purchase takes no money");
		assertEquals(1, effects.giftCalls);
	}

	@Test
	void aPaidPurchaseIsChargedAndLeavesTheWorldEntitlementAlone() {
		WorldEntitlements alreadyClaimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote paid = paidQuote(alreadyClaimed, ALICE);
		assertEquals(FeeKind.STANDARD, paid.kind());

		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		Outcome outcome = FacilitySettlement.settle(id(2), paid, alreadyClaimed, north, STANDARD_FEE,
				new Balance(ALICE, 100), true, journal, effects);

		Settled settled = assertInstanceOf(Settled.class, outcome);
		assertEquals(STANDARD_FEE, settled.record().fee());
		assertFalse(settled.record().giftDue(), "a paid purchase never grants the workstation gift");
		assertEquals(STANDARD_FEE, effects.totalCharged);
		assertEquals(0, effects.giftCalls);
		assertEquals(Set.of(WEAPON_VAULT), settled.resultingWorld().claimed(),
				"a paid purchase must not add anything to the world entitlement");
		assertEquals(Set.of(), effects.claimedInLedger,
				"and the effect must not claim it either: the double starts empty, so a "
						+ "paid purchase has to leave it empty");
	}

	@Test
	void aRefusedQuoteWritesNothing() {
		WorldEntitlements claimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote paid = paidQuote(claimed, ALICE);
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

	// --- PR #32 required fix 1: a retry must not charge again ---------------

	@Test
	void settlingTheSameIdTwiceChargesOnce() {
		WorldEntitlements claimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote paid = paidQuote(claimed, ALICE);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		UUID settlementId = id(10);

		Outcome first = FacilitySettlement.settle(settlementId, paid, claimed, north, STANDARD_FEE,
				new Balance(ALICE, 100), false, journal, effects);
		Outcome second = FacilitySettlement.settle(settlementId, paid, claimed, north, STANDARD_FEE,
				new Balance(ALICE, 100), false, journal, effects);

		assertInstanceOf(Settled.class, first);
		assertInstanceOf(Duplicate.class, second,
				"the same id is the same purchase; a double click must not be two settlements");
		assertEquals(1, effects.paymentCalls);
		assertEquals(STANDARD_FEE, effects.totalCharged, "the player pays once, not twice");
		assertEquals(1, journal.size(), "and the journal keeps one record, not two");
	}

	// --- PR #32 required fix 2: the balance must belong to the payer --------

	@Test
	void aBalanceFromSomeoneElseIsRejected() {
		WorldEntitlements claimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote aliceQuote = paidQuote(claimed, ALICE);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		assertThrows(IllegalArgumentException.class, () -> FacilitySettlement.settle(
				id(11), aliceQuote, claimed, north, STANDARD_FEE,
				new Balance(BOB, 1_000_000L), false, journal, effects),
				"a quote priced for Alice must not be approved against Bob's money");
		assertEquals(0, journal.size());
		assertEquals(0, effects.paymentCalls);
	}

	// --- PR #32 required fix 3: recovery has a declared ordering ------------

	@Test
	void recoveryIsDeclaredAsAPreconditionGate() {
		assertFalse(FacilitySettlement.recovered(false),
				"a world that has not recovered must not accept settlements");
		assertTrue(FacilitySettlement.recovered(true));
	}

	// --- interruption and recovery ------------------------------------------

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
		assertEquals(1, FacilitySettlement.recover(journal, effects));
		assertEquals(0, journal.unfinished().size());
		assertEquals(0L, effects.totalCharged);
		assertEquals(1, effects.giftCalls);
	}

	@Test
	void anInterruptionAfterPaymentDoesNotChargeTwiceOnRecovery() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failAuthorization = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(21), firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));
		assertEquals(0L, effects.totalCharged, "a free purchase charges nothing even mid-flight");

		effects.failAuthorization = false;
		FacilitySettlement.recover(journal, effects);
		assertEquals(1, effects.paymentCalls, "the payment must not be applied a second time");
		assertEquals(1, effects.authorizationCalls);
	}

	@Test
	void aPaidPurchaseInterruptedAfterTheChargeDoesNotChargeAgain() {
		WorldEntitlements claimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote paid = paidQuote(claimed, ALICE);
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
		assertEquals(0, FacilitySettlement.recover(journal, effects));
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
