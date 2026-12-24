package dev.g2xmc.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;

class GunStateArmoryTest {
	@Test
	void createProducesDebugEmptyGunAndValidatesModel() {
		GunState gun = GunState.create("ar");
		assertFalse(gun.isEmpty());
		assertNotNull(gun.id());
		assertEquals("ar", gun.model());
		assertEquals(GunState.Origin.DEBUG, gun.origin());
		assertEquals("ar", gun.definition().id());
		assertEquals(0, gun.magazine());
		assertTrue(gun.reserve().isEmpty());

		GunState searched = GunState.create("light_pistol", GunState.Origin.SEARCH);
		assertEquals(GunState.Origin.SEARCH, searched.origin());
		assertThrows(IllegalArgumentException.class, () -> GunState.create("no_such_gun"));
	}

	@Test
	void standaloneValuesAndCopyAreSnapshots() {
		GunState gun = GunState.create("light_pistol", GunState.Origin.SEARCH);
		gun.setMagazine(6);
		gun.setReserve(AmmoReserve.EMPTY.withCount(AmmoKind.DEF, 14));
		assertEquals(6, gun.magazine());
		assertEquals(14, gun.reserve().count(AmmoKind.DEF));

		GunState snapshot = gun.copy();
		assertEquals(gun.id(), snapshot.id());
		assertEquals(6, snapshot.magazine());
		assertEquals(14, snapshot.reserve().count(AmmoKind.DEF));
		snapshot.setMagazine(1);
		snapshot.setReserve(AmmoReserve.EMPTY.withCount(AmmoKind.DEF, 3));
		assertEquals(6, gun.magazine());
		assertEquals(14, gun.reserve().count(AmmoKind.DEF));
		assertSame(GunState.EMPTY, GunState.EMPTY.copy());
	}

	@Test
	void emptyGunIsImmutableAndHasNoIdentity() {
		assertTrue(GunState.EMPTY.isEmpty());
		assertEquals("", GunState.EMPTY.model());
		assertEquals(0, GunState.EMPTY.magazine());
		assertTrue(GunState.EMPTY.reserve().isEmpty());
		assertTrue(GunState.EMPTY.attachments().isEmpty());
		assertThrows(UnsupportedOperationException.class, () -> GunState.EMPTY.setMagazine(1));
		assertThrows(UnsupportedOperationException.class, () -> GunState.EMPTY.setReserve(AmmoReserve.EMPTY));
		assertThrows(UnsupportedOperationException.class,
				() -> GunState.EMPTY.setAttachments(WeaponAttachments.EMPTY));
		assertThrows(UnsupportedOperationException.class,
				() -> GunState.EMPTY.setParts(GunState.EMPTY.parts()));
	}

	@Test
	void armoryAddFindRemoveClaimedAndOrder() {
		WeaponLoadout loadout = WeaponLoadout.empty();
		Armory armory = loadout.armory();
		assertFalse(armory.claimed());
		armory.markClaimed();
		assertTrue(armory.claimed());

		GunState first = GunState.create("ar");
		GunState second = GunState.create("smg");
		armory.add(first);
		armory.add(second);
		assertEquals(2, armory.guns().size());
		assertSame(first, armory.guns().get(0));
		assertSame(second, armory.find(second.id()));
		assertSame(GunState.EMPTY, armory.find(UUID.randomUUID()));

		loadout.equip(0, first);
		assertFalse(loadout.get(0).isEmpty());
		armory.remove(first.id());
		assertTrue(loadout.get(0).isEmpty());
		assertSame(GunState.EMPTY, armory.find(first.id()));
		assertEquals(1, armory.guns().size());
	}

	@Test
	void equipMovesWithoutCopyingAndAdoptsPendingValues() {
		WeaponLoadout loadout = WeaponLoadout.empty();
		GunState gun = GunState.create("ar", GunState.Origin.SEARCH);
		gun.setMagazine(5);
		gun.setReserve(AmmoReserve.EMPTY.withCount(AmmoKind.DEF, 18));
		loadout.equip(0, gun);
		assertSame(gun, loadout.get(0));
		assertSame(gun, loadout.armory().find(gun.id()));
		assertEquals(5, gun.magazine());
		assertEquals(18, gun.reserve().count(AmmoKind.DEF));
		assertEquals(0, loadout.slotOf(gun.id()));

		loadout.equip(1, gun);
		assertTrue(loadout.get(0).isEmpty());
		assertSame(gun, loadout.get(1));
		assertEquals(5, gun.magazine());
		assertEquals(1, loadout.slotOf(gun.id()));
		assertEquals(1, loadout.armory().guns().size());
	}

