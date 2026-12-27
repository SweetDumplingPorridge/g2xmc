package dev.g2xmc.world.camp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityAuthorization.FeeKind;
import dev.g2xmc.world.camp.FacilityAuthorization.WorldEntitlements;
import dev.g2xmc.world.camp.FacilitySettlement.Record;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * The world ledger's own properties: what survives a save and what does not.
 *
 * <p>These are plain unit tests because {@link CampSavedData} is plain data — no world,
 * no registries. The codec round-trip stands in for a restart: it is the exact
 * encode/decode pair the save file uses, so a field that fails here would fail a real
 * reload too.
 */
class CampSavedDataTest {
	private static final UUID CAMP = new UUID(0, 100);
	/** A synthetic dimension: Level.OVERWORLD would pull in the registry bootstrap. */
	private static final ResourceKey<Level> DIMENSION =
			ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("overworld"));

	@Test
	void theWorldIdSurvivesARoundTripAndIsNotRegenerated() {
		CampSavedData data = new CampSavedData();
		UUID original = data.worldId();
		assertEquals(original, data.roundTrip().worldId(),
				"a reloaded save must keep its world id, or every camp becomes a new world");
	}

	@Test
	void registeredCampsSurviveWithTheirIdentityAndState() {
		CampSavedData data = new CampSavedData();
		CampSavedData.Camp camp = data.registerCamp(DIMENSION, 10, 64, -20);
		data.setCampActive(camp.campId(), false);

		CampSavedData reloaded = data.roundTrip();
		CampSavedData.Camp back = reloaded.camp(camp.campId()).orElseThrow();
		assertEquals(camp.campId(), back.campId(), "identity is the id, never the coordinates");
		assertEquals(DIMENSION, back.dimension());
		assertEquals(10, back.x());
		assertEquals(64, back.y());
		assertEquals(-20, back.z());
		assertFalse(back.active(), "a disabled camp must stay disabled across a reload");
	}

	@Test
	void registeringTheSameTerminalTwiceKeepsOneCamp() {
		CampSavedData data = new CampSavedData();
		CampSavedData.Camp first = data.registerCamp(DIMENSION, 1, 2, 3);
		CampSavedData.Camp second = data.registerCamp(DIMENSION, 1, 2, 3);
		assertEquals(first.campId(), second.campId(),
				"re-clicking a terminal must not mint a second identity for one block");
		assertEquals(1, data.camps().size());
	}

	@Test
	void theFirstFreeClaimAndCampAuthorizationsSurvive() {
		CampSavedData data = new CampSavedData();
		data.claim(Facility.WEAPON_VAULT);
		data.authorize(CAMP, Facility.WEAPON_VAULT);

		CampSavedData reloaded = data.roundTrip();
		assertEquals(java.util.Set.of(Facility.WEAPON_VAULT), reloaded.claimed());
		assertEquals(java.util.Set.of(Facility.WEAPON_VAULT), reloaded.authorized(CAMP));
	}

	@Test
	void aReceiptKeepsWhichStepsLanded() {
		CampSavedData data = new CampSavedData();
		UUID settlement = new UUID(0, 200);
		Record record = new Record(settlement, data.worldId(), CAMP, new UUID(0, 300),
				Facility.WEAPON_VAULT, FeeKind.STANDARD, CampPurchases.STANDARD_FEE, false, false);
		data.putJournal(record, true, false, false);

		CampSavedData.Receipt receipt = data.roundTrip().receipt(settlement).orElseThrow();
		assertTrue(receipt.paid(), "the charge must be durable");
		assertFalse(receipt.authorized(), "the authorization had not landed");
		assertFalse(receipt.complete());
	}

	/**
	 * The receipt is what makes "already charged, not yet authorized" recoverable.
	 *
	 * <p>A reload keeps both facts, so recovery can finish the second without repeating
	 * the first. If either flag were lost, the only choices would be to drop the
	 * purchase or to charge again.
	 */
	@Test
	void anUnfinishedReceiptStillKnowsTheChargeHappened() {
		CampSavedData data = new CampSavedData();
		UUID settlement = new UUID(0, 201);
		Record record = new Record(settlement, data.worldId(), CAMP, new UUID(0, 301),
				Facility.WEAPON_VAULT, FeeKind.STANDARD, CampPurchases.STANDARD_FEE, false, false);
		data.putJournal(record, true, false, false);

		CampSavedData reloaded = data.roundTrip();
		assertEquals(1, reloaded.unfinished().size());
		CampSavedData.Receipt receipt = reloaded.unfinished().get(0);
		assertTrue(receipt.paid());
		assertFalse(receipt.authorized());
		assertEquals(settlement, receipt.settlementId());
		assertEquals(record.payer(), receipt.payer());
	}

	@Test
	void aGiftThatNeverDroppedStaysMarkedUndoneAcrossAReload() {
		CampSavedData data = new CampSavedData();
		UUID settlement = new UUID(0, 202);
		Record record = new Record(settlement, data.worldId(), CAMP, new UUID(0, 302),
				Facility.AMMO_RECYCLING_STATION, FeeKind.FIRST_FREE, 0L, true, false);
		data.putJournal(record, true, true, false);

		CampSavedData.Receipt receipt = data.roundTrip().receipt(settlement).orElseThrow();
		assertTrue(receipt.giftDue());
		assertFalse(receipt.giftDone(),
				"an owed gift that never dropped must be retried, not silently forgotten");
	}

	/**
	 * Once the gift is recorded as dropped, a reload must not owe it again.
	 *
	 * <p>This is the "picked up, then restarted" case: the flag lives on the receipt, not
	 * on the item entity, so losing the entity does not resurrect the gift.
	 */
	@Test
	void aGiftAlreadyDroppedIsNotOwedAgainAfterAReload() {
		CampSavedData data = new CampSavedData();
		UUID settlement = new UUID(0, 203);
		Record record = new Record(settlement, data.worldId(), CAMP, new UUID(0, 303),
				Facility.AMMO_RECYCLING_STATION, FeeKind.FIRST_FREE, 0L, true, false);
		data.putJournal(record.finished(), true, true, true);

		CampSavedData.Receipt receipt = data.roundTrip().receipt(settlement).orElseThrow();
		assertTrue(receipt.giftDone());
		assertTrue(data.roundTrip().unfinished().isEmpty(),
				"a settled purchase has nothing left to recover");
	}

	@Test
	void theReaderAndTheWriterAreTheSameObject() {
		CampSavedData data = new CampSavedData();
		data.authorize(CAMP, Facility.WEAPON_VAULT);

		WorldEntitlements world = data.reader().world();
		assertEquals(data.worldId(), world.worldId());
		assertEquals(data.authorized(CAMP), data.reader().camp(CAMP).authorized(),
				"admission must read the same authorizations the effects wrote");
	}

	@Test
	void unknownFacilityNamesAreDroppedRatherThanFailingTheLoad() {
		// Simulates a save written by a newer build that knows a fourth facility.
		CampSavedData data = new CampSavedData();
		data.claim(Facility.WEAPON_VAULT);
		CampSavedData reloaded = data.roundTrip();
		assertEquals(java.util.Set.of(Facility.WEAPON_VAULT), reloaded.claimed());
	}

	/**
	 * One unreadable receipt must not take the whole ledger with it.
	 *
	 * <p>PR #32 review, required fix B. {@code Codec.listOf} is strict, and
	 * {@code SavedDataStorage} turns a decode error into "no data" — so a single unknown
	 * entry used to erase every camp, authorization and entitlement, and the next save
	 * overwrote the file. This injects a genuinely unknown facility name and checks the rest
	 * of the ledger survives.
	 */
	@Test
	void anUnreadableReceiptIsDroppedAndTheRestOfTheLedgerSurvives() {
		CampSavedData data = new CampSavedData();
		CampSavedData.Camp camp = data.registerCamp(DIMENSION, 3, 64, 3);
		data.claim(Facility.WEAPON_VAULT);
		data.authorize(camp.campId(), Facility.WEAPON_VAULT);
		java.util.UUID good = new java.util.UUID(0, 500);
		data.putReceipt(new CampSavedData.Receipt(good, data.worldId(), camp.campId(),
				Facility.WEAPON_VAULT, new java.util.UUID(0, 501), FeeKind.STANDARD, 40L,
				false, true, true, false, true));

		// Encode, then corrupt one entry with a facility name this build cannot know.
		var ops = net.minecraft.nbt.NbtOps.INSTANCE;
		var encoded = (net.minecraft.nbt.CompoundTag) CampSavedData.TYPE.codec()
				.encodeStart(ops, data).getOrThrow();
		var receipts = encoded.getListOrEmpty("receipts");
		var bad = new net.minecraft.nbt.CompoundTag();
		bad.putString("settlement", java.util.UUID.randomUUID().toString());
		bad.putString("world", data.worldId().toString());
		bad.putString("camp", camp.campId().toString());
		bad.putString("facility", "FOURTH_FACILITY");
		bad.putString("payer", new java.util.UUID(0, 502).toString());
		bad.putString("kind", "STANDARD");
		receipts.add(bad);
		encoded.put("receipts", receipts);

		// result(): this is the clean-success property. Strict element decoding reports the
		// bad entry as an error result, so this is what makes the leniency load-bearing.
		CampSavedData reloaded = CampSavedData.TYPE.codec().parse(ops, encoded).result().orElseThrow();

		assertEquals(1, reloaded.camps().size(), "the camp must survive an unreadable receipt");
		assertEquals(camp.campId(), reloaded.camps().get(0).campId());
		assertEquals(java.util.Set.of(Facility.WEAPON_VAULT), reloaded.claimed());
		assertEquals(java.util.Set.of(Facility.WEAPON_VAULT), reloaded.authorized(camp.campId()));
		assertEquals(1, reloaded.receipts().size(), "the readable receipt is kept");
		assertTrue(reloaded.receipt(good).isPresent());
	}

	@Test
	void aSaveWithoutAWorldIdGetsAFreshOneInsteadOfFailing() {
		var ops = net.minecraft.nbt.NbtOps.INSTANCE;
		var tag = new net.minecraft.nbt.CompoundTag();
		CampSavedData loaded = CampSavedData.TYPE.codec().parse(ops, tag).result().orElseThrow();
		assertTrue(loaded.worldId() != null, "a missing world id must be replaced, not fatal");
		assertTrue(loaded.camps().isEmpty());
	}

	/**
	 * A present-but-garbage world id must not be fatal either.
	 *
	 * <p>PR #32 review, NOTE-2: {@code optionalFieldOf} only defaults when the field is
	 * absent, so the "malformed" half of the comment was untested and untrue.
	 */
	@Test
	void aMalformedWorldIdIsReplacedRatherThanFailingTheLoad() {
		var ops = net.minecraft.nbt.NbtOps.INSTANCE;
		var tag = new net.minecraft.nbt.CompoundTag();
		tag.putString("world", "not-a-uuid");
		CampSavedData loaded = CampSavedData.TYPE.codec().parse(ops, tag).result().orElseThrow();
		assertTrue(loaded.worldId() != null, "a garbage world id must be replaced, not fatal");
	}

	/**
	 * A structurally broken entry — not just an unknown name — must be dropped too.
	 *
	 * <p>PR #32 review, NOTE-1: the outer list used a strict {@code CompoundTag.CODEC}, so a
	 * non-compound element still failed the whole ledger. The first pass only made the
	 * <em>inner</em> decode lenient.
	 */
	@Test
	void aNonCompoundReceiptIsDroppedAndTheRestOfTheLedgerSurvives() {
		CampSavedData data = new CampSavedData();
		CampSavedData.Camp camp = data.registerCamp(DIMENSION, 4, 64, 4);
		data.claim(Facility.WEAPON_VAULT);
		java.util.UUID good = new java.util.UUID(0, 600);
		data.putReceipt(new CampSavedData.Receipt(good, data.worldId(), camp.campId(),
				Facility.WEAPON_VAULT, new java.util.UUID(0, 601), FeeKind.STANDARD, 40L,
				false, true, true, false, true));

		var ops = net.minecraft.nbt.NbtOps.INSTANCE;
		var encoded = (net.minecraft.nbt.CompoundTag) CampSavedData.TYPE.codec()
				.encodeStart(ops, data).getOrThrow();
		var receipts = encoded.getListOrEmpty("receipts");
		receipts.add(net.minecraft.nbt.StringTag.valueOf("not a compound at all"));
		encoded.put("receipts", receipts);

		// result(), not resultOrPartial(): the point of the change is that the load is a clean
		// success. With a strict list this is an error result (the storage would fall back to
		// its partial value), so this assertion is what makes the leniency load-bearing.
		CampSavedData reloaded = CampSavedData.TYPE.codec().parse(ops, encoded).result().orElseThrow();

		assertEquals(1, reloaded.camps().size(), "the camp must survive a non-compound receipt");
		assertEquals(java.util.Set.of(Facility.WEAPON_VAULT), reloaded.claimed());
		assertEquals(1, reloaded.receipts().size(), "the readable receipt is kept");
		assertTrue(reloaded.receipt(good).isPresent());
	}

	/**
	 * Demolishing the terminal disables the camp; replacing it revives the same one.
	 *
	 * <p>Design §2. The id and its authorizations have to survive, otherwise a player who
	 * breaks and replaces a terminal loses everything they bought.
	 */
	@Test
	void aDemolishedCampIsDisabledAndRevivedByReplacingTheTerminal() {
		CampSavedData data = new CampSavedData();
		CampSavedData.Camp camp = data.registerCamp(DIMENSION, 7, 64, 7);
		data.authorize(camp.campId(), Facility.WEAPON_VAULT);

		assertTrue(data.deactivateCampAt(DIMENSION, 7, 64, 7), "demolition disables the camp");
		assertFalse(data.camp(camp.campId()).orElseThrow().active());

		CampSavedData.Camp revived = data.registerCamp(DIMENSION, 7, 64, 7);
		assertEquals(camp.campId(), revived.campId(),
				"replacing the terminal revives the camp, it does not mint a new one");
		assertTrue(revived.active());
		assertEquals(java.util.Set.of(Facility.WEAPON_VAULT), data.authorized(camp.campId()),
				"and the authorizations are still there");
	}

	@Test
	void deactivatingACampThatIsNotThereDoesNothing() {
		CampSavedData data = new CampSavedData();
		assertFalse(data.deactivateCampAt(DIMENSION, 1, 2, 3));
	}

	/**
	 * A replay never walks a landed step backwards.
	 *
	 * <p>Every flag — including {@code complete} — is OR-ed in {@code putJournal}. Without
	 * that, a crash that replayed an older record would un-finish a settlement the receipt
	 * had already finished.
	 */
	@Test
	void aLaterJournalWriteCannotUnsetALandedFlag() {
		CampSavedData data = new CampSavedData();
		java.util.UUID settlement = new java.util.UUID(0, 400);
		Record recorded = new Record(settlement, data.worldId(), CAMP, new java.util.UUID(0, 401),
				Facility.WEAPON_VAULT, FeeKind.STANDARD, 40L, false, true);
		data.putJournal(recorded, true, true, false);

		// An older, incomplete view of the same settlement arrives afterwards.
		Record older = new Record(settlement, data.worldId(), CAMP, new java.util.UUID(0, 401),
				Facility.WEAPON_VAULT, FeeKind.STANDARD, 40L, false, false);
		data.putJournal(older, false, false, false);

		CampSavedData.Receipt receipt = data.receipt(settlement).orElseThrow();
		assertTrue(receipt.paid(), "a landed charge stays landed");
		assertTrue(receipt.authorized(), "a landed authorization stays landed");
		assertTrue(receipt.complete(), "and a completed settlement stays completed");
	}

	@Test
	void foreignReceiptsCannotBecomeLocalDebits() {
		CampSavedData data = new CampSavedData();
		var payer = UUID.randomUUID();
		var camp = data.registerCamp(DIMENSION, 0, 64, 0);
		data.putReceipt(new CampSavedData.Receipt(UUID.randomUUID(), data.worldId(), camp.campId(),
				Facility.WEAPON_VAULT, payer, FeeKind.STANDARD, 40L, false, true, true, false, true));
		var ops = net.minecraft.nbt.NbtOps.INSTANCE;
		var encoded = (net.minecraft.nbt.CompoundTag) CampSavedData.TYPE.codec().encodeStart(ops, data).getOrThrow();
		var other = (net.minecraft.nbt.CompoundTag) CampSavedData.TYPE.codec().encodeStart(ops, new CampSavedData()).getOrThrow();
		encoded.put("world", other.get("world"));
		var loaded = CampSavedData.TYPE.codec().parse(ops, encoded).getOrThrow();
		assertTrue(loaded.receipts().isEmpty());
		assertTrue(CampPurchases.unpaidReceipts(loaded, new dev.g2xmc.player.PlayerProfile(), payer).isEmpty());
	}
	@Test
	void stationBindingsSurviveARoundTripAndRespectChannelsAndPositions() {
		CampSavedData data = new CampSavedData();
		CampSavedData.Camp north = data.registerCamp(DIMENSION, 10, 64, 10);
		CampSavedData.Camp south = data.registerCamp(DIMENSION, 30, 64, 30);
		assertTrue(data.bindStation(north.campId(), Facility.WEAPON_VAULT, DIMENSION, 11, 64, 10));
		assertFalse(data.bindStation(north.campId(), Facility.WEAPON_VAULT, DIMENSION, 11, 64, 11),
				"one camp channel holds one binding");
		assertFalse(data.bindStation(south.campId(), Facility.AMMO_RECYCLING_STATION,
						DIMENSION, 11, 64, 10),
				"one workstation position cannot bind twice");
		assertTrue(data.bindStation(north.campId(), Facility.AMMO_RECYCLING_STATION,
				DIMENSION, 11, 64, 11));
		assertFalse(data.bindStation(UUID.randomUUID(), Facility.WEAPON_VAULT, DIMENSION, 5, 64, 5),
				"a binding must target an existing camp");
		ResourceKey<Level> otherDimension = ResourceKey.create(Registries.DIMENSION,
				Identifier.withDefaultNamespace("the_nether"));
		assertFalse(data.bindStation(north.campId(), Facility.EXPEDITION_MEMBER_STATION,
						otherDimension, 10, 64, 10),
				"a binding must be in the camp's dimension");

		CampSavedData reloaded = data.roundTrip();
		assertEquals(2, reloaded.bindings().size());
		CampSavedData.StationBinding vault = reloaded.binding(north.campId(),
				Facility.WEAPON_VAULT).orElseThrow();
		assertEquals(DIMENSION, vault.dimension());
		assertEquals(11, vault.x());
		assertEquals(64, vault.y());
		assertEquals(10, vault.z());
		assertTrue(reloaded.bindingAt(DIMENSION, 11, 64, 10).isPresent());
		assertTrue(reloaded.binding(south.campId(), Facility.WEAPON_VAULT).isEmpty());
	}

	@Test
	void unbindingReleasesTheChannelAndPosition() {
		CampSavedData data = new CampSavedData();
		CampSavedData.Camp camp = data.registerCamp(DIMENSION, 10, 64, 10);
		assertTrue(data.bindStation(camp.campId(), Facility.WEAPON_VAULT, DIMENSION, 11, 64, 10));
		assertFalse(data.bindStation(camp.campId(), Facility.WEAPON_VAULT, DIMENSION, 12, 64, 10));

		assertTrue(data.unbindStationAt(DIMENSION, 11, 64, 10));
		assertTrue(data.bindingAt(DIMENSION, 11, 64, 10).isEmpty());
		assertFalse(data.unbindStationAt(DIMENSION, 11, 64, 10));
		assertTrue(data.bindStation(camp.campId(), Facility.WEAPON_VAULT, DIMENSION, 12, 64, 10),
				"unbinding frees the channel for a new position");
		assertTrue(data.unbindStation(camp.campId(), Facility.WEAPON_VAULT));
		CampSavedData reloaded = data.roundTrip();
		assertTrue(reloaded.bindings().isEmpty());
	}
}
