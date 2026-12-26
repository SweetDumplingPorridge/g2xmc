package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.combat.AmmoKind;
import dev.g2xmc.combat.AmmoReserve;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

class ProfileCodecTest {
	@Test
	void characterStateRoundTrips() {
		CharacterState state = new CharacterState();
		state.level = 12;
		state.exp = 34.5;
		state.skillPoints = 3;
		state.statePoints = 2;
		state.stats.put("vit", 4);
		state.skills.put("wind_dash", 1);

		var json = CharacterState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
		CharacterState decoded = CharacterState.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

		assertEquals(state.level, decoded.level);
		assertEquals(state.exp, decoded.exp);
		assertEquals(3, decoded.skillPoints);
		assertEquals(4, decoded.stat("vit"));
		assertEquals(1, decoded.skillLevel("wind_dash"));
	}

	@Test
	void profileFillsEveryCharacter() {
		PlayerProfile profile = new PlayerProfile();
		profile.ensureDefaults();

		assertEquals(6, profile.characters.size(), "all six original characters are defined in data");
		assertEquals("aya", profile.active);
	}

	@Test
	void freshCharactersStartWithTwoStatAndTwoSkillPoints() {
		PlayerProfile profile = new PlayerProfile();
		profile.ensureDefaults();

		CharacterState aya = profile.of("aya");
		// The 2 starting stat points are part of the 42 in the 282 stat budget
		// (DECISIONS D46); the 2 skill points unlock both starting skills.
		assertEquals(PlayerProfile.INITIAL_STAT_POINTS, aya.statePoints);
		assertEquals(2, aya.statePoints);
		assertEquals(2, aya.skillPoints);
	}