	@Test
	void storeReturnsFiniteMagazineToSharedModelReserve() {
		WeaponLoadout loadout = WeaponLoadout.empty();
		GunState gun = GunState.create("light_pistol");
		gun.setMagazine(7);
		gun.setReserve(AmmoReserve.EMPTY.withCount(AmmoKind.DEF, 18));
		loadout.equip(0, gun);
		assertEquals(7, gun.magazine());
		assertEquals(18, gun.reserve().count(AmmoKind.DEF));

		loadout.store(0);
		assertTrue(loadout.get(0).isEmpty());
		assertSame(gun, loadout.armory().find(gun.id()));
		assertEquals(0, gun.magazine());
		assertEquals(25, gun.reserve().count(AmmoKind.DEF));

		GunState sameModel = GunState.create("light_pistol");
		loadout.equip(1, sameModel);
		sameModel.setMagazine(5);
		loadout.store(1);
		assertEquals(30, gun.reserve().count(AmmoKind.DEF));
		assertEquals(30, sameModel.reserve().count(AmmoKind.DEF));
	}

	@Test
	void storeNeverConvertsUnlimitedRoundsIntoFiniteReserve() {
		WeaponLoadout side = WeaponLoadout.empty();
		GunState sideGun = GunState.create("light_pistol");
		sideGun.setMagazine(7);
		sideGun.setReserve(AmmoReserve.EMPTY.withCount(AmmoKind.DEF, 18));
		side.equip(WeaponLoadout.SIDEARM, sideGun);
		side.store(WeaponLoadout.SIDEARM);
		assertEquals(0, sideGun.magazine());
		assertEquals(18, sideGun.reserve().count(AmmoKind.DEF));

		WeaponLoadout main = WeaponLoadout.empty();
		GunState heavy = GunState.create("pistol_heavy");
		heavy.setMagazine(4);
		main.equip(0, heavy);
		main.store(0);
		assertEquals(0, heavy.magazine());
		assertEquals(0, heavy.reserve().count(AmmoKind.DEF));
	}

	@Test
	void withAndWithMeleeDoNotMutateTheSourceLoadout() {
		WeaponLoadout base = WeaponLoadout.empty();
		GunState gun = GunState.create("ar");
		gun.setMagazine(3);
		WeaponLoadout first = base.with(0, gun);
		assertTrue(base.get(0).isEmpty());
		assertFalse(first.get(0).isEmpty());
		assertEquals(gun.id(), first.get(0).id());
		assertEquals(3, first.get(0).magazine());

		GunState secondGun = GunState.create("light_pistol");
		WeaponLoadout second = first.with(1, secondGun);
		assertTrue(first.get(1).isEmpty());
		assertEquals(2, second.armory().guns().size());
		assertEquals(first.get(0).id(), second.get(0).id());

		WeaponLoadout meleeCopy = second.withMelee(net.minecraft.world.item.ItemStack.EMPTY);
		assertEquals(second.get(0).id(), meleeCopy.get(0).id());
		assertEquals(second.get(1).id(), meleeCopy.get(1).id());
	}

