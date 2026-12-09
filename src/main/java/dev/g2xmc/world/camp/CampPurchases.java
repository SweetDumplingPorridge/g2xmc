package dev.g2xmc.world.camp;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityAuthorization.FeeKind;
import dev.g2xmc.world.camp.FacilityAuthorization.Quote;
import dev.g2xmc.world.camp.FacilitySettlement.Balance;
import dev.g2xmc.world.camp.FacilitySettlement.Effects;
import dev.g2xmc.world.camp.FacilitySettlement.Journal;
import dev.g2xmc.world.camp.FacilitySettlement.Ledger;
import dev.g2xmc.world.camp.FacilitySettlement.Record;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Wires the settlement kernel to the real world save.
 *
 * <p>This is the missing half the reviews kept pointing at: {@link FacilitySettlement}
 * decides what may happen, but only an adapter can make the decisions durable. Three
 * ports, one store — {@link CampSavedData} is the ledger admission reads, the journal
 * of what is in flight, and the record of what each effect already did. Wiring any of
 * them to a second place would let a purchase look unconsumed and charge twice.
 *
 * <h2>Money is reserved, not spent twice</h2>
 * Two camps are two ledger keys but one wallet. A paid purchase therefore records its
 * charge as reserved against the payer <em>before</em> the balance is debited, and the
 * reservation is what a second purchase at another camp is measured against. Once the
 * receipt says the charge is durable, the reservation stops counting and the reduced
 * balance is the only thing left — which is why a crash between "reserved" and "debited"
 * cannot spend the same points twice.
 */
public final class CampPurchases {
	private CampPurchases() {
	}

	/** Price of a facility, keyed by type. A data table would be nicer; one constant is honest. */
	public static final long STANDARD_FEE = 40L;
	/**
	 * What a camp binding is bought with.
	 *
	 * <p>The design calls it 申购点. Owner's ruling (2026-12-09): **信用点 is 申购点** —
	 * the design's term maps onto the existing credit currency, not onto science points.
	 * Buying the wrong one silently would have made the price meaningless, so this is a
	 * recorded decision (D74) rather than a comment.
	 */
	public static final EconomyRules.Currency CURRENCY = EconomyRules.Currency.CREDITS;

	/**
	 * Charges that are reserved but whose receipt may not yet be durable.
	 *
	 * <p>Keyed by {@code payer|currency} so two purchases by the same player in the same
	 * currency see each other. Released once the receipt says the payment landed.
	 *
	 * <p>In-memory on purpose: the durable part is the receipt itself ({@code paid}).
	 * This table only closes the window where one purchase has decided to charge and
	 * another is being priced at the same moment; after a restart the receipt answers
	 * the same question.
	 */
	private static final Map<String, Long> RESERVED = new HashMap<>();

	public static void init() {
		// Nothing to register: the data is created on first use by ServerState.
	}

	// --- the store ---------------------------------------------------------

	public static CampSavedData data(MinecraftServer server) {
		// Server-level storage: one free purchase per world, not per dimension.
		return server.getDataStorage().computeIfAbsent(CampSavedData.TYPE);
	}

	/** The ledger the kernel plans against — the same object the effects write. */
	public static Ledger ledger(CampSavedData data) {
		return data.reader();
	}

	/** The journal port, backed by the same receipts table. */
	public static Journal journal(CampSavedData data) {
		return new Journal() {
			@Override
			public Optional<Record> find(UUID settlementId) {
				return data.receipt(settlementId).map(CampPurchases::toRecord);
			}

			@Override
			public void save(Record record) {
				data.putJournal(record, false, false, false);
			}

			@Override
			public List<Record> unfinished() {
				return data.unfinished().stream().map(CampPurchases::toRecord).toList();
			}
		};
	}

