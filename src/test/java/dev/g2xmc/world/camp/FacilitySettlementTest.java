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
import java.util.LinkedHashMap;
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
 * <p><b>One store.</b> {@link LedgerStore} is what the {@code Ledger} port reads and
 * what the {@code Effects} double writes into. No test mirrors an effect into the
 * ledger by hand, so an authorization that never reached the ledger admission reads
 * makes the tests fail — which is exactly the PR #32 round-3 concern.
 */
class FacilitySettlementTest {
	private static final long STANDARD_FEE = 20;
	private static final UUID ALICE = new UUID(0, 10);
	private static final UUID BOB = new UUID(0, 11);
	private static final UUID WORLD_ID = new UUID(0, 1);
	private static final UUID NORTH_ID = new UUID(0, 2);
	private static final UUID SOUTH_ID = new UUID(0, 3);

	private final LedgerStore store = new LedgerStore();
	private final Ledger ledger = store.reader();

	/** The one in-memory ledger: read by admission, written by the effects. */
	private static final class LedgerStore {
		private WorldEntitlements world = new WorldEntitlements(WORLD_ID, Set.of());
		private final Map<UUID, Set<Facility>> camps = new HashMap<>();

		Ledger reader() {
			return new Ledger() {
				@Override
				public WorldEntitlements world() {
					return world;
				}

				@Override
				public CampAuthorizations camp(UUID campId) {
					return new CampAuthorizations(campId, camps.getOrDefault(campId, Set.of()));
				}
			};
		}

		/** What the settlement service does when it commits an authorization. */
		void commit(UUID campId, Facility facility, FeeKind kind) {
			Set<Facility> camp = new HashSet<>(camps.getOrDefault(campId, Set.of()));
			camp.add(facility);
			camps.put(campId, Set.copyOf(camp));
			if (kind == FeeKind.FIRST_FREE) {
				Set<Facility> claimed = new HashSet<>(world.claimed());
				claimed.add(facility);
				world = new WorldEntitlements(world.worldId(), claimed);
			}
		}

		Set<Facility> claimed() {
			return world.claimed();
		}

		Set<Facility> authorized(UUID campId) {
			return camps.getOrDefault(campId, Set.of());
		}

		/**
		 * Marks a facility as already claimed in the world ledger, without authorizing
		 * it for any camp. Used to price a different facility as a paid purchase.
		 */
		void seedClaim(Facility facility) {
			Set<Facility> claimed = new HashSet<>(world.claimed());
			claimed.add(facility);
			world = new WorldEntitlements(world.worldId(), claimed);
		}
	}

	/**
	 * Journal with the durability a real store would have, and a stable iteration
	 * order so a test can prove the pass continued past a failure.
	 */
	private static final class MemoryJournal implements Journal {
		private final Map<UUID, Record> records = new LinkedHashMap<>();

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

	/** The commit hook the effects use, so an anonymous subclass can still count calls. */
	private interface LedgerAction {
		void commit(UUID campId, Facility facility, FeeKind kind);
	}

	/**
	 * Effects that record every application and write the authorization into the
	 * <b>same</b> store the ledger reads.
	 */
	private static class CountingEffects implements Effects {
		private final LedgerAction action;
		private final Set<UUID> paid = new HashSet<>();
		private final Set<UUID> authorized = new HashSet<>();
		private final Set<UUID> gifted = new HashSet<>();

		int paymentCalls;
		int authorizationCalls;
		int giftCalls;
		long totalCharged;

		boolean failPayment;
		boolean failAuthorization;
		boolean failGift;
		boolean unavailableGift;

		CountingEffects(LedgerAction action) {
			this.action = action;
		}

