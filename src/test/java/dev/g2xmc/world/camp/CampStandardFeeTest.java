package dev.g2xmc.world.camp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityAuthorization.FeeKind;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * M2 camp standard fee compatibility.
 *
 * <p>The price lives in the world ledger. Old saves have no {@code standard_fee}
 * field and keep the historical trial price of 40; a configured price (53 here)
 * survives the real NBT codec, invalid prices are rejected, and receipts that do
 * not match the loaded price are dropped instead of becoming debits.
 */
class CampStandardFeeTest {
	@Test
	void configOnlySeedsNewLedgers() {
		assertEquals(40, dev.g2xmc.config.ServerConfig.DEFAULTS.initialCampFee());
		var custom = dev.g2xmc.config.ServerConfig.parse("{\"camp\":{\"standardFee\":98303}}");
		assertEquals(98303, custom.initialCampFee());
		assertEquals(98303L, parse(tagWithFee(98303)).roundTrip().standardFee());
	}

	private static final UUID PAYER = new UUID(0, 300);
	private static final ResourceKey<Level> DIMENSION =
			ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("overworld"));

	private static CompoundTag tagWithFee(long fee) {
		CompoundTag tag = new CompoundTag();
		tag.putLong("standard_fee", fee);
		return tag;
	}

	private static CampSavedData parse(CompoundTag tag) {
		return CampSavedData.TYPE.codec().parse(NbtOps.INSTANCE, tag).result().orElseThrow();
	}

	private static CompoundTag encode(CampSavedData data) {
		return (CompoundTag) CampSavedData.TYPE.codec()
				.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
	}

	@Test
	void aStandardFeeOf53SurvivesASaveRoundTrip() {
		CampSavedData data = parse(tagWithFee(53L));
		assertEquals(53L, data.standardFee(), "the loaded price is the configured price");

		CampSavedData reloaded = data.roundTrip();
		assertEquals(53L, reloaded.standardFee(), "a non-default price must survive a reload");
		assertNotNull(encode(data).get("standard_fee"),
				"a non-default price is written to the save");
	}

	@Test
	void anOldSaveWithoutStandardFeeDefaultsTo40() {
		CampSavedData old = parse(new CompoundTag());
		assertEquals(40L, old.standardFee(), "old saves keep the historical trial price");
		assertNull(encode(old).get("standard_fee"), "the default price is not written");
		assertEquals(40L, old.roundTrip().standardFee(),
				"reloading an old save keeps the default price");
	}

	@Test
	void anOldSaveWithA40ReceiptStillLoads() {
		CampSavedData old = new CampSavedData();
		CampSavedData.Camp camp = old.registerCamp(DIMENSION, 10, 64, -20);
		UUID settlement = new UUID(0, 400);
		old.putReceipt(new CampSavedData.Receipt(settlement, old.worldId(), camp.campId(),
				Facility.WEAPON_VAULT, PAYER, FeeKind.STANDARD, 40L,
				false, true, true, false, true));

		CompoundTag encoded = encode(old);
		assertNull(encoded.get("standard_fee"), "a default ledger has no standard_fee field");

		CampSavedData reloaded = parse(encoded);
		assertEquals(40L, reloaded.standardFee());
		assertEquals(40L, reloaded.receipt(settlement).orElseThrow().fee(),
				"the historical 40-credit receipt must remain readable");
	}

	@Test
	void zeroAndNegativeStandardFeesAreRejected() {
		for (long bad : new long[] { 0L, -1L, Long.MIN_VALUE, (long) Integer.MAX_VALUE + 1L }) {
			assertTrue(CampSavedData.TYPE.codec()
							.parse(NbtOps.INSTANCE, tagWithFee(bad)).result().isEmpty(),
					"standard_fee " + bad + " must be rejected");
		}
	}

	@Test
	void receiptsWithTheWrongAmountAreDroppedWhenTheStandardFeeIs53() {
		CampSavedData data = parse(tagWithFee(53L));
		UUID camp = new UUID(0, 100);
		UUID wrongOldPrice = new UUID(0, 500);
		UUID wrongZero = new UUID(0, 501);
		UUID correct = new UUID(0, 502);
		UUID free = new UUID(0, 503);

		data.putReceipt(new CampSavedData.Receipt(wrongOldPrice, data.worldId(), camp,
				Facility.WEAPON_VAULT, PAYER, FeeKind.STANDARD, 40L,
				false, true, true, false, true));
		data.putReceipt(new CampSavedData.Receipt(wrongZero, data.worldId(), camp,
				Facility.WEAPON_VAULT, PAYER, FeeKind.STANDARD, 0L,
				false, true, true, false, true));
		data.putReceipt(new CampSavedData.Receipt(correct, data.worldId(), camp,
				Facility.WEAPON_VAULT, PAYER, FeeKind.STANDARD, 53L,
				false, true, true, false, true));
		data.putReceipt(new CampSavedData.Receipt(free, data.worldId(), camp,
				Facility.AMMO_RECYCLING_STATION, PAYER, FeeKind.FIRST_FREE, 0L,
				true, true, true, false, true));

		CampSavedData reloaded = data.roundTrip();

		assertTrue(reloaded.receipt(wrongOldPrice).isEmpty(),
				"a receipt priced at the old 40 is wrong at 53");
		assertTrue(reloaded.receipt(wrongZero).isEmpty(),
				"zero is not the standard price at 53");
		assertEquals(53L, reloaded.receipt(correct).orElseThrow().fee(),
				"the 53-credit receipt is kept");
		assertEquals(0L, reloaded.receipt(free).orElseThrow().fee(),
				"first-free receipts stay at zero");
		assertEquals(2, reloaded.receipts().size());
	}
}
