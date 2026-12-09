package dev.g2xmc.world.camp;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import dev.g2xmc.world.camp.FacilityAuthorization.CampAuthorizations;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityAuthorization.FeeKind;
import dev.g2xmc.world.camp.FacilityAuthorization.Plan;
import dev.g2xmc.world.camp.FacilityAuthorization.Quote;
import dev.g2xmc.world.camp.FacilityAuthorization.Refusal;
import dev.g2xmc.world.camp.FacilityAuthorization.Result;
import dev.g2xmc.world.camp.FacilityAuthorization.WorldEntitlements;

/**
 * Applies an authorization purchase so that a crash cannot leave the two halves
 * disagreeing.
 *
 * <h2>Why this class exists (PR #30 review, P1)</h2>
 * The balance lives on the player profile and the camp ledger lives in world
 * storage. Those persist <em>separately</em>, so running both in one server call
 * does not make them one commit: an interruption between them leaves either a
 * charge with no authorization or an authorization with no charge. Calling the two
 * in sequence is not a transaction.
 *
 * <h2>The admission boundary owns the ledger (PR #32 review, round 3, P1)</h2>
 * Earlier versions planned against snapshots supplied by the caller, which left a
 * hole the reservation could not close: while camp A's free intent was unfinished it
 * blocked B, but once A completed, B's <em>old</em> quote was re-planned against B's
 * equally old snapshot and judged free again. The reservation only ever covered "an
 * intent is in flight"; nothing covered "this quote was priced against a ledger that
 * has since moved".
 *
 * <p>{@link #settle} now reads the authoritative ledger from a {@link Ledger} port at
 * admission time and plans against <em>that</em>. A quote whose kind or fee no longer
 * matches a fresh quote is {@link Refusal#STALE_QUOTE} and has to be re-issued — a
 * free quote never silently becomes paid, and a stale free quote never rides in on a
 * snapshot the caller has been holding.
 *
 * <h2>Retries (PR #32 review, round 2, fix 2)</h2>
 * The same {@code settlementId} now distinguishes three cases:
 * <ul>
 *   <li>completed → {@link Settled} with the original receipt, nothing re-applied;</li>
 *   <li>unfinished → the missing effects are applied, so "the response was lost
 *       after the charge" is a retry rather than a second purchase;</li>
 *   <li>a different payer or facility → {@link Mismatched}, which carries no part of
 *       the old record.</li>
 * </ul>
 *
 * <h2>What this class does not do</h2>
 * It does not decide <em>where</em> the journal or the ledger is stored, nor drop the
 * gift item — those are ports. It also does not reserve the payer's <em>money</em>:
 * two camps are two ledger keys but one wallet, so a paid intent for the same payer
 * and currency still has to be serialised or reserved at the payment boundary. That
 * belongs to the authoritative payment adapter and is tracked in issue #31.
 */
public final class FacilitySettlement {
	private FacilitySettlement() {
	}

	/**
	 * A purchase that has been decided and is being applied.
	 *
	 * <p>{@code giftDue} means "a gift is owed", not "a gift was dropped"; the drop
	 * has its own idempotence key, so a record can be due-for-gift and still
	 * mid-flight.
	 */
	public record Record(UUID settlementId, UUID worldId, UUID campId, UUID payer,
			Facility facility, FeeKind kind, long fee, boolean giftDue, boolean complete) {
		public Record {
			Objects.requireNonNull(settlementId, "settlementId");
			Objects.requireNonNull(worldId, "worldId");
			Objects.requireNonNull(campId, "campId");
			Objects.requireNonNull(payer, "payer");
			Objects.requireNonNull(facility, "facility");
			Objects.requireNonNull(kind, "kind");
			if (fee < 0) {
				throw new IllegalArgumentException("fee must be nonnegative");
			}
			// Only a free first purchase may carry a gift; a paid one never does.
			if (giftDue && kind != FeeKind.FIRST_FREE) {
				throw new IllegalArgumentException("a paid purchase never grants a gift");
			}
		}

		Record finished() {
			return new Record(settlementId, worldId, campId, payer, facility, kind, fee, giftDue, true);
		}

		/** Whether this record describes the same purchase as the given coordinates. */
		boolean samePurchase(UUID world, UUID camp, UUID who, Facility what) {
			return worldId.equals(world) && campId.equals(camp)
					&& payer.equals(who) && facility == what;
		}
	}

	/** A balance and the account it belongs to, so it cannot be handed in anonymously. */
	public record Balance(UUID owner, long amount) {
		public Balance {
			Objects.requireNonNull(owner, "owner");
			if (amount < 0) {
				throw new IllegalArgumentException("amount must be nonnegative");
			}
		}
	}