		@Override
		public boolean paymentApplied(Record record) {
			return paid.contains(record.settlementId());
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
			action.commit(record.campId(), record.facility(), record.kind());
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

	private CountingEffects effects() {
		return new CountingEffects(store::commit);
	}

	/**
	 * Prices against the current ledger, which is what a real caller would do. A test
	 * that wants to hold a quote across a ledger change keeps the returned object.
	 */
	private Quote quote(UUID campId, UUID payer, Facility facility) {
		return FacilityAuthorization.quote(store.world, new CampAuthorizations(campId, Set.of()),
				payer, facility, STANDARD_FEE);
	}

	private static UUID id(int n) {
		return new UUID(1, n);
	}

	// --- basics ------------------------------------------------------------

	@Test
	void aFreeFirstPurchaseIsChargedNothingAndGrantsTheGift() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = effects();

		Outcome outcome = FacilitySettlement.settle(id(1), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger,
				STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects);

		Record record = assertInstanceOf(Settled.class, outcome).record();
		assertEquals(FeeKind.FIRST_FREE, record.kind());
		assertEquals(0L, record.fee());
		assertTrue(record.giftDue());
		assertTrue(record.complete());
		assertEquals(Set.of(WEAPON_VAULT), store.claimed(),
				"the effect must have written the world claim into the ledger admission reads");
		assertEquals(0L, effects.totalCharged, "a first-free purchase takes no money");
		assertEquals(1, effects.giftCalls);
	}

	@Test
	void aPaidPurchaseIsChargedAndLeavesTheWorldEntitlementAlone() {
		store.seedClaim(WEAPON_VAULT); // this facility's first-free is already spent
		CountingEffects effects = effects();
		MemoryJournal journal = new MemoryJournal();

		Outcome outcome = FacilitySettlement.settle(id(2), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger,
				STANDARD_FEE, new Balance(ALICE, 100), true, journal, effects);

		Record record = assertInstanceOf(Settled.class, outcome).record();
		assertEquals(FeeKind.STANDARD, record.kind());
		assertEquals(STANDARD_FEE, record.fee());
		assertFalse(record.giftDue(), "a paid purchase never grants the workstation gift");
		assertEquals(STANDARD_FEE, effects.totalCharged);
		assertEquals(0, effects.giftCalls);
		assertEquals(Set.of(WEAPON_VAULT), store.claimed(),
				"the seed is the only world claim; the paid purchase added none");
	}

	@Test
	void aRefusedQuoteWritesNothing() {
		store.seedClaim(WEAPON_VAULT);
		Quote paid = quote(NORTH_ID, ALICE, WEAPON_VAULT);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = effects();

		Outcome outcome = FacilitySettlement.settle(id(3), paid, ledger, STANDARD_FEE,
				new Balance(ALICE, 5), false, journal, effects);

		assertEquals(Refusal.INSUFFICIENT_BALANCE,
				assertInstanceOf(FacilitySettlement.Refused.class, outcome).reason());
		assertEquals(0, journal.size(), "a refusal must not leave an intent behind");
		assertEquals(0, effects.paymentCalls);
		assertEquals(0, effects.authorizationCalls);
	}

	// --- PR #32 r3: the admission boundary reads the authority -----------------

	/**
	 * One quote carried the whole way, with no manual ledger bookkeeping.
	 *
	 * <p>B prices while the world entitlement is unclaimed. A records its intent, then
	 * its authorization fails, so B is <b>Pending</b>. Recovery completes A, which
	 * writes the claim into the <em>same</em> store admission reads. B retries with the
	 * <b>same</b> quote: STALE_QUOTE, no charge, no second gift. Only a fresh quote lets
	 * B buy — once, as a paid purchase.
	 *
	 * <p>The earlier version asserted these as separate scenes and mirrored A's claim by
	 * hand, so an authorization effect that never reached the ledger would still have
	 * passed (PR #32 review).
	 */
	@Test
	void theSameFreeQuoteGoesPendingThenStaleThenBuysPaidOnce() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = effects();
		Quote bobsQuote = quote(SOUTH_ID, BOB, WEAPON_VAULT);
		assertEquals(FeeKind.FIRST_FREE, bobsQuote.kind());

		// A records its intent; the authorization step fails.
		effects.failAuthorization = true;
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(70), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));

		// B, holding its own quote, is blocked while A is in flight.
		Outcome blocked = FacilitySettlement.settle(id(71), bobsQuote, ledger, STANDARD_FEE,
				new Balance(BOB, 100), true, journal, effects);
		assertEquals(id(70), assertInstanceOf(Pending.class, blocked, "A is still in flight")
				.blockingSettlement());