	@Test
	void campVisitedDefaultsFalseAndRoundTrips() {
		PlayerProfile beforeCamp = PlayerProfile.CODEC.parse(JsonOps.INSTANCE,
				JsonParser.parseString("{\"schema\": 4, \"active\": \"aya\"}")).getOrThrow();
		assertFalse(beforeCamp.campVisited, "a save without camp_visited must start before the first camp");

		PlayerProfile profile = new PlayerProfile();
		profile.ensureDefaults();
		profile.campVisited = true;
		var json = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, profile).getOrThrow();
		assertTrue(PlayerProfile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().campVisited,
				"campVisited must survive a JSON save");
		var tag = PlayerProfile.CODEC.encodeStart(NbtOps.INSTANCE, profile).getOrThrow();
		assertTrue(PlayerProfile.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow().campVisited,
				"campVisited must survive an NBT save");
	}

	@Test
	void aNewerSchemaKeepsItsFieldsAndNumber() {
		// Simulates a save written by a future build: one schema above this build,
		// an unknown top-level field and an unknown per-character field. Loading it
		// in this build, then saving again, must not erase what we do not understand.
		var json = JsonParser.parseString("""
				{
				  "schema": %d,
				  "active": "ten",
				  "credits": 77,
				  "future_bank": {"interest": 1.5},
				  "characters": {"ten": {"level": 4, "future_node": 9}}
				}
				""".formatted(PlayerProfile.SCHEMA + 1));
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

		assertEquals(PlayerProfile.SCHEMA + 1, decoded.schemaVersion, "the schema number of a newer save must be kept");
		assertEquals(4, decoded.of("ten").level, "known fields must still load");

		JsonObject reencoded = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, decoded).getOrThrow()
				.getAsJsonObject();
		assertEquals(PlayerProfile.SCHEMA + 1, reencoded.get("schema").getAsInt(), "saving must not downgrade the schema number");
		assertTrue(reencoded.has("future_bank"), "an unknown top-level field must survive a save");
		assertEquals(9, reencoded.getAsJsonObject("characters").getAsJsonObject("ten")
				.get("future_node").getAsInt(), "an unknown per-character field must survive a save");
	}

	@Test
	void versionOneSaveLoadsAndIsUpgradedOnSave() {
		// A version-1 save predates the combat-mode loadout field entirely.
		var json = JsonParser.parseString("""
				{"schema": 1, "active": "ten", "characters": {"ten": {"level": 5, "stats": {"vit": 3}}}}
				""");
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

		assertEquals(5, decoded.of("ten").level, "the v1 payload must load unchanged");
		assertEquals(3, decoded.of("ten").stat("vit"));
		for (int slot = 0; slot < WeaponLoadout.SIZE; slot++) {
			assertTrue(decoded.loadout.get(slot).isEmpty(), "a v1 save has no weapon in slot " + slot);
		}
		assertFalse(decoded.foreign(), "a v1 save is older, not newer, than this build");
		// After this build saves, the file uses the current format, so the number moves
		// forward; leaving it at 1 would make every later load redo the same migration.
		assertEquals(PlayerProfile.SCHEMA, decoded.schemaVersion);

		// And the upgraded save still carries the payload: nothing was lost on the
		// way through the schema bump.
		JsonElement reencoded = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, decoded).getOrThrow();
		PlayerProfile reloaded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, reencoded).getOrThrow();
		assertEquals(PlayerProfile.SCHEMA, reloaded.schemaVersion);
		assertEquals(5, reloaded.of("ten").level);
		assertEquals(3, reloaded.of("ten").stat("vit"));
	}

	@Test
	void unversionedProfileLoadsAndWritesTheCurrentSchema() {
		var json = JsonParser.parseString("""
				{"active": "ten", "credits": 77, "characters": {"ten": {"level": 5}}}
				""");
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

		assertFalse(decoded.foreign());
		assertEquals(PlayerProfile.SCHEMA, decoded.schemaVersion);
		assertEquals("ten", decoded.active);
		assertEquals(77L, decoded.credits);
		assertEquals(5, decoded.of("ten").level);

		JsonObject reencoded = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, decoded).getOrThrow()
				.getAsJsonObject();
		assertEquals(PlayerProfile.SCHEMA, reencoded.get("schema").getAsInt());
		assertEquals(77L, reencoded.get("credits").getAsLong());
		assertEquals(5, reencoded.getAsJsonObject("characters").getAsJsonObject("ten")
				.get("level").getAsInt());
	}

	@Test
	void unknownFieldsCannotShadowKnownOnes() {
		// A known field must always be written from live state, even when the loaded
		// payload also carried something under that name in a preserved block.
		PlayerProfile profile = new PlayerProfile();
		profile.ensureDefaults();
		profile.credits = 42;

		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE,
				PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, profile).getOrThrow()).getOrThrow();
		decoded.credits = 99;

		JsonObject reencoded = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, decoded).getOrThrow()
				.getAsJsonObject();
		assertEquals(99, reencoded.get("credits").getAsLong(), "the live value must win");
	}

	@Test
	void knownFieldsAreNotTreatedAsUnknown() {
		// The preservation wrapper decides "unknown" from the declared field sets, so
		// every name in those sets must actually be consumed by the codec. A name the
		// codec does not read would send that field into the preserved block, and a
		// name the codec reads but the set omits would be duplicated into it.
		PlayerProfile profile = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
				{"schema": 2, "active": "aya", "characters": {}, "loadout": {"slots": []},
				 "ascension": 0, "credits": 0, "tech": 0, "scrap": 0}
				""")).getOrThrow();
		assertEquals(Set.of(), profile.unknownFieldNames(), "a known field must not be preserved as unknown");

		CharacterState state = CharacterState.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
				{"level": 1, "exp": 0.0, "skill_points": 0, "state_points": 0,
				 "stats": {}, "skills": {}, "talents": {}, "paid": {}}
				""")).getOrThrow();
		assertEquals(Set.of(), state.unknownFieldNames(), "a known field must not be preserved as unknown");
	}

	@Test
	void declaredFieldsAreTheOnesTheCodecEmits() {
		// Guards the other direction of the same set: a name left in the set after the
		// field is gone would make a real field be silently dropped on save.
		// `optionalFieldOf` with a default omits the field when it equals the default,
		// so every value here is set away from its default.
		PlayerProfile profile = new PlayerProfile();
		// A normal profile must emit the current schema without any override.
		profile.active = "mmj";
		profile.characters.put("mmj", CharacterState.CODEC.parse(JsonOps.INSTANCE,
				JsonParser.parseString("{\"level\": 4}")).getOrThrow());
		profile.ascension = 1;
		profile.credits = 2;
		profile.tech = 3;
		profile.scrap = 4;
		profile.campVisited = true;
		Set<String> emitted = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, profile).getOrThrow()
				.getAsJsonObject().keySet();
		assertEquals(Set.of("schema", "active", "characters", "ascension", "credits", "tech", "scrap",
				"camp_visited"), emitted,
				"PlayerProfile emits a field that is not declared (or the reverse)");
		assertTrue(PlayerProfile.FIELDS.contains("camp_visited"), "camp_visited must be declared");
		// The loadout field needs an ItemStack, so it is covered by a game test.

		CharacterState state = new CharacterState();
		state.level = 2;
		state.exp = 1.5;
		state.skillPoints = 1;
		state.statePoints = 1;
		state.stats.put("vit", 1);
		state.skills.put("wind_dash", 1);
		state.talents.put("battle_005", 1);
		state.paid.put("wind_dash", 2);
		Set<String> emittedState = CharacterState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow()
				.getAsJsonObject().keySet();
		// Only inactive characters carry stacks. The registry-backed form is exercised in ExclusiveSidearmsGameTest.
		assertFalse(emittedState.contains("stowed"));
		var expected = new java.util.HashSet<>(CharacterState.FIELDS);
		assertTrue(expected.remove("stowed"));
		assertEquals(expected, emittedState, "CharacterState.FIELDS drifted from the codec");
	}

	@Test
	void profileRoundTripsWithEconomy() {
		PlayerProfile profile = new PlayerProfile();
		profile.ensureDefaults();
		profile.active = "mmj";
		profile.credits = 1200;
		profile.tech = 300;
		profile.ascension = 3;
		profile.current().level = 7;

		var json = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, profile).getOrThrow();
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

		assertEquals("mmj", decoded.active);
		assertEquals(1200, decoded.credits);
		assertEquals(300, decoded.tech);
		assertEquals(3, decoded.ascension);
		assertEquals(7, decoded.of("mmj").level);
	}

	@Test
	void skillPaymentsSurviveASave() {
		// The refund ledger is the only record of what a skill actually cost, so it
		// must round-trip: losing it would make the next switch refund the table
		// price instead of the paid one.
		PlayerProfile profile = new PlayerProfile();
		profile.ensureDefaults();
		profile.of("aya").skills.put("wind_dash", 1);
		profile.of("aya").paid.put("wind_dash", 3);

		var json = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, profile).getOrThrow();
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

		assertEquals(PlayerProfile.SCHEMA, json.getAsJsonObject().get("schema").getAsInt(),
				"older builds need the schema marker to detect a newer refund ledger");
		assertEquals(3, decoded.of("aya").paid.get("wind_dash"),
				"the recorded skill price must survive a save");
	}

	@Test
	void currentSchemaAndNestedLedgerSurviveNbt() {
		PlayerProfile profile = new PlayerProfile();
		profile.of("aya").skills.put("wind_dash", 1);
		profile.of("aya").paid.put("wind_dash", 3);

		var encoded = PlayerProfile.CODEC.encodeStart(NbtOps.INSTANCE, profile).getOrThrow();
		assertTrue(encoded instanceof CompoundTag, "the profile must encode as an NBT compound");
		CompoundTag saved = (CompoundTag) encoded;
		assertEquals(PlayerProfile.SCHEMA, saved.getIntOr("schema", -1),
				"the serialized root must carry the current schema marker");

		PlayerProfile decoded = PlayerProfile.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
		assertEquals(PlayerProfile.SCHEMA, decoded.schemaVersion);
		assertEquals(3, decoded.of("aya").paid.get("wind_dash"),
				"the nested skill ledger must survive the NBT round trip");
	}

	@Test
	void aSaveWithoutALedgerLoadsWithAnEmptyOne() {
		// Every save written before the ledger existed has no `paid` map; it must
		// load as empty (the refund then falls back to the table price) instead of
		// failing to parse.
		CharacterState state = CharacterState.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
				{"level": 3, "skills": {"wind_dash": 1}}
				""")).getOrThrow();
		assertEquals(1, state.skillLevel("wind_dash"));
		assertTrue(state.paid.isEmpty(), "an old save must load with no recorded prices");
	}

	@Test
	void aCorruptSaveIsQuarantinedAndWrittenBackWithoutChangingValues() {
		var original = JsonParser.parseString("""
				{"schema": 3, "credits": "broken", "future_field": {"kept": true}}
				""").getAsJsonObject();
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, original).getOrThrow();

		assertTrue(decoded.quarantined());
		decoded.credits = 99;

		JsonObject saved = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, decoded).getOrThrow()
				.getAsJsonObject();
		assertEquals(original, saved, "a corrupt payload must not be replaced by defaults");
	}

	@Test
	void versionTwoSaveUsesTheExplicitMigrationPath() {
		var json = JsonParser.parseString("""
				{"schema": 2, "active": "ten", "characters": {"ten": {"level": 6}}}
				""");
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

		assertEquals(PlayerProfile.SCHEMA, decoded.schemaVersion);
		assertFalse(decoded.quarantined());
		assertEquals(6, decoded.of("ten").level);
		assertTrue(decoded.of("ten").paid.isEmpty());
	}

	// --- settlement charge ledger (PR #32 review, required fix 1) -----------

	@Test
	void settlementChargesSurviveTheProfileCodec() {
		PlayerProfile profile = new PlayerProfile();
		java.util.UUID first = new java.util.UUID(0, 11);
		java.util.UUID second = new java.util.UUID(0, 12);
		profile.markSettled(first);
		profile.markSettled(second);

		var tag = PlayerProfile.CODEC.encodeStart(NbtOps.INSTANCE, profile).getOrThrow();
		PlayerProfile decoded = PlayerProfile.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();

		assertTrue(decoded.hasSettled(first), "a charged settlement must survive the save");
		assertTrue(decoded.hasSettled(second));
		assertFalse(decoded.hasSettled(new java.util.UUID(0, 13)));
	}

	@Test
	void theSettlementLedgerKeepsEveryChargedId() {
		// PR #31 review: an old settlement whose receipt lost its paid flag must still be
		// recognised. A fixed-size window made that guarantee depend on the window.
		PlayerProfile profile = new PlayerProfile();
		int count = 500;
		java.util.UUID first = new java.util.UUID(1, 0);
		for (int i = 0; i < count; i++) {
			profile.markSettled(new java.util.UUID(1, i));
		}
		assertEquals(count, profile.settled.size(), "every charged id is remembered");
		assertTrue(profile.hasSettled(first), "including the oldest one");

		PlayerProfile decoded = PlayerProfile.CODEC
				.parse(com.mojang.serialization.JsonOps.INSTANCE,
						PlayerProfile.CODEC.encodeStart(
								com.mojang.serialization.JsonOps.INSTANCE, profile).getOrThrow())
				.getOrThrow();
		assertEquals(count, decoded.settled.size(), "and they survive a save");
		assertTrue(decoded.hasSettled(first));
	}

	@Test
	void confirmedPurchasesAndGiftEvidenceSurviveARoundTrip() {
		PlayerProfile profile = new PlayerProfile();
		profile.campHistory.add(new PlayerProfile.PendingCharge(new java.util.UUID(1, 7),
				new java.util.UUID(1, 8), new java.util.UUID(1, 9),
				"WEAPON_VAULT", "STANDARD", 40L, false));
		profile.campGifts.add(java.util.UUID.randomUUID().toString());
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE,
				PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, profile).getOrThrow()).getOrThrow();
		assertEquals(profile.campHistory, decoded.campHistory);
		assertEquals(profile.campGifts, decoded.campGifts);
		assertTrue(decoded.pending.isEmpty());
	}

	@Test
	void aPendingChargeSurvivesARoundTrip() {
		PlayerProfile profile = new PlayerProfile();
		profile.pending.add(new PlayerProfile.PendingCharge(new java.util.UUID(1, 7),
				new java.util.UUID(1, 8), new java.util.UUID(1, 9),
				"WEAPON_VAULT", "STANDARD", 40L, false));

		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE,
				PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, profile).getOrThrow())
				.getOrThrow();

		assertEquals(1, decoded.pending.size(), "the pending intent is part of the player save");
		assertEquals(new java.util.UUID(1, 7), decoded.pending.get(0).settlementId());
		assertEquals("WEAPON_VAULT", decoded.pending.get(0).facility());
		assertEquals(40L, decoded.pending.get(0).fee());
	}

	@Test
	void anUnreadablePendingEntryDoesNotCostTheProfile() {
		PlayerProfile profile = new PlayerProfile();
		profile.credits = 10;
		profile.pending.add(new PlayerProfile.PendingCharge(new java.util.UUID(1, 11),
				new java.util.UUID(1, 12), new java.util.UUID(1, 13),
				"WEAPON_VAULT", "STANDARD", 40L, false));

		var encoded = (com.google.gson.JsonObject) PlayerProfile.CODEC
				.encodeStart(JsonOps.INSTANCE, profile).getOrThrow();
		var pending = encoded.getAsJsonArray("pending");
		pending.add(new com.google.gson.JsonObject()); // missing every required field
		encoded.add("pending", pending);

		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();

		assertEquals(1, decoded.pending.size(), "the unreadable entry is dropped, the rest survive");
		assertEquals(10L, decoded.credits, "and the balance is never lost to a bad entry");
	}

	@Test
	void aSaveWithoutSettlementsLoadsWithAnEmptyLedger() {
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE,
				JsonParser.parseString("{\"schema\": 4, \"credits\": 10}")).getOrThrow();
		assertTrue(decoded.settled.isEmpty(), "an older profile must load with no settlements recorded");
		assertEquals(10L, decoded.credits);
	}

	@Test
	void loadoutRoundTripsSameModelGunsWithIndependentAttachmentsAndSharedReserve() {
		PlayerProfile profile = new PlayerProfile();
		profile.ensureDefaults();
		GunState first = GunState.create("light_pistol", GunState.Origin.SEARCH);
		first.setAttachments(WeaponAttachments.EMPTY
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id()));
		first.setReserve(AmmoReserve.EMPTY.withCount(AmmoKind.DEF, 20));
		GunState second = GunState.create("light_pistol", GunState.Origin.SEARCH);
		second.setAttachments(WeaponAttachments.EMPTY
				.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id()));
		profile.loadout = WeaponLoadout.empty().with(0, first).with(1, second);
		profile.loadout.get(0).setMagazine(5);
		profile.loadout.get(1).setMagazine(7);

		var json = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, profile).getOrThrow();
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		GunState a = decoded.loadout.get(0);
		GunState b = decoded.loadout.get(1);

		assertEquals(first.id(), a.id(), "gun A identity must round-trip");
		assertEquals(second.id(), b.id(), "gun B identity must round-trip");
		assertEquals(first.attachments(), a.attachments(), "A attachments must be independent");
		assertEquals(second.attachments(), b.attachments(), "B attachments must be independent");
		assertEquals(5, a.magazine());
		assertEquals(7, b.magazine());
		assertEquals(20, a.reserve().count(AmmoKind.DEF), "same-model reserve is shared");
		assertEquals(20, b.reserve().count(AmmoKind.DEF), "same-model reserve is shared");
		assertEquals(2, decoded.loadout.armory().guns().size());
		assertEquals(0, decoded.loadout.slotOf(first.id()));
		assertEquals(1, decoded.loadout.slotOf(second.id()));
	}

	@Test
	void anInvalidLoadoutReferenceQuarantinesTheProfilePayload() {
		String duplicate = """
				{"schema":4,"loadout":{"armory":{"guns":[
				 {"id":"00000000-0000-0000-0000-000000000001","model":"ar","origin":"SEARCH"}
				]},"slots":[
				 "00000000-0000-0000-0000-000000000001",
				 "00000000-0000-0000-0000-000000000001",
				 ""
				]}}
				""";
		assertQuarantinedUnchanged(duplicate);

		String unknown = """
				{"schema":4,"loadout":{"armory":{"guns":[
				 {"id":"00000000-0000-0000-0000-000000000001","model":"ar","origin":"SEARCH"}
				]},"slots":["00000000-0000-0000-0000-000000000002"]}}
				""";
		assertQuarantinedUnchanged(unknown);
	}

	private static void assertQuarantinedUnchanged(String raw) {
		var original = JsonParser.parseString(raw).getAsJsonObject();
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, original).getOrThrow();
		assertTrue(decoded.quarantined(), "an invalid loadout reference must use the existing quarantine path");
		JsonObject saved = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, decoded)
				.getOrThrow().getAsJsonObject();
		assertEquals(original, saved, "a quarantined payload must be written back unchanged");
	}

	@Test
	void stowingOneSameModelGunSurvivesReloadWithoutDisturbingTheOther() {
		PlayerProfile profile = new PlayerProfile();
		profile.ensureDefaults();
		GunState first = GunState.create("light_pistol", GunState.Origin.SEARCH);
		first.setAttachments(WeaponAttachments.EMPTY
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id()));
		first.setReserve(AmmoReserve.EMPTY.withCount(AmmoKind.DEF, 18));
		GunState second = GunState.create("light_pistol", GunState.Origin.SEARCH);
		second.setAttachments(WeaponAttachments.EMPTY
				.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id()));
		profile.loadout = WeaponLoadout.empty().with(0, first).with(1, second);
		profile.loadout.get(0).setMagazine(7);
		profile.loadout.get(1).setMagazine(2);
		profile.tech = 11;
		profile.scrap = 12;
		long techBefore = profile.tech;
		long scrapBefore = profile.scrap;
		profile.loadout.store(0);

		var json = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, profile).getOrThrow();
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		GunState stowed = decoded.loadout.armory().find(first.id());
		assertEquals(25, stowed.reserve().count(AmmoKind.DEF),
				"stowing returns the 7 loaded rounds to the 18-round shared reserve");
		assertEquals(0, stowed.magazine());
		assertEquals(first.attachments(), stowed.attachments());
		GunState other = decoded.loadout.get(1);
		assertEquals(second.id(), other.id());
		assertEquals(2, other.magazine());
		assertEquals(second.attachments(), other.attachments());
		assertEquals(techBefore, decoded.tech);
		assertEquals(scrapBefore, decoded.scrap);

		decoded.loadout.equip(0, stowed);
		GunState redrawn = decoded.loadout.get(0);
		assertEquals(first.id(), redrawn.id());
		assertEquals(0, redrawn.magazine(), "a stowed gun comes back empty");
		assertEquals(25, redrawn.reserve().count(AmmoKind.DEF));
		assertEquals(first.attachments(), redrawn.attachments());
		assertEquals(second.attachments(), decoded.loadout.get(1).attachments());
	}

	@Test
	void corruptArmoryAndReserveContentQuarantinesTheProfilePayload() {
		assertQuarantinedUnchanged("""
				{"schema":4,"loadout":{"armory":{"guns":[
				 {"id":"00000000-0000-0000-0000-000000000001","model":"no_such_gun","origin":"SEARCH"}
				]}}}
				""");
		assertQuarantinedUnchanged("""
				{"schema":4,"loadout":{"armory":{"guns":[
				 {"id":"00000000-0000-0000-0000-000000000001","model":"ar","origin":"SEARCH"},
				 {"id":"00000000-0000-0000-0000-000000000001","model":"ar","origin":"SEARCH"}
				]}}}
				""");
		assertQuarantinedUnchanged("""
				{"schema":4,"loadout":{"armory":{"guns":[
				 {"id":"00000000-0000-0000-0000-000000000001","model":"ar","origin":"SEARCH"}
				]},"reserves":{"no_such_gun":{"active":"def","counts":{"def":5}}}}}
				""");
		assertQuarantinedUnchanged("""
				{"schema":4,"loadout":{"magazines":[2]}}
				""");
		assertQuarantinedUnchanged("""
				{"schema":4,"loadout":{"armory":{"guns":[
				 {"id":"00000000-0000-0000-0000-000000000001","model":"ar","origin":"SEARCH",
				  "attachments":{"muzzle":"g2xmc:not_an_attachment"}}
				]}}}
				""");
		assertQuarantinedUnchanged("""
				{"schema":4,"loadout":{"slots":["not-a-uuid"]}}
				""");
	}
}