	/**
	 * The authoritative world ledger, read inside the admission boundary.
	 *
	 * <p>Deliberately a port rather than snapshots handed in by the caller: the point
	 * of the PR #32 round-3 fix is that a stale snapshot must not admit a purchase. The
	 * real implementation reads world storage; a test supplies a fake.
	 *
	 * <p><b>Must be backed by the same store {@link Effects} writes.</b> If admission
	 * reads one store and the effects write another, every guarantee here is void: a
	 * stale free quote would keep looking fresh because the claim it should have
	 * consumed never became visible. Wire both ports to one ledger, never two.
	 */
	public interface Ledger {
		WorldEntitlements world();

		CampAuthorizations camp(UUID campId);
	}

	/** Durable storage of intents. One record per settlement, keyed by its id. */
	public interface Journal {
		Optional<Record> find(UUID settlementId);

		void save(Record record);

		/**
		 * Every record that was started but not marked complete.
		 *
		 * <p>Must return a <b>snapshot</b>: {@link #recover} saves while it iterates.
		 * A live view would throw {@code ConcurrentModificationException} in the real
		 * implementation — the kind of failure that only shows up on a restart.
		 */
		List<Record> unfinished();
	}

	/**
	 * The three effects of a purchase, and <b>the only place anything is written</b>.
	 *
	 * <p>Each is applied at most once per {@code settlementId}: a second call with the
	 * same id must do nothing. Because these are the writer, a caller must never take a
	 * result snapshot and store it itself.
	 *
	 * <p><b>{@link #applyAuthorization} must write the store {@link Ledger} reads.</b>
	 * Writing anywhere else — a private cache, a second ledger, "the real save later" —
	 * makes the admission checks meaningless: the next purchase re-plans against a
	 * ledger that still looks unconsumed.
	 */
	public interface Effects {
		/**
		 * True when this settlement's payment is <b>durably</b> applied.
		 *
		 * <p>Takes the whole record, not just the id, because "was this charged?" is not
		 * answerable from an id alone: a free purchase never charges anything, and the
		 * authority for a paid one is the player save (balance and charge ledger in one
		 * commit), not the world receipt. An implementation that cannot tell yet must
		 * throw {@link Unavailable} rather than guess (PR #31 review).
		 */
		boolean paymentApplied(Record record);

		/** Debits the payer. Called only when {@link #paymentApplied} is false. */
		void applyPayment(Record record);

		/** True when this settlement's authorization already reached the camp ledger. */
		boolean authorizationApplied(UUID settlementId);

		/**
		 * Writes the camp authorization and, for a first-free purchase only, the world
		 * claim. A paid purchase must leave the world entitlement untouched, and an
		 * authorization for one facility must not disturb another.
		 */
		void applyAuthorization(Record record);

		/** True when this settlement's gift has already been dropped. */
		boolean giftApplied(UUID settlementId);

		/** Drops the promised workstation item. Only called when {@link #giftApplied} is false. */
		void applyGift(Record record);

		/**
		 * The effect cannot run <em>yet</em> — the chunk is unloaded, the payer is
		 * offline, a lock is held. Recovery reports these as retryable instead of
		 * permanent, so a transient blockage is not mistaken for a broken record.
		 */
		class Unavailable extends RuntimeException {
			private static final long serialVersionUID = 1L;

			public Unavailable(String message) {
				super(message);
			}

			public Unavailable(String message, Throwable cause) {
				super(message, cause);
			}
		}
	}

	/** What the caller is told after a settlement attempt. */
	public sealed interface Outcome permits Settled, Refused, Pending, Mismatched {
	}

	/**
	 * The purchase is settled. This is a <b>receipt</b>, not a snapshot to commit.
	 *
	 * <p>Earlier versions returned the resulting world and camp snapshots, which gave
	 * the caller a second way to write state the effects had already persisted; a
	 * caller re-storing a stale snapshot could undo a later purchase. The effects own
	 * the write, so this says only what happened.
	 */
	public record Settled(Record record) implements Outcome {
		public Settled {
			Objects.requireNonNull(record, "record");
		}
	}

	public record Refused(Refusal reason) implements Outcome {
		public Refused {
			Objects.requireNonNull(reason, "reason");
		}
	}