	@Test
	void codecRoundTripsSameModelGunsAttachmentsSlotsAndSharedReserve() {
		WeaponLoadout loadout = WeaponLoadout.empty();
		GunState a = GunState.create("light_pistol", GunState.Origin.SEARCH);
		a.setAttachments(WeaponAttachments.EMPTY
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id()));
		a.setReserve(AmmoReserve.EMPTY.withCount(AmmoKind.DEF, 20));
		GunState b = GunState.create("light_pistol", GunState.Origin.SEARCH);
		b.setAttachments(WeaponAttachments.EMPTY
				.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id()));
		loadout.equip(0, a);
		loadout.equip(1, b);
		loadout.get(0).setMagazine(5);
		loadout.get(1).setMagazine(7);
		loadout.armory().markClaimed();

		JsonElement encoded = WeaponLoadout.CODEC.encodeStart(JsonOps.INSTANCE, loadout).getOrThrow();
		JsonObject root = encoded.getAsJsonObject();
		JsonObject firstGun = root.getAsJsonObject("armory").getAsJsonArray("guns")
				.get(0).getAsJsonObject();
		assertFalse(firstGun.has("magazine"), "saved gun must not contain a magazine");
		assertFalse(firstGun.has("reserve"), "saved gun must not contain a reserve");

		WeaponLoadout decoded = WeaponLoadout.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
		assertEquals(a.id(), decoded.get(0).id());
		assertEquals(b.id(), decoded.get(1).id());
		assertEquals(a.attachments(), decoded.get(0).attachments());
		assertEquals(b.attachments(), decoded.get(1).attachments());
		assertEquals(5, decoded.get(0).magazine());
		assertEquals(7, decoded.get(1).magazine());
		assertEquals(20, decoded.get(0).reserve().count(AmmoKind.DEF));
		assertEquals(20, decoded.get(1).reserve().count(AmmoKind.DEF));
		assertTrue(decoded.armory().claimed());
		assertEquals(2, decoded.armory().guns().size());
		assertEquals(0, decoded.slotOf(a.id()));
		assertEquals(1, decoded.slotOf(b.id()));
	}

	@Test
	void codecPreservesUnknownFieldsAndRejectsInvalidReferences() {
		JsonElement unknown = JsonParser.parseString("""
				{"slots": [], "future_sight": {"zoom": 4}}
				""");
		WeaponLoadout decoded = WeaponLoadout.CODEC.parse(JsonOps.INSTANCE, unknown).getOrThrow();
		assertTrue(decoded.unknownFieldNames().contains("future_sight"));
		WeaponLoadout changed = decoded.with(0, GunState.EMPTY);
		JsonObject saved = WeaponLoadout.CODEC.encodeStart(JsonOps.INSTANCE, changed)
				.getOrThrow().getAsJsonObject();
		assertEquals(4, saved.getAsJsonObject("future_sight").get("zoom").getAsInt());

		String duplicate = """
				{"armory":{"guns":[
				 {"id":"00000000-0000-0000-0000-000000000001","model":"ar","origin":"SEARCH"}
				]},"slots":[
				 "00000000-0000-0000-0000-000000000001",
				 "00000000-0000-0000-0000-000000000001",
				 ""
				]}
				""";
		assertTrue(WeaponLoadout.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(duplicate))
				.error().isPresent(), "one gun must not occupy two slots");

		String unknownRef = """
				{"armory":{"guns":[
				 {"id":"00000000-0000-0000-0000-000000000001","model":"ar","origin":"SEARCH"}
				]},"slots":[
				 "00000000-0000-0000-0000-000000000002"
				]}
				""";
		assertTrue(WeaponLoadout.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(unknownRef))
				.error().isPresent(), "an unknown gun reference must be rejected");
	}

	@Test
	void withMovingAcrossTheSidearmBoundaryDoesNotConvertUnlimitedRounds() {
		WeaponLoadout base = WeaponLoadout.empty();
		GunState sidearm = GunState.create("light_pistol");
		sidearm.setMagazine(7);
		WeaponLoadout sidearmLoadout = base.with(WeaponLoadout.SIDEARM, sidearm);
		assertEquals(7, sidearmLoadout.get(WeaponLoadout.SIDEARM).magazine());

		WeaponLoadout movedToMain = sidearmLoadout.with(0, sidearmLoadout.get(WeaponLoadout.SIDEARM));
		assertTrue(movedToMain.get(WeaponLoadout.SIDEARM).isEmpty());
		assertEquals(0, movedToMain.get(0).magazine(),
				"unlimited sidearm rounds must not become finite main-slot rounds");
		assertEquals(0, movedToMain.get(0).reserve().count(AmmoKind.DEF),
				"moving out of the sidearm must not mint reserve rounds");

		WeaponLoadout mainLoadout = WeaponLoadout.empty();
		GunState rifle = GunState.create("ar");
		rifle.setMagazine(8);
		rifle.setReserve(AmmoReserve.EMPTY.withCount(AmmoKind.DEF, 5));
		mainLoadout = mainLoadout.with(0, rifle);
		WeaponLoadout movedToSidearm = mainLoadout.with(WeaponLoadout.SIDEARM,
				mainLoadout.get(0));
		assertEquals(0, movedToSidearm.get(WeaponLoadout.SIDEARM).magazine(),
				"finite main rounds must not stay loaded in the unlimited sidearm slot");
		assertTrue(movedToSidearm.get(0).isEmpty());
		assertEquals(13, movedToSidearm.get(WeaponLoadout.SIDEARM).reserve().count(AmmoKind.DEF),
				"the 8 displaced main rounds must return to the shared reserve");
	}
}