	/** The effects port: debit the payer, write the authorization and the gift. */
	public static Effects effects(MinecraftServer server, CampSavedData data) {
		return new Effects() {
			@Override
			public boolean paymentApplied(UUID settlementId) {
				return data.receipt(settlementId).map(CampSavedData.Receipt::paid).orElse(false);
			}

			@Override
			public void applyPayment(Record record) {
				ServerPlayer payer = server.getPlayerList().getPlayer(record.payer());
				if (record.fee() > 0) {
					if (payer == null) {
						// Cannot debit someone who is not here; treat as "not yet", not as
						// a permanent failure. The receipt stays unpaid and the reservation
						// keeps the money out of reach until they return.
						throw new Effects.Unavailable("payer offline: " + record.payer());
					}
					PlayerProfile profile = Profiles.get(payer);
					// The balance and the world receipt persist separately, so "paid=false"
					// cannot prove the charge never happened. This ledger lives in the same
					// save as the balance, so it can (PR #32 review, required fix 1).
					if (!profile.hasSettled(record.settlementId())) {
						if (!Economy.spend(profile, CURRENCY, record.fee())) {
							throw new Effects.Unavailable("balance moved: " + record.payer());
						}
						profile.markSettled(record.settlementId());
					}
				}
				data.putJournal(record, true, false, false);
			}

			@Override
			public boolean authorizationApplied(UUID settlementId) {
				return data.receipt(settlementId).map(CampSavedData.Receipt::authorized).orElse(false);
			}

			@Override
			public void applyAuthorization(Record record) {
				data.authorize(record.campId(), record.facility());
				if (record.kind() == FeeKind.FIRST_FREE) {
					data.claim(record.facility());
				}
				data.putJournal(record, false, true, false);
			}

			@Override
			public boolean giftApplied(UUID settlementId) {
				return data.receipt(settlementId).map(CampSavedData.Receipt::giftDone).orElse(false);
			}

			@Override
			public void applyGift(Record record) {
				CampSavedData.Camp camp = data.camp(record.campId())
						.orElseThrow(() -> new Effects.Unavailable("camp unknown: " + record.campId()));
				ItemStack gift = FacilityGift.workstationFor(record.facility());
				if (gift.isEmpty()) {
					// No item for this facility exists yet. Record "nothing to drop" rather
					// than throwing: a permanent Unavailable would hold the key forever, and
					// the design says a gift that is not given is never made up later.
					data.putJournal(record, false, false, true);
					return;
				}
				FacilityGift.dropBeside(server, camp, gift);
				data.putJournal(record, false, false, true);
			}
		};
	}

	// --- admission ---------------------------------------------------------

	/** Why a purchase request cannot even be priced. */
	public enum Rejection {
		NONE,
		UNKNOWN_CAMP,
		INACTIVE_CAMP,
		CAMP_IN_OTHER_DIMENSION,
		INVALID_FACILITY,
		PAYER_MISSING,
		/** The settlement id is already used for a different purchase. */
		SETTLEMENT_ID_REUSED
	}

	/** What the caller should tell the player. */
	public sealed interface Result permits Bought, Refused, Deferred, Rejected {
	}

	public record Bought(FacilitySettlement.Record record) implements Result {
	}

	public record Refused(FacilityAuthorization.Refusal reason) implements Result {
	}

	public record Deferred(BlockPos camp, String why) implements Result {
	}

	public record Rejected(Rejection reason) implements Result {
	}

	/**
	 * Prices and settles a purchase through the authoritative storage.
	 *
	 * <p>Rejects an unknown or inactive camp <b>before</b> writing anything: issue #31 asks
	 * that an invalid target have no side effects at all, and an inactive camp is not a
	 * legitimate target with an empty authorization — it is not a target.
	 *
	 * <p>There is no {@code giftDue} parameter: whether a gift is owed is decided from the
	 * world ({@link FacilityGift#isGiftDue}), not by the caller.
	 */
	public static Result buy(MinecraftServer server, ServerPlayer player, UUID settlementId,
			UUID campId, Facility facility) {
		return buy(server, data(server), player, settlementId, campId, facility, null);
	}