	/**
	 * This purchase cannot be decided yet: an intent for the same key is unfinished.
	 *
	 * <p>Deliberately distinct from {@link Refused} — a refusal is a decision, this is
	 * "recovery has not finished this key yet". The key is reported so a caller can
	 * log or retry precisely. Other keys keep working meanwhile.
	 */
	public record Pending(String key, UUID blockingSettlement) implements Outcome {
		public Pending {
			Objects.requireNonNull(key, "key");
			Objects.requireNonNull(blockingSettlement, "blockingSettlement");
		}
	}

	/**
	 * This settlement id is already used for a <em>different</em> purchase.
	 *
	 * <p>Carries no part of the old record. Returning it would contradict the point of
	 * the answer: a caller must not be able to read someone else's receipt out of an id
	 * collision, nor mistake it for its own success.
	 */
	public record Mismatched(UUID settlementId) implements Outcome {
		public Mismatched {
			Objects.requireNonNull(settlementId, "settlementId");
		}
	}

	/**
	 * Revalidates and applies one purchase against the <b>authoritative</b> ledger.
	 *
	 * <p>Every check happens before anything is written, in this order:
	 * <ol>
	 *   <li>the id: unfinished → resumed, completed → its receipt, different purchase
	 *       → {@link Mismatched};</li>
	 *   <li>the balance must belong to {@code quoted.payer()};</li>
	 *   <li>the reservation: an unfinished intent on the same key → {@link Pending};</li>
	 *   <li>the quote is re-priced from {@link Ledger}, not from whatever the caller
	 *       was holding; a kind or fee that moved is {@link Refusal#STALE_QUOTE}.</li>
	 * </ol>
	 *
	 * @param settlementId the caller's id for this purchase attempt; a retry of the
	 *        same attempt must reuse it
	 * @param ledger the authority to plan against, read here and not by the caller
	 * @param balance the payer's balance, tagged with its owner
	 * @throws IllegalArgumentException when {@code balance} belongs to someone other
	 *         than {@code quoted.payer()}
	 */
	public static Outcome settle(UUID settlementId, Quote quoted, Ledger ledger,
			long currentStandardFee, Balance balance,
			boolean giftDue, Journal journal, Effects effects) {
		Objects.requireNonNull(settlementId, "settlementId");
		Objects.requireNonNull(quoted, "quoted");
		Objects.requireNonNull(ledger, "ledger");
		Objects.requireNonNull(balance, "balance");
		Objects.requireNonNull(journal, "journal");
		Objects.requireNonNull(effects, "effects");

		Optional<Record> existing = journal.find(settlementId);
		if (existing.isPresent()) {
			Record prior = existing.get();
			if (!prior.samePurchase(quoted.worldId(), quoted.campId(), quoted.payer(), quoted.facility())) {
				return new Mismatched(settlementId);
			}
			if (prior.complete()) {
				return new Settled(prior);
			}
			// Unfinished: finish it. Re-applying is safe because the effects are keyed by
			// settlement id, and this is what makes "the response was lost after the
			// charge" a retry instead of a second purchase.
			apply(prior, journal, effects);
			return new Settled(prior.finished());
		}

		if (!balance.owner().equals(quoted.payer())) {
			throw new IllegalArgumentException(
					"the balance belongs to " + balance.owner() + " but the quote is for " + quoted.payer());
		}

		// Reservation: never plan against a ledger that a pending intent is about to
		// change for this key. Unrelated keys are unaffected.
		boolean freePurchase = quoted.kind() == FeeKind.FIRST_FREE;
		Optional<Record> blocking = firstUnfinishedFor(journal, quoted, freePurchase);
		if (blocking.isPresent()) {
			return new Pending(reservationKey(quoted, freePurchase), blocking.get().settlementId());
		}

		// The authority, read here. A snapshot the caller has been holding cannot admit
		// a purchase the current ledger would refuse.
		WorldEntitlements world = Objects.requireNonNull(ledger.world(), "ledger.world()");
		CampAuthorizations camp = Objects.requireNonNull(ledger.camp(quoted.campId()), "ledger.camp()");

		Result planned = FacilityAuthorization.plan(world, camp, quoted, currentStandardFee, balance.amount());
		if (planned instanceof Refusal refusal) {
			return new Refused(refusal);
		}
		Plan plan = (Plan) planned;

		// The kind comes from the quote, not from fee == 0: a standard price of zero is
		// still a paid purchase (it consumes nothing and must not grant a gift), and
		// inferring the kind from the amount would confuse the two.
		Record record = new Record(settlementId, quoted.worldId(), quoted.campId(),
				quoted.payer(), quoted.facility(), quoted.kind(),
				plan.fee(), giftDue && freePurchase, false);

		// Intent first: if the process dies after this line, recovery can finish it, and
		// until it is complete the reservation above keeps the same key closed.
		journal.save(record);
		apply(record, journal, effects);
		return new Settled(record.finished());
	}

