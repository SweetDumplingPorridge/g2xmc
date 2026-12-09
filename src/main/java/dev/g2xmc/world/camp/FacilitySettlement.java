package dev.g2xmc.world.camp;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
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
 * in sequence is not a transaction, and the earlier design document wrongly read
 * as if it were.
 *
 * <h2>What it does instead</h2>
 * The journal is the single authority. A purchase writes its intent there first,
 * then applies the effects, then marks itself complete. Every effect must be
 * idempotent in {@code settlementId}, so recovery can simply re-run the whole
 * thing: whichever effects already landed no-op, the rest are applied, and no
 * path can charge twice.
 *
 * <h2>Retry, balance ownership, recovery ordering (PR #32 review)</h2>
 * The first version got three things wrong in a way that would have been frozen
 * once wired up, so all three are now in the signature:
 * <ul>
 *   <li><b>Retry deduplication.</b> {@link #settle} takes the caller's
 *       {@code settlementId}. Minting one internally made a double click two
 *       purchases, because two ids are two settlements. A retry reuses the id and
 *       gets {@link Duplicate} instead of a second charge.</li>
 *   <li><b>Balance ownership.</b> The balance arrives as a {@link Balance} tagged
 *       with its owner and must belong to {@code quoted.payer()}. A bare
 *       {@code long} let a quote priced for one player be approved against someone
 *       else's money.</li>
 *   <li><b>Recovery ordering.</b> {@link #recover} replays intents without
 *       re-reading the ledger, so it has to run before the world accepts any new
 *       settlement; {@link #recovered} is the gate. The class cannot enforce an
 *       ordering across calls, so it states the requirement instead of pretending
 *       to guarantee it.</li>
 * </ul>
 *
 * <h2>What this class does not do</h2>
 * It does not decide <em>where</em> the journal is stored, nor drop the gift item
 * itself — those are ports. It also does not handle two players racing for the
 * same world entitlement: {@link #settle} only re-reads the snapshots it is given,
 * so the caller must supply current ones from the server thread.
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
	 * The three effects of a purchase. Each is applied at most once per
	 * {@code settlementId}: a second call with the same id must do nothing.
	 */
	public interface Effects {
		/** True when the world already got this settlement's payment. */
		boolean paymentApplied(UUID settlementId);

		/** Debits the payer. Called only when {@link #paymentApplied} is false. */
		void applyPayment(Record record);

		/** True when this settlement's authorization already reached the camp ledger. */
		boolean authorizationApplied(UUID settlementId);

		/**
		 * Writes the camp authorization and, for a first-free purchase only, the world
		 * claim. A paid purchase must leave the world entitlement untouched.
		 */
		void applyAuthorization(Record record);

		/** True when this settlement's gift has already been dropped. */
		boolean giftApplied(UUID settlementId);

		/** Drops the promised workstation item. Only called when {@link #giftApplied} is false. */
		void applyGift(Record record);
	}

	/** What the caller is told after a settlement attempt. */
	public sealed interface Outcome permits Settled, Refused, Duplicate {
	}

	/**
	 * A completed settlement, including what the caller should commit.
	 *
	 * <p>Carries the resulting snapshots because the caller must not have to re-read
	 * the ledger to learn what changed — leaving that to chance is what made a double
	 * click possible.
	 */
	public record Settled(Record record, WorldEntitlements resultingWorld,
			CampAuthorizations resultingCamp) implements Outcome {
		public Settled {
			Objects.requireNonNull(record, "record");
			Objects.requireNonNull(resultingWorld, "resultingWorld");
			Objects.requireNonNull(resultingCamp, "resultingCamp");
		}
	}

	public record Refused(Refusal reason) implements Outcome {
		public Refused {
			Objects.requireNonNull(reason, "reason");
		}
	}

	/** This settlement id was already handled; nothing was applied. */
	public record Duplicate(Record existing) implements Outcome {
		public Duplicate {
			Objects.requireNonNull(existing, "existing");
		}
	}

	/**
	 * Revalidates and applies one purchase.
	 *
	 * <p>Everything is checked before anything is written: the id must be unused, the
	 * balance must belong to the payer the quote was priced for, and the quote must
	 * still hold against the current ledger, price and that balance.
	 *
	 * @param settlementId the caller's id for this purchase attempt; a retry of the
	 *        same attempt must reuse it, which is what makes a double click one
	 *        purchase instead of two
	 * @param balance the payer's balance, tagged with its owner
	 * @return {@link Settled} with the snapshots to commit, {@link Duplicate} when this
	 *         id was already handled, or {@link Refused} when the rules declined
	 * @throws IllegalArgumentException when {@code balance} belongs to someone other
	 *         than {@code quoted.payer()}
	 */
	public static Outcome settle(UUID settlementId, Quote quoted,
			WorldEntitlements world, CampAuthorizations camp,
			long currentStandardFee, Balance balance,
			boolean giftDue, Journal journal, Effects effects) {
		Objects.requireNonNull(settlementId, "settlementId");
		Objects.requireNonNull(quoted, "quoted");
		Objects.requireNonNull(world, "world");
		Objects.requireNonNull(camp, "camp");
		Objects.requireNonNull(balance, "balance");
		Objects.requireNonNull(journal, "journal");
		Objects.requireNonNull(effects, "effects");

		Optional<Record> existing = journal.find(settlementId);
		if (existing.isPresent()) {
			return new Duplicate(existing.get());
		}
		if (!balance.owner().equals(quoted.payer())) {
			throw new IllegalArgumentException(
					"the balance belongs to " + balance.owner() + " but the quote is for " + quoted.payer());
		}

		Result planned = FacilityAuthorization.plan(world, camp, quoted, currentStandardFee, balance.amount());
		if (planned instanceof Refusal refusal) {
			return new Refused(refusal);
		}
		Plan plan = (Plan) planned;

		// The kind comes from the quote, not from fee == 0: a standard price of zero is
		// still a paid purchase (it consumes nothing and must not grant a gift), and
		// inferring the kind from the amount would confuse the two.
		boolean free = quoted.kind() == FeeKind.FIRST_FREE;
		Record record = new Record(settlementId, quoted.worldId(), quoted.campId(),
				quoted.payer(), quoted.facility(), quoted.kind(),
				plan.fee(), giftDue && free, false);

		// Intent first: if the process dies after this line, recovery can finish it.
		journal.save(record);
		apply(record, journal, effects);
		return new Settled(record.finished(), plan.nextEntitlements(), plan.nextAuthorizations());
	}

	/**
	 * Finishes every interrupted settlement.
	 *
	 * <p><b>Must run before this world accepts any new settlement.</b> It replays
	 * recorded intents without re-reading the ledger, so replaying a stale free
	 * purchase after a newer one would issue a second entitlement and a second gift.
	 * The caller owns that ordering; {@link #recovered} is the gate it passes first.
	 *
	 * <p>Safe to call on every startup: a record whose effects all landed is just
	 * marked complete, and a record interrupted part-way has only the missing effects
	 * applied — which is why {@link Effects} is keyed by {@code settlementId}.
	 *
	 * @return how many records this call completed
	 */
	public static int recover(Journal journal, Effects effects) {
		Objects.requireNonNull(journal, "journal");
		Objects.requireNonNull(effects, "effects");
		int completed = 0;
		// unfinished() must hand back a snapshot, because apply() saves while we iterate.
		for (Record record : journal.unfinished()) {
			apply(record, journal, effects);
			completed++;
		}
		return completed;
	}

	/**
	 * Whether this world may accept new settlements yet.
	 *
	 * <p>Recovery has to finish first. The class cannot enforce an ordering across
	 * calls, so it exposes the check the caller must make rather than documenting a
	 * guarantee it cannot keep (PR #32 review, required fix 3).
	 */
	public static boolean recovered(boolean recoveryRan) {
		return recoveryRan;
	}

	private static void apply(Record record, Journal journal, Effects effects) {
		if (!effects.paymentApplied(record.settlementId())) {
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