	/**
	 * The same purchase against an explicit ledger and an optional effects wrapper.
	 *
	 * <p>{@code effectsOverride} exists for tests that need a step to fail after an
	 * earlier step already landed — the "charged but not authorized" case that recovery
	 * exists for. Production passes {@code null}.
	 */
	public static Result buy(MinecraftServer server, CampSavedData data, ServerPlayer player,
			UUID settlementId, UUID campId, Facility facility,
			java.util.function.UnaryOperator<Effects> effectsOverride) {
		Objects.requireNonNull(player, "player");
		Objects.requireNonNull(campId, "campId");
		if (facility == null) {
			return new Rejected(Rejection.INVALID_FACILITY);
		}
		Optional<CampSavedData.Camp> found = data.camp(campId);
		if (found.isEmpty()) {
			return new Rejected(Rejection.UNKNOWN_CAMP);
		}
		CampSavedData.Camp camp = found.get();
		if (!camp.active()) {
			return new Rejected(Rejection.INACTIVE_CAMP);
		}
		if (!camp.dimension().equals(player.level().dimension())) {
			// The terminal is in another dimension; the player has to be there to use it.
			return new Rejected(Rejection.CAMP_IN_OTHER_DIMENSION);
		}

		UUID payer = player.getUUID();
		PlayerProfile profile = Profiles.get(player);
		long balance = Economy.get(profile, CURRENCY);
		long available = balance - reservedFor(payer);

		FacilityAuthorization.CampAuthorizations campView =
				new FacilityAuthorization.CampAuthorizations(campId, data.authorized(campId));
		Quote quote = FacilityAuthorization.quote(
				new FacilityAuthorization.WorldEntitlements(data.worldId(), data.claimed()),
				campView, payer, facility, STANDARD_FEE);

		Balance tagged = new Balance(payer, Math.max(0L, available));

		// The gift is a fact about the world, computed here — never taken from the caller.
		// A UI that passed true would otherwise be handing itself a free workstation, and
		// the design says a paid purchase never receives one anyway (PR #32 review, fix 4).
		boolean serverGiftDue = quote.kind() == FeeKind.FIRST_FREE
				&& FacilityGift.isGiftDue(server, camp, facility);

		// One reservation per attempt, owned by this call and released exactly once.
		// The release used to live inside applyPayment, which meant a later failure in
		// the same settlement released a *different* purchase's points, and a Pending or
		// already-settled retry released nothing at all (PR #32 review, required fix 3).
		long aboutToCharge = quote.fee();
		reserve(payer, aboutToCharge);
		try {
			Effects effects = effects(server, data);
			if (effectsOverride != null) {
				effects = effectsOverride.apply(effects);
			}
			FacilitySettlement.Outcome outcome = FacilitySettlement.settle(
					settlementId, quote, data.reader(), STANDARD_FEE, tagged,
					serverGiftDue, journal(data), effects);
			return translate(outcome, camp);
		} finally {
			// Exactly once, on every path: success, refusal, pending, retry, or throw.
			// On success the balance was already debited, so releasing cannot let the
			// same points be spent twice.
			release(payer, aboutToCharge);
		}
	}

