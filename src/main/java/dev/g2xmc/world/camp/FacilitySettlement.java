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
 * <p>{@link #settle} is the normal path (one call on the server thread).
 * {@link #recover} is the restart path: anything left unfinished is finished.
 *
 * <h2>What this class does not do</h2>
 * It does not decide <em>where</em> the journal is stored, nor drop the gift item
 * itself — those are ports. It also does not handle two players racing for the
 * same world entitlement; that is decided by re-reading the ledger inside
 * {@link #settle} and is a concurrency property of the caller (one server thread),
 * not something a pure class can prove.
 */
public final class FacilitySettlement {
	private FacilitySettlement() {
	}

	/** A purchase that has been decided and is being applied. */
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

	/** Durable storage of intents. One record per settlement, keyed by its id. */
	public interface Journal {
		Optional<Record> find(UUID settlementId);

		void save(Record record);

		/** Every record that was started but not marked complete. */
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

		/** Writes the camp authorization and, for a first-free purchase, the world claim. */
		void applyAuthorization(Record record);

		/** True when this settlement's gift has already been dropped. */
		boolean giftApplied(UUID settlementId);

		/** Drops the promised workstation item. Only called when {@link #giftApplied} is false. */
		void applyGift(Record record);
	}

	/** What the caller is told after a settlement attempt. */
	public sealed interface Outcome permits Settled, Refused {
	}

	public record Settled(Record record) implements Outcome {
	}

	public record Refused(Refusal reason) implements Outcome {
	}

	/**
	 * Quotes, revalidates and applies one purchase.
	 *
	 * <p>The quote is revalidated against the <em>current</em> ledger, price and
	 * balance inside the same call that applies it, so a stale quote can never be
	 * turned into a charge. If anything declines, nothing is written.
	 */
	public static Outcome settle(FacilityAuthorization.Quote quoted,
			WorldEntitlements world, CampAuthorizations camp,
			long currentStandardFee, long balance,
			boolean giftDue, Journal journal, Effects effects) {
		Objects.requireNonNull(quoted, "quoted");
		Objects.requireNonNull(journal, "journal");
		Objects.requireNonNull(effects, "effects");

		Result planned = FacilityAuthorization.plan(world, camp, quoted, currentStandardFee, balance);
		if (planned instanceof Refusal refusal) {
			return new Refused(refusal);
		}
		Plan plan = (Plan) planned;

		UUID settlementId = UUID.randomUUID();
		// The kind comes from the quote, not from fee == 0: a standard price of zero is
		// still a paid purchase (it consumes nothing and must not grant a gift), and
		// inferring the kind from the amount would confuse the two.
		boolean free = quoted.kind() == FeeKind.FIRST_FREE;
		Record record = new Record(settlementId, quoted.worldId(), quoted.campId(),
				quoted.payer(), quoted.facility(), quoted.kind(),
				plan.fee(), giftDue && free, false);

		// Intent first: if the process dies after this line, recovery can finish it.
		journal.save(record);
		return new Settled(apply(record, journal, effects));
	}

	/**
	 * Finishes every interrupted settlement.
	 *
	 * <p>Safe to call on every startup: a record whose effects all landed is just
	 * marked complete. A record interrupted part-way has the missing effects applied
	 * and must not repeat the ones already applied — which is why
	 * {@link Effects} is keyed by {@code settlementId}.
	 *
	 * @return how many records this call completed
	 */
	public static int recover(Journal journal, Effects effects) {
		Objects.requireNonNull(journal, "journal");
		Objects.requireNonNull(effects, "effects");
		int completed = 0;
		for (Record record : journal.unfinished()) {
			apply(record, journal, effects);
			completed++;
		}
		return completed;
	}

	private static Record apply(Record record, Journal journal, Effects effects) {
		if (!effects.paymentApplied(record.settlementId())) {
			effects.applyPayment(record);
		}
		if (!effects.authorizationApplied(record.settlementId())) {
			effects.applyAuthorization(record);
		}
		if (record.giftDue() && !effects.giftApplied(record.settlementId())) {
			effects.applyGift(record);
		}
		Record done = record.finished();
		journal.save(done);
		return done;
	}
}
