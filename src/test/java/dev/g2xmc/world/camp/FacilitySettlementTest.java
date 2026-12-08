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
import dev.g2xmc.world.camp.FacilitySettlement.Effects;
import dev.g2xmc.world.camp.FacilitySettlement.Journal;
import dev.g2xmc.world.camp.FacilitySettlement.Outcome;
import dev.g2xmc.world.camp.FacilitySettlement.Record;
import dev.g2xmc.world.camp.FacilitySettlement.Settled;

/**
 * The settlement protocol: a crash between the two halves must be recoverable,
 * and recovery must never charge twice.
 *
 * <p>This is the property PR #30's review insisted on. The balance and the camp
 * ledger persist separately, so "call both in one method" is not a transaction —
 * these tests simulate dying after each individual effect and check that recovery
 * finishes the job exactly once.
 */
class FacilitySettlementTest {
	private static final long STANDARD_FEE = 20;
	private static final UUID ALICE = new UUID(0, 10);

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

	/** Effects that record every application, and can be told to fail on the nth call. */
	private static final class CountingEffects implements Effects {
		private final Set<UUID> paid = new HashSet<>();
		private final Set<UUID> authorized = new HashSet<>();
		private final Set<UUID> gifted = new HashSet<>();

		int paymentCalls;
		int authorizationCalls;
		int giftCalls;
		long totalCharged;
		Set<Facility> claimedInLedger = Set.of();

		/** When set, the corresponding effect throws instead of applying. */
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
			Set<Facility> next = new HashSet<>(claimedInLedger);
			next.add(record.facility());
			claimedInLedger = Set.copyOf(next);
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

	@Test
	void aFreeFirstPurchaseIsChargedNothingAndGrantsTheGift() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		Outcome outcome = FacilitySettlement.settle(firstFreeQuote(STANDARD_FEE),
				world, north, STANDARD_FEE, 0, true, journal, effects);

		Record settled = assertInstanceOf(Settled.class, outcome).record();
		assertEquals(FeeKind.FIRST_FREE, settled.kind());
		assertEquals(0L, settled.fee());
		assertTrue(settled.giftDue());
		assertTrue(settled.complete());
		assertEquals(0L, effects.totalCharged, "a first-free purchase takes no money");
		assertEquals(1, effects.giftCalls);
		assertEquals(Set.of(WEAPON_VAULT), effects.claimedInLedger);
	}

	@Test
	void aPaidPurchaseIsChargedAndNeverGrantsAGift() {
		WorldEntitlements alreadyClaimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote paid = FacilityAuthorization.quote(alreadyClaimed, north, ALICE, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(FeeKind.STANDARD, paid.kind());

		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		Outcome outcome = FacilitySettlement.settle(paid, alreadyClaimed, north, STANDARD_FEE, 100,
				true, journal, effects);

		Record settled = assertInstanceOf(Settled.class, outcome).record();
		assertEquals(STANDARD_FEE, settled.fee());
		assertFalse(settled.giftDue(), "a paid purchase never grants the workstation gift");
		assertEquals(STANDARD_FEE, effects.totalCharged);
		assertEquals(0, effects.giftCalls);
	}

	@Test
	void aRefusedQuoteWritesNothing() {
		// Ask for a standard purchase with too little money.
		WorldEntitlements claimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote paid = FacilityAuthorization.quote(claimed, north, ALICE, WEAPON_VAULT, STANDARD_FEE);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();

		Outcome outcome = FacilitySettlement.settle(paid, claimed, north, STANDARD_FEE, 5,
				false, journal, effects);

		assertEquals(Refusal.INSUFFICIENT_BALANCE, assertInstanceOf(
				FacilitySettlement.Refused.class, outcome).reason());
		assertEquals(0, journal.size(), "a refusal must not leave an intent behind");
		assertEquals(0, effects.paymentCalls);
		assertEquals(0, effects.authorizationCalls);
	}

	@Test
	void anInterruptionAfterTheIntentButBeforeAnyEffectIsFinishedByRecovery() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failPayment = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE, 0, true, journal, effects));

		assertEquals(1, journal.unfinished().size(),
				"the intent must survive the crash, or there is nothing to recover");

		// Restart: the effects are fine now.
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
		// Payment lands, then the crash happens on the next effect.
		effects.failAuthorization = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE, 0, true, journal, effects));
		assertEquals(0L, effects.totalCharged, "a free purchase charges nothing even mid-flight");

		effects.failAuthorization = false;
		FacilitySettlement.recover(journal, effects);
		assertEquals(1, effects.paymentCalls, "the payment must not be applied a second time");
		assertEquals(1, effects.authorizationCalls);
	}

	@Test
	void aPaidPurchaseInterruptedAfterTheChargeDoesNotChargeAgain() {
		WorldEntitlements claimed = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote paid = FacilityAuthorization.quote(claimed, north, ALICE, WEAPON_VAULT, STANDARD_FEE);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failAuthorization = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				paid, claimed, north, STANDARD_FEE, 100, false, journal, effects));
		assertEquals(STANDARD_FEE, effects.totalCharged, "the charge really landed before the crash");

		effects.failAuthorization = false;
		FacilitySettlement.recover(journal, effects);

		assertEquals(1, effects.paymentCalls, "recovery must not debit the player again");
		assertEquals(STANDARD_FEE, effects.totalCharged,
				"the player paid once, not twice, for one authorization");
		assertEquals(Set.of(WEAPON_VAULT), effects.claimedInLedger);
	}

	@Test
	void anInterruptionBeforeTheGiftDropsExactlyOne() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = new CountingEffects();
		effects.failGift = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE, 0, true, journal, effects));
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
		FacilitySettlement.settle(firstFreeQuote(STANDARD_FEE), world, north, STANDARD_FEE, 0,
				true, journal, effects);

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
}