	/**
	 * The unfinished intent, if any, that owns the same reservation as this quote.
	 *
	 * <p>A free purchase reserves the world width as well as the camp, because it is
	 * about to consume the once-per-world entitlement. A paid purchase reserves only
	 * its own camp, so an unrelated camp can still buy while this one is stuck.
	 */
	private static Optional<Record> firstUnfinishedFor(Journal journal, Quote quoted, boolean free) {
		for (Record record : journal.unfinished()) {
			if (!record.worldId().equals(quoted.worldId()) || record.facility() != quoted.facility()) {
				continue;
			}
			boolean sameCamp = record.campId().equals(quoted.campId());
			boolean sameWorldEntitlement = free && record.kind() == FeeKind.FIRST_FREE;
			if (sameCamp || sameWorldEntitlement) {
				return Optional.of(record);
			}
		}
		return Optional.empty();
	}

	private static String reservationKey(Quote quoted, boolean free) {
		return free
				? "world:" + quoted.worldId() + "/" + quoted.facility()
				: "camp:" + quoted.campId() + "/" + quoted.facility();
	}

	/**
	 * Finishes every interrupted settlement that can be finished, and reports the ones
	 * that cannot <em>with the reason</em>.
	 *
	 * <p>Nothing is ever released here. An intent that may already have charged stays in
	 * the journal until it can be completed: dropping it would lose the fact that a
	 * payment may have landed, which is the whole reason the journal exists.
	 *
	 * <p>One failing record does not stop the rest. {@link Effects.Unavailable} means
	 * "try again later" and lands in {@link Recovery#retryable()}; any other runtime
	 * exception is reported through {@link Recovery#permanent()} so a human looks at it
	 * instead of a retry loop spinning forever.
	 */
	public static Recovery recover(Journal journal, Effects effects) {
		Objects.requireNonNull(journal, "journal");
		Objects.requireNonNull(effects, "effects");
		Set<UUID> completed = new HashSet<>();
		Map<UUID, Failure> failed = new HashMap<>();
		// unfinished() must hand back a snapshot, because apply() saves while we iterate.
		for (Record record : journal.unfinished()) {
			try {
				apply(record, journal, effects);
				completed.add(record.settlementId());
			} catch (Effects.Unavailable e) {
				failed.put(record.settlementId(), new Failure(e.getMessage(), false));
			} catch (RuntimeException e) {
				// Keep it in the journal either way; only the classification differs.
				failed.put(record.settlementId(), new Failure(e.getMessage(), true));
			}
		}
		return new Recovery(completed, failed);
	}

	/**
	 * Why one record could not be finished.
	 *
	 * @param reason what the effect reported
	 * @param permanent {@code false} for "unavailable right now", {@code true} when a
	 *        retry alone will not fix it and someone has to look
	 */
	public record Failure(String reason, boolean permanent) {
	}

	/**
	 * What one recovery pass achieved.
	 *
	 * <p>{@code failed} is not a failure of the pass — it is the explicit statement
	 * that these entries could not be finished yet, as distinct from "nothing was
	 * pending". A caller must not treat them as done, and must not drop them.
	 */
	public record Recovery(Set<UUID> completed, Map<UUID, Failure> failed) {
		public Recovery {
			completed = Set.copyOf(completed);
			failed = Map.copyOf(failed);
		}

		public boolean allDone() {
			return failed.isEmpty();
		}

		/** The failures worth retrying, as opposed to the ones needing a human. */
		public Set<UUID> retryable() {
			Set<UUID> out = new HashSet<>();
			failed.forEach((id, failure) -> {
				if (!failure.permanent()) {
					out.add(id);
				}
			});
			return Set.copyOf(out);
		}

		/** The failures a retry will not fix. */
		public Set<UUID> permanent() {
			Set<UUID> out = new HashSet<>();
			failed.forEach((id, failure) -> {
				if (failure.permanent()) {
					out.add(id);
				}
			});
			return Set.copyOf(out);
		}
	}

	private static void apply(Record record, Journal journal, Effects effects) {
		if (!effects.paymentApplied(record)) {
			effects.applyPayment(record);
		}
		if (!effects.authorizationApplied(record.settlementId())) {
			effects.applyAuthorization(record);
		}
		if (record.giftDue() && !effects.giftApplied(record.settlementId())) {
			effects.applyGift(record);
		}
		journal.save(record.finished());
	}
}