	/**
	 * Resumes this payer's unfinished settlements, without touching anyone else's.
	 *
	 * <p>Called when the player joins: the startup sweep has nobody online, so an intent
	 * whose charge needs that player could not be finished there. Scoping it to one payer
	 * keeps a login from becoming a world-wide retry storm.
	 *
	 * @return how many of this payer's records completed
	 */
	public static int recoverFor(MinecraftServer server, UUID payer) {
		Objects.requireNonNull(payer, "payer");
		CampSavedData data = data(server);
		Journal journal = journal(data);
		Effects effects = effects(server, data);
		int completed = 0;
		for (Record record : journal.unfinished()) {
			if (!record.payer().equals(payer)) {
				continue;
			}
			try {
				// Reuse the kernel's own path: it applies only the missing effects.
				FacilitySettlement.Recovery recovery = FacilitySettlement.recover(
						new Journal() {
							@Override
							public Optional<Record> find(UUID settlementId) {
								return journal.find(settlementId);
							}

							@Override
							public void save(Record record) {
								journal.save(record);
							}

							@Override
							public List<Record> unfinished() {
								return List.of(record);
							}
						}, effects);
				completed += recovery.completed().size();
				if (!recovery.allDone()) {
					dev.g2xmc.G2xmc.LOGGER.warn("camp settlement {} for {} still failing: {}",
							record.settlementId(), payer, recovery.failed());
				}
			} catch (RuntimeException e) {
				// A single record must not stop the others or the login itself.
				dev.g2xmc.G2xmc.LOGGER.warn("camp settlement {} for {} threw: {}",
						record.settlementId(), payer, e.toString());
			}
		}
		return completed;
	}

	/** Finishes anything a previous run left half-done. Must run before new purchases. */
	public static int recover(MinecraftServer server) {
		return recover(server, data(server));
	}

	/**
	 * Recovery against a specific ledger, for tests that simulate a restart.
	 *
	 * <p>Production passes the live data; a test passes a codec round-trip of it, which
	 * is what a reload actually produces.
	 */
	public static int recover(MinecraftServer server, CampSavedData data) {
		FacilitySettlement.Recovery recovery = FacilitySettlement.recover(journal(data), effects(server, data));
		if (!recovery.allDone()) {
			// Permanent failures are deliberately left in the journal: the money may have
			// moved, so dropping the record would lose the only evidence of it.
			dev.g2xmc.G2xmc.LOGGER.warn("camp settlement recovery: {} completed, {} still failing ({})",
					recovery.completed().size(), recovery.failed().size(), recovery.permanent());
		}
		return recovery.completed().size();
	}

	private static Result translate(FacilitySettlement.Outcome outcome, CampSavedData.Camp camp) {
		if (outcome instanceof FacilitySettlement.Settled settled) {
			return new Bought(settled.record());
		}
		if (outcome instanceof FacilitySettlement.Refused refused) {
			return new Refused(refused.reason());
		}
		if (outcome instanceof FacilitySettlement.Pending pending) {
			return new Deferred(campPos(camp), pending.key());
		}
		// Mismatched means the id was reused for a different purchase. Reporting it as a
		// stale quote would tell the player to re-price a purchase that is not the problem.
		return new Rejected(Rejection.SETTLEMENT_ID_REUSED);
	}

	private static BlockPos campPos(CampSavedData.Camp camp) {
		return new BlockPos(camp.x(), camp.y(), camp.z());
	}

	// --- balance reservation ------------------------------------------------

	private static String key(UUID payer) {
		return payer + "|" + CURRENCY.id();
	}

	/** Points already spoken for by an in-flight purchase from this payer. */
	public static long reservedFor(UUID payer) {
		return RESERVED.getOrDefault(key(payer), 0L);
	}

	/** Reserves {@code amount} for a purchase that is about to charge. */
	public static void reserve(UUID payer, long amount) {
		if (amount <= 0) {
			return;
		}
		RESERVED.merge(key(payer), amount, Long::sum);
	}

	/** Releases a reservation once the charge is durable (or was never taken). */
	public static void release(UUID payer, long amount) {
		if (amount <= 0) {
			return;
		}
		String key = key(payer);
		long left = RESERVED.getOrDefault(key, 0L) - amount;
		if (left <= 0) {
			RESERVED.remove(key);
		} else {
			RESERVED.put(key, left);
		}
	}

	public static void clearReservations() {
		RESERVED.clear();
	}

	// --- plumbing -----------------------------------------------------------

	private static Record toRecord(CampSavedData.Receipt receipt) {
		return new Record(receipt.settlementId(), receipt.worldId(), receipt.campId(), receipt.payer(),
				receipt.facility(), receipt.kind(), receipt.fee(), receipt.giftDue(), receipt.complete());
	}
}