		// Recovery completes A; the claim lands in the store admission reads.
		effects.failAuthorization = false;
		Recovery recovery = FacilitySettlement.recover(journal, effects);
		assertEquals(Set.of(id(70)), recovery.completed());
		assertEquals(Set.of(WEAPON_VAULT), store.claimed(),
				"the recovered authorization must be visible to admission, not only to the effects");
		int giftsAfterA = effects.giftCalls;
		assertEquals(1, giftsAfterA);

		// B retries with the very same quote. It must now be stale.
		Outcome stale = FacilitySettlement.settle(id(71), bobsQuote, ledger, STANDARD_FEE,
				new Balance(BOB, 100), true, journal, effects);
		assertEquals(Refusal.STALE_QUOTE,
				assertInstanceOf(FacilitySettlement.Refused.class, stale).reason(),
				"a free quote priced before the claim must not be honoured afterwards");
		assertEquals(0L, effects.totalCharged, "a stale quote charges nothing");
		assertEquals(giftsAfterA, effects.giftCalls, "and drops no second gift");
		assertEquals(1, journal.size(), "the stale request wrote no intent of its own");

		// A fresh quote is paid, charges once, grants nothing.
		Outcome fresh = FacilitySettlement.settle(id(72), quote(SOUTH_ID, BOB, WEAPON_VAULT), ledger,
				STANDARD_FEE, new Balance(BOB, 100), true, journal, effects);
		Record bought = assertInstanceOf(Settled.class, fresh).record();
		assertEquals(FeeKind.STANDARD, bought.kind());
		assertEquals(STANDARD_FEE, bought.fee());
		assertFalse(bought.giftDue());
		assertEquals(STANDARD_FEE, effects.totalCharged, "exactly one charge for B");
		assertEquals(1, effects.giftCalls, "and still exactly one gift in the world");
	}

	/**
	 * The paid-purchase reservation: the same camp, the same facility, two ids.
	 *
	 * <p>This is the branch the reviews asked for three times. A paid purchase does not
	 * hold the world entitlement key, so the only thing stopping a second paid buy at
	 * the same camp while the first is in flight is the camp comparison itself. Without
	 * it the second request plans against a ledger that does not yet contain the first
	 * authorization and charges again — the double charge this protocol exists to
	 * prevent.
	 *
	 * <p>Both quotes are paid: {@code WEAPON_VAULT} is seeded as already claimed, so no
	 * free-purchase path can mask the camp branch.
	 */
	@Test
	void anUnfinishedPaidIntentBlocksASecondPaidPurchaseAtTheSameCamp() {
		store.seedClaim(WEAPON_VAULT); // forces both purchases into the paid tier
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = effects();
		Quote first = quote(NORTH_ID, ALICE, WEAPON_VAULT);
		Quote second = quote(NORTH_ID, ALICE, WEAPON_VAULT);
		assertEquals(FeeKind.STANDARD, first.kind());
		assertEquals(FeeKind.STANDARD, second.kind());

		// The first paid purchase records its intent, charges, then fails at authorization.
		effects.failAuthorization = true;
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(90), first, ledger, STANDARD_FEE, new Balance(ALICE, 100), false, journal, effects));
		assertEquals(1, journal.unfinished().size());
		long chargedAfterFirst = effects.totalCharged;
		assertEquals(STANDARD_FEE, chargedAfterFirst, "the first charge really landed");

		// A second, different id at the same camp and facility must wait.
		effects.failAuthorization = false;
		Outcome blocked = FacilitySettlement.settle(
				id(91), second, ledger, STANDARD_FEE, new Balance(ALICE, 100), false, journal, effects);

		Pending pending = assertInstanceOf(Pending.class, blocked,
				"a second paid purchase must not plan while the first is unfinished");
		assertEquals(id(90), pending.blockingSettlement());
		assertEquals("camp:" + NORTH_ID + "/" + WEAPON_VAULT, pending.key(),
				"a paid purchase reserves its camp, not the world");
		assertEquals(1, journal.size(), "the blocked request wrote no intent");
		assertEquals(chargedAfterFirst, effects.totalCharged, "and charged nothing");
	}

	@Test
	void anUnfinishedFreeIntentBlocksAnotherCampsFreeRequestForTheSameFacility() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = effects();
		effects.failAuthorization = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(30), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));
		assertEquals(1, journal.unfinished().size());

		effects.failAuthorization = false;
		Outcome blocked = FacilitySettlement.settle(id(31), quote(SOUTH_ID, BOB, WEAPON_VAULT), ledger,
				STANDARD_FEE, new Balance(BOB, 0), true, journal, effects);

		Pending pending = assertInstanceOf(Pending.class, blocked);
		assertEquals(1, journal.size(), "the blocked request must not add an intent of its own");
		assertEquals(id(30), pending.blockingSettlement());
	}

	@Test
	void aStuckKeyDoesNotBlockADifferentFacility() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = effects();
		effects.failAuthorization = true;
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(32), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));

		effects.failAuthorization = false;
		Outcome outcome = FacilitySettlement.settle(id(33), quote(NORTH_ID, ALICE, AMMO_RECYCLING_STATION),
				ledger, STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects);

		assertInstanceOf(Settled.class, outcome, "one stuck entry must not hold up unrelated ones");
	}

	// --- PR #32: retry, balance owner --------------------------------------

	@Test
	void retryingACompletedIdChargesOnce() {
		store.seedClaim(WEAPON_VAULT);
		Quote paid = quote(NORTH_ID, ALICE, WEAPON_VAULT);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = effects();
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
		store.seedClaim(WEAPON_VAULT);
		Quote aliceQuote = quote(NORTH_ID, ALICE, WEAPON_VAULT);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = effects();

		assertThrows(IllegalArgumentException.class, () -> FacilitySettlement.settle(
				id(11), aliceQuote, ledger, STANDARD_FEE, new Balance(BOB, 1_000_000L),
				false, journal, effects),
				"a quote priced for Alice must not be approved against Bob's money");
		assertEquals(0, journal.size());
		assertEquals(0, effects.paymentCalls);
	}

	// --- PR #32 r2: resume, mismatch ------------------------------------------

	@Test
	void retryingAnUnfinishedIdResumesInsteadOfAnsweringDuplicate() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = effects();
		effects.failGift = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(40), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));
		assertEquals(0, effects.giftCalls);
		assertEquals(1, journal.unfinished().size());

		effects.failGift = false;
		Outcome retried = FacilitySettlement.settle(id(40), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger,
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
		CountingEffects effects = effects();
		UUID settlementId = id(41);

		assertInstanceOf(Settled.class, FacilitySettlement.settle(settlementId,
				quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));

		Outcome reused = FacilitySettlement.settle(settlementId,
				quote(NORTH_ID, ALICE, AMMO_RECYCLING_STATION), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects);

		Mismatched mismatched = assertInstanceOf(Mismatched.class, reused,
				"a mismatched request must not be told its own purchase succeeded");
		assertEquals(settlementId, mismatched.settlementId());
	}

	// --- PR #32 r2: effects are the only writer -------------------------------

	@Test
	void settlingTwoFacilitiesKeepsTheEarlierAuthorization() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = effects();

		assertInstanceOf(Settled.class, FacilitySettlement.settle(id(50), quote(NORTH_ID, ALICE, WEAPON_VAULT),
				ledger, STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects));

		// No manual mirroring: the first purchase's effects wrote the store, so the
		// second quote is priced against what they left behind.
		assertEquals(Set.of(WEAPON_VAULT), store.authorized(NORTH_ID));
		assertInstanceOf(Settled.class, FacilitySettlement.settle(id(51),
				quote(NORTH_ID, ALICE, AMMO_RECYCLING_STATION), ledger,
				STANDARD_FEE, new Balance(ALICE, 0), true, journal, effects));

		assertEquals(Set.of(WEAPON_VAULT, AMMO_RECYCLING_STATION), store.authorized(NORTH_ID),
				"buying a second facility must not drop the first authorization");
		assertEquals(Set.of(WEAPON_VAULT, AMMO_RECYCLING_STATION), store.claimed());
	}

	@Test
	void recoveryNeedsNoFollowUpWriteFromTheCaller() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects crashing = effects();
		crashing.failGift = true;
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(60), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, crashing));

		CountingEffects recovered = effects();
		FacilitySettlement.recover(journal, recovered);

		// The effects applied everything and wrote the store; Settled has no snapshot
		// fields, so there is nothing for a caller to write a second time.
		assertEquals(Set.of(WEAPON_VAULT), store.claimed());
		assertEquals(Set.of(WEAPON_VAULT), store.authorized(NORTH_ID));
		assertEquals(1, recovered.giftCalls);
		assertTrue(journal.unfinished().isEmpty());
	}

	// --- recovery: two unfinished records, one of each outcome --------------

	/**
	 * Two records still unfinished when recovery runs, one completing and one not, in
	 * the same pass — and the failing record is ordered <b>first</b>, so the pass has to
	 * continue after an exception to reach the one that succeeds.
	 */
	@Test
	void recoveryCompletesOneUnfinishedRecordWhileAnotherStaysBlocked() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects setup = effects();
		setup.failGift = true;

		// Insertion order matters: the failing record must come first.
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(80), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, setup));
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(81), quote(NORTH_ID, ALICE, AMMO_RECYCLING_STATION), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, setup));
		assertEquals(2, journal.unfinished().size(), "both must be unfinished before recovery runs");
		assertEquals(id(80), journal.unfinished().get(0).settlementId(), "the failing one comes first");

		CountingEffects recoveryEffects = new CountingEffects(store::commit) {
			@Override
			public void applyGift(Record record) {
				if (record.settlementId().equals(id(80))) {
					throw new Effects.Unavailable("chunk still unloaded");
				}
				super.applyGift(record);
			}
		};
		Recovery recovery = FacilitySettlement.recover(journal, recoveryEffects);

		assertTrue(recovery.failed().containsKey(id(80)), "the first, unavailable record is reported");
		assertTrue(recovery.completed().contains(id(81)),
				"and the pass continued past it to complete the second");
		assertEquals(Set.of(id(80)), recovery.retryable(),
				"an Unavailable effect is a retry, not a permanent failure");
		assertEquals(Set.of(), recovery.permanent());
		assertEquals(1, journal.unfinished().size(), "the blocked record stays in the journal");
	}

	@Test
	void recoverySeparatesPermanentFailuresFromRetryableOnes() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects crashing = effects();
		crashing.failGift = true;
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(82), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, crashing));

		CountingEffects broken = effects();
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
		CountingEffects effects = effects();
		effects.failAuthorization = true;
		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(83), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
				new Balance(ALICE, 0), true, journal, effects));

		CountingEffects alwaysBroken = effects();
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
		CountingEffects effects = effects();
		effects.failPayment = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(20), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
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
		store.seedClaim(WEAPON_VAULT);
		Quote paid = quote(NORTH_ID, ALICE, WEAPON_VAULT);
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = effects();
		effects.failAuthorization = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(22), paid, ledger, STANDARD_FEE, new Balance(ALICE, 100), false, journal, effects));
		assertEquals(STANDARD_FEE, effects.totalCharged, "the charge really landed before the crash");

		effects.failAuthorization = false;
		FacilitySettlement.recover(journal, effects);

		assertEquals(1, effects.paymentCalls, "recovery must not debit the player again");
		assertEquals(STANDARD_FEE, effects.totalCharged,
				"the player paid once, not twice, for one authorization");
		assertEquals(Set.of(WEAPON_VAULT), store.claimed(),
				"and a paid recovery must still not claim the world entitlement");
	}

	@Test
	void anInterruptionBeforeTheGiftDropsExactlyOne() {
		MemoryJournal journal = new MemoryJournal();
		CountingEffects effects = effects();
		effects.failGift = true;

		assertThrows(IllegalStateException.class, () -> FacilitySettlement.settle(
				id(23), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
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
		CountingEffects effects = effects();
		FacilitySettlement.settle(id(24), quote(NORTH_ID, ALICE, WEAPON_VAULT), ledger, STANDARD_FEE,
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
				() -> new Record(UUID.randomUUID(), WORLD_ID, NORTH_ID, ALICE,
						WEAPON_VAULT, FeeKind.STANDARD, STANDARD_FEE, true, false),
				"the record refuses an impossible combination rather than trusting the caller");
		assertThrows(IllegalArgumentException.class,
				() -> new Record(UUID.randomUUID(), WORLD_ID, NORTH_ID, ALICE,
						WEAPON_VAULT, FeeKind.FIRST_FREE, -1, false, false));
	}

	@Test
	void aBalanceCannotBeNegative() {
		assertThrows(IllegalArgumentException.class, () -> new Balance(ALICE, -1));
	}
}
