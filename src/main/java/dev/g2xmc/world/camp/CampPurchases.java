package dev.g2xmc.world.camp;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import dev.g2xmc.command.G2Permissions;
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
 * Two camps are two ledger keys but one wallet, so a paid purchase raises the payer's
 * <em>spoken-for</em> total until its charge is durable. That total is not a counter kept
 * beside the ledger: it is recomputed from the durable intents themselves
 * ({@link #spokenFor(CampSavedData, PlayerProfile, UUID)}), which means it survives a
 * restart and cannot drift from what recovery will actually try to charge. A record whose
 * charge already persisted does not count — the balance is already reduced — and the
 * attempt being priced does not count itself.
 *
 * <h2>The player save is the payment authority</h2>
 * The world receipt's {@code paid} flag is a cache. Balance and charge ledger live in one
 * player save, so "has this settlement's money left the account?" is a question only that
 * save can answer; treating the world flag as the answer let a lost player save become a
 * free authorization. When the payer is offline the answer is unknown, and recovery defers
 * instead of guessing.
 */
public final class CampPurchases {
	private CampPurchases() {
	}

	/** Historical price of a ledger saved before standard_fee existed. Never reprice it. */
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
		return effects(server, data, server.getPlayerList()::getPlayer);
	}

	/**
	 * The same effects, resolving a payer through an explicit lookup.
	 *
	 * <p>Why this is a parameter (cloud review on `dfe4aac`): Fabric fires JOIN while the
	 * connection handler is being constructed, which is <em>before</em>
	 * {@code PlayerList.placeNewPlayer} puts the player in the list. A lookup by UUID at
	 * that moment returns null, so every paid recovery would defer forever. The join path
	 * passes the player object it already has.
	 */
	public static Effects effects(MinecraftServer server, CampSavedData data,
			java.util.function.Function<UUID, ServerPlayer> players) {
		return new Effects() {
			@Override
			public boolean paymentApplied(Record record) {
				if (record.fee() <= 0) {
					// A free purchase never moves money, so there is nothing to verify.
					return true;
				}
				ServerPlayer payer = players.apply(record.payer());
				if (payer == null) {
					// The charge ledger is in the player save. Without the player we cannot
					// tell "already charged" from "the save was lost", and guessing either
					// way is a bug: false double-charges, true gives a free authorization.
					throw new Effects.Unavailable(
							"payer offline: cannot verify the charge: " + record.payer());
				}
				return Profiles.get(payer).hasSettled(record.settlementId());
			}

			@Override
			public void applyPayment(Record record) {
				ServerPlayer payer = players.apply(record.payer());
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
						// Same save as the debit. If the world write that follows is lost, the
						// player save can still say what the money bought (cloud review on
						// dfe4aac): a settlement id alone cannot rebuild an authorization.
						profile.pending.add(new PlayerProfile.PendingCharge(record.settlementId(),
								record.worldId(), record.campId(), record.facility().name(),
								record.kind().name(), record.fee(), record.giftDue()));
						dev.g2xmc.player.CreditSpendReward.record(payer, record.fee());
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
				ServerPlayer payer = players.apply(record.payer());
				if (payer == null) {
					throw new Effects.Unavailable("cannot verify camp gift until login");
				}
				UUID giftId = UUID.nameUUIDFromBytes(("camp-gift:" + record.worldId() + ":" + record.facility())
						.getBytes(java.nio.charset.StandardCharsets.UTF_8));
				PlayerProfile profile = Profiles.get(payer);
				if (!profile.campGifts.contains(giftId.toString())) {
					FacilityGift.dropBeside(server, camp, gift, giftId);
					profile.campGifts.add(giftId.toString());
				}
				data.putJournal(record, false, false, true);
			}
		};
	}

	// --- admission ---------------------------------------------------------

	/** Why a purchase request cannot even be priced. */
	public static boolean isAvailable(ServerPlayer player, Facility facility) {
		if (player == null || facility == null) {
			return false;
		}
		if (facility == Facility.EXPEDITION_MEMBER_STATION) {
			// The member station has no service yet; ordinary players must not spend on it.
			// Operators keep access for acceptance fixtures.
			return G2Permissions.admin(player.createCommandSourceStack());
		}
		return true;
	}

	public enum Rejection {
		NONE,
		UNKNOWN_CAMP,
		INACTIVE_CAMP,
		CAMP_IN_OTHER_DIMENSION,
		INVALID_FACILITY,
		PAYER_MISSING,
		/** The facility has no service yet, so ordinary players cannot buy it. */
		FACILITY_UNAVAILABLE,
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
		if (!isAvailable(player, facility)) {
			return new Rejected(Rejection.FACILITY_UNAVAILABLE);
		}

		UUID payer = player.getUUID();
		PlayerProfile profile = Profiles.get(player);
		long balance = Economy.get(profile, CURRENCY);
		// What this wallet has already promised to charges that have not landed yet. Read
		// from the durable intents, so it survives a restart and matches what recovery will
		// actually take; the in-memory counter it replaces was released before the next
		// purchase could ever see it.
		long available = Math.max(0L, balance - spokenFor(data, profile, payer));

		FacilityAuthorization.CampAuthorizations campView =
				new FacilityAuthorization.CampAuthorizations(campId, data.authorized(campId));
		Quote quote = FacilityAuthorization.quote(
				new FacilityAuthorization.WorldEntitlements(data.worldId(), data.claimed()),
				campView, payer, facility, data.standardFee());

		Balance tagged = new Balance(payer, Math.max(0L, available));

		// The gift is a fact about the world, computed here — never taken from the caller.
		// A UI that passed true would otherwise be handing itself a free workstation, and
		// the design says a paid purchase never receives one anyway (PR #32 review, fix 4).
		boolean serverGiftDue = quote.kind() == FeeKind.FIRST_FREE
				&& FacilityGift.isGiftDue(server, camp, facility);

		// The intent is journaled before any effect runs, so from here on the ledger itself
		// holds the reservation; there is no separate counter to release. A failure leaves
		// the intent behind, which is exactly what recovery needs to finish it.
		Effects effects = effects(server, data);
		if (effectsOverride != null) {
			effects = effectsOverride.apply(effects);
		}
		FacilitySettlement.Outcome outcome = FacilitySettlement.settle(
				settlementId, quote, data.reader(), data.standardFee(), tagged,
				serverGiftDue, journal(data), effects);
		return translate(outcome, camp);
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
		return recoverFor(server, data(server), payer, null);
	}

	/**
	 * The JOIN path: the player is known here even though the player list does not have it
	 * yet (Fabric fires JOIN before {@code placeNewPlayer} registers the player).
	 */
	public static int recoverFor(MinecraftServer server, UUID payer, ServerPlayer joining) {
		return recoverFor(server, data(server), payer, joining);
	}

	/**
	 * The payer-scoped recovery against an explicit ledger.
	 *
	 * <p>Tests pass a codec round-trip of the world save here, which is what a reload
	 * produces, so the "second login" case is exercised against re-read data rather than
	 * the objects the first pass left in memory.
	 *
	 * @param joining the player object for {@code payer} when recovery runs from a join
	 *        event, or {@code null} to look the payer up in the player list
	 */
	public static int recoverFor(MinecraftServer server, CampSavedData data, UUID payer,
			ServerPlayer joining) {
		Objects.requireNonNull(server, "server");
		Objects.requireNonNull(data, "data");
		Objects.requireNonNull(payer, "payer");
		Journal journal = journal(data);
		java.util.function.Function<UUID, ServerPlayer> players = id ->
				joining != null && joining.getUUID().equals(id)
						? joining : server.getPlayerList().getPlayer(id);
		Effects effects = effects(server, data, players);

		// The other persist order: the charge landed (player save) but the world write did
		// not, so the receipt this recovery needs may not exist at all. The player save
		// carries the purchase content for exactly this case; recreate the missing
		// receipts before walking them.
		ServerPlayer online = players.apply(payer);
		PlayerProfile profile = online == null ? null : Profiles.get(online);
		if (profile != null) {
			replayPending(data, payer, profile);
		}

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
		// Records that are already complete are invisible to the loop above, and that is
		// exactly where a lost player save hides: the world says "paid, authorized, done"
		// while the account was never debited. Reconcile against the player save here.
		completed += reconcileCharges(server, data, payer, players);
		if (profile != null) {
			// Only a receipt that was complete in the loaded file AND describes this exact
			// purchase confirms the intent. Checking the id alone would delete the player's
			// only reconciliation record when the same id belongs to a different purchase
			// (cloud review on 00bd033); completing a receipt in this process is not proof
			// it was saved (cloud review on 431fba5).
			java.util.Set<UUID> confirmed = data.completeAtLoad();
			profile.pending.removeIf(pending -> {
				boolean matched = confirmed.contains(pending.settlementId())
						&& data.receipt(pending.settlementId())
								.filter(receipt -> samePurchase(receipt, pending, payer))
								.isPresent();
				if (matched && !profile.campHistory.contains(pending)) {
					profile.campHistory.add(pending);
				}
				return matched;
			});
		}
		return completed;
	}

	/**
	 * Recreates world receipts from the player save's pending list.
	 *
	 * <p>A pending entry exists only after the debit, and lives in the same save as the
	 * balance, so its presence proves the money left. Recreating the receipt as
	 * {@code paid=true} is therefore a fact, not a guess; recovery then applies the missing
	 * authorization without charging again.
	 *
	 * <p>Unknown facility or kind names (a save from a newer build) are skipped and left in
	 * the list rather than dropped: this build cannot finish them, a newer one can.
	 *
	 * <p>Nothing is recreated unless the record provably belongs here: same world, a camp
	 * that exists and is active, and no receipt already owned by someone else. A pending
	 * entry can arrive from a copied player file or a world rollback, and granting a camp
	 * authorization on that basis would be a binding right the player never bought
	 * (cloud review on 431fba5, BLOCK-2).
	 */
	private static void replayPending(CampSavedData data, UUID payer, PlayerProfile profile) {
		var purchases = new java.util.ArrayList<>(profile.pending);
		purchases.addAll(profile.campHistory);
		for (PlayerProfile.PendingCharge pending : purchases) {
			Facility facility = facilityNamed(pending.facility());
			FeeKind kind = kindNamed(pending.kind());
			if (facility == null || kind == null) {
				dev.g2xmc.G2xmc.LOGGER.warn(
						"camp settlement {} names an unknown facility/kind ({} / {}); leaving it for a newer build",
						pending.settlementId(), pending.facility(), pending.kind());
				continue;
			}
			if (kind != FeeKind.STANDARD || pending.fee() != data.standardFee() || pending.giftDue()
					|| !profile.hasSettled(pending.settlementId())) {
				continue;
			}
			if (!pending.worldId().equals(data.worldId())) {
				dev.g2xmc.G2xmc.LOGGER.warn(
						"camp settlement {} belongs to world {} but this save is {}; keeping it for reconciliation",
						pending.settlementId(), pending.worldId(), data.worldId());
				continue;
			}
			Optional<CampSavedData.Receipt> existing = data.receipt(pending.settlementId());
			if (existing.isPresent()) {
				if (!samePurchase(existing.get(), pending, payer)) {
					dev.g2xmc.G2xmc.LOGGER.warn(
							"camp settlement {} is owned by a different purchase; keeping the pending entry",
							pending.settlementId());
				}
				continue;
			}
			Optional<CampSavedData.Camp> camp = data.camp(pending.campId());
			if (camp.isEmpty() || !camp.get().active()) {
				dev.g2xmc.G2xmc.LOGGER.warn(
						"camp settlement {} targets camp {} which is missing or inactive; keeping it pending",
						pending.settlementId(), pending.campId());
				continue;
			}
			Record record = new Record(pending.settlementId(), pending.worldId(), pending.campId(),
					payer, facility, kind, pending.fee(), pending.giftDue(), false);
			data.putJournal(record, true, false, false);
			dev.g2xmc.G2xmc.LOGGER.info(
					"camp settlement {} for {} was charged but its world receipt was lost; recreated it",
					pending.settlementId(), payer);
		}
	}

	private static Facility facilityNamed(String name) {
		try {
			return Facility.valueOf(name);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/**
	 * Whether a stored receipt describes the same purchase as a pending entry.
	 *
	 * <p>Shared by the replay check and the cleanup: a settlement id is a claim about a
	 * purchase, not proof of which one. If the id was reused, the pending entry must stay.
	 */
	private static boolean samePurchase(CampSavedData.Receipt receipt,
			PlayerProfile.PendingCharge pending, UUID payer) {
		Facility facility = facilityNamed(pending.facility());
		FeeKind kind = kindNamed(pending.kind());
		return facility != null && kind != null
				&& receipt.payer().equals(payer)
				&& receipt.worldId().equals(pending.worldId())
				&& receipt.campId().equals(pending.campId())
				&& receipt.facility() == facility
				&& receipt.kind() == kind
				&& receipt.fee() == pending.fee() && receipt.giftDue() == pending.giftDue();
	}

	private static FeeKind kindNamed(String name) {
		try {
			return FeeKind.valueOf(name);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/**
	 * Charges this payer for every receipt the player save does not know was paid.
	 *
	 * <p>Issue #31 review: recovery walks unfinished records only, so a completed receipt
	 * whose payment never persisted was never looked at again — the camp stayed authorized
	 * and the money was never taken. Balance and charge ledger share one player save, so
	 * "not in {@code settled}" means the debit did not persist, whatever the world says.
	 *
	 * <p>Only paid records are considered (a free purchase moves no money), and only for a
	 * payer who is online: without their save there is nothing authoritative to compare.
	 * An account that cannot cover the receipt is left unsettled and logged, so a later
	 * login tries again instead of silently going free.
	 *
	 * @return how many receipts were charged in this pass
	 */
	public static int reconcileCharges(MinecraftServer server, CampSavedData data, UUID payer) {
		return reconcileCharges(server, data, payer, server.getPlayerList()::getPlayer);
	}

	/** Same reconciliation, resolving the payer through an explicit lookup (see effects). */
	public static int reconcileCharges(MinecraftServer server, CampSavedData data, UUID payer,
			java.util.function.Function<UUID, ServerPlayer> players) {
		ServerPlayer player = players.apply(payer);
		if (player == null) {
			return 0;
		}
		PlayerProfile profile = Profiles.get(player);
		int charged = 0;
		for (CampSavedData.Receipt receipt : unpaidReceipts(data, profile, payer)) {
			if (!charge(profile, receipt)) {
				// Deliberate trade-off: we do not create debt. The authorization stays and
				// the receipt stays unpaid, so every login retries; if the account never
				// covers it, that is a free authorization (bad debt) — recorded, not hidden.
				dev.g2xmc.G2xmc.LOGGER.warn(
						"camp settlement {} for {} stays unpaid: balance {} < {} — free authorization until covered",
						receipt.settlementId(), payer,
						Economy.get(profile, CURRENCY), receipt.fee());
				continue;
			}
			charged++;
			dev.g2xmc.player.CreditSpendReward.record(player, receipt.fee());
			dev.g2xmc.G2xmc.LOGGER.info("camp settlement {} for {} was unpaid; charged {} on login",
					receipt.settlementId(), payer, receipt.fee());
		}
		return charged;
	}

	/**
	 * Charges one receipt against the player save, or reports that it cannot be covered.
	 *
	 * <p>Package-private so the restart probe can play the reconciliation against re-read
	 * save files in a separate JVM, using the same debit and the same ledger write.
	 */
	static boolean charge(PlayerProfile profile, CampSavedData.Receipt receipt) {
		if (!Economy.spend(profile, CURRENCY, receipt.fee())) {
			return false;
		}
		profile.markSettled(receipt.settlementId());
		profile.pending.add(new PlayerProfile.PendingCharge(receipt.settlementId(), receipt.worldId(),
				receipt.campId(), receipt.facility().name(), receipt.kind().name(), receipt.fee(), receipt.giftDue()));
		return true;
	}

	/**
	 * The receipts this payer still owes for.
	 *
	 * <p>Pure and public so the decision can be evaluated against re-read save data — the
	 * restart probe runs it in a separate JVM. Callers must not charge from this list
	 * without first checking the player save again.
	 */
	public static List<CampSavedData.Receipt> unpaidReceipts(
			CampSavedData data, PlayerProfile profile, UUID payer) {
		List<CampSavedData.Receipt> unpaid = new java.util.ArrayList<>();
		for (CampSavedData.Receipt receipt : data.receipts()) {
			if (!receipt.payer().equals(payer) || receipt.fee() <= 0) {
				continue;
			}
			if (profile.hasSettled(receipt.settlementId())) {
				continue;
			}
			unpaid.add(receipt);
		}
		return unpaid;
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

	/**
	 * Points this payer has promised to charges that have not left the balance yet.
	 *
	 * <p>Derived, never accumulated: the durable intents are the only source, so this
	 * cannot leak (nothing to release), cannot be forgotten across a restart, and cannot
	 * disagree with what recovery will charge. Two exclusions matter:
	 * <ul>
	 *   <li>a record whose charge is already in the player save — the balance shown here
	 *       is already net of it, so counting it again would reserve the money twice;</li>
	 *   <li>free records, which move no money by definition.</li>
	 * </ul>
	 * The attempt currently being priced is not journaled yet when this runs, so it never
	 * reserves against itself. (A retry of an <em>existing</em> id does count that record
	 * once, because it is already in the journal; the retry path in {@code settle} returns
	 * before this total is ever read, so that is not a double reservation — it is simply
	 * not a path that consults {@code available}.)
	 */
	public static long spokenFor(CampSavedData data, PlayerProfile profile, UUID payer) {
		long total = 0;
		for (CampSavedData.Receipt record : data.receipts()) {
			if (!record.payer().equals(payer) || record.fee() <= 0) {
				continue;
			}
			if (profile.hasSettled(record.settlementId())) {
				continue;
			}
			total += Math.min(Long.MAX_VALUE - total, record.fee());
		}
		return total;
	}

	// --- plumbing -----------------------------------------------------------

	private static Record toRecord(CampSavedData.Receipt receipt) {
		return new Record(receipt.settlementId(), receipt.worldId(), receipt.campId(), receipt.payer(),
				receipt.facility(), receipt.kind(), receipt.fee(), receipt.giftDue(), receipt.complete());
	}
}
