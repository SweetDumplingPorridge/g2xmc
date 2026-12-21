package dev.g2xmc.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Guards the 3+2 character action contract including legacy compatibility.
 *
 * <p>Positive assertions lock the owner layout and the four stable ids; the
 * reverse probes mutate a deep copy and expect the strict parser to reject it.
 */
class CharacterActionsTest {
	private static final String RESOURCE = "/data/g2xmc/gameplay/character_actions.json";
	private static final String SKILLS = "/data/g2xmc/gameplay/skills.json";

	private static JsonObject read(String resource) {
		try (InputStream in = CharacterActionsTest.class.getResourceAsStream(resource)) {
			assertNotNull(in, "missing classpath resource " + resource);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
					.getAsJsonObject();
		} catch (IOException failure) {
			throw new AssertionError("could not read " + resource, failure);
		}
	}

	private static JsonObject mutable() {
		return read(RESOURCE).deepCopy();
	}

	private static JsonObject character(JsonObject root, String id) {
		for (var element : root.getAsJsonArray("characters")) {
			JsonObject row = element.getAsJsonObject();
			if (row.get("id").getAsString().equals(id)) {
				return row;
			}
		}
		throw new AssertionError("missing character " + id);
	}

	private static JsonObject passive(JsonObject root, String id) {
		return character(root, id).getAsJsonObject("passive");
	}

	private static JsonObject action(JsonObject character, int slot) {
		return character.getAsJsonArray("actions").get(slot).getAsJsonObject();
	}

	private static JsonArray arrayOf(String... values) {
		JsonArray array = new JsonArray();
		for (String value : values) {
			array.add(value);
		}
		return array;
	}

	private static void assertRejected(JsonObject root) {
		assertThrows(IllegalStateException.class, () -> CharacterActions.parse(root),
				"mutated table must be rejected");
	}

	private static List<String> strings(JsonArray array) {
		List<String> out = new ArrayList<>();
		for (var element : array) {
			out.add(element.getAsString());
		}
		return out;
	}

	private static List<Double> doubles(JsonArray array) {
		List<Double> out = new ArrayList<>();
		for (var element : array) {
			out.add(element.getAsDouble());
		}
		return out;
	}

	private static List<Integer> ints(JsonArray array) {
		List<Integer> out = new ArrayList<>();
		for (var element : array) {
			out.add(element.getAsInt());
		}
		return out;
	}

	private static double passiveValue(String characterId, String channel) {
		for (CharacterActions.PassiveEffect effect : CharacterActions.current()
				.character(characterId).passive().effects()) {
			if (effect.channel().equals(channel)) {
				return effect.value();
			}
		}
		throw new AssertionError("character " + characterId + " has no passive channel " + channel);
	}

	@Test
	void loadsTheSixCharacterIdentitiesUnchanged() {
		CharacterActions actions = CharacterActions.current();
		assertEquals(6, actions.characters().size());
		assertEquals(List.of("aya", "mmj", "nue", "res", "ten", "yuk"),
				actions.characters().stream().map(CharacterActions.CharacterEntry::id).toList());
		assertEquals("射命丸文", actions.character("aya").display());
		assertEquals("犬走椛", actions.character("mmj").display());
		assertEquals("decoded", actions.character("aya").displayOrigin());
		for (String id : List.of("nue", "res", "ten", "yuk")) {
			assertEquals(id, actions.character(id).display());
			assertEquals("id_fallback", actions.character(id).displayOrigin());
		}
	}

	@Test
	void ownerLayoutIsThreeSlotsForAyaAndTwoForEveryoneElse() {
		assertEquals(3, CharacterActions.current().actionsOf("aya").size());
		for (String id : List.of("mmj", "nue", "res", "ten", "yuk")) {
			assertEquals(2, CharacterActions.current().actionsOf(id).size(), id);
		}
		for (CharacterActions.CharacterEntry character : CharacterActions.current().characters()) {
			for (int slot = 0; slot < character.actions().size(); slot++) {
				assertEquals(slot, character.actions().get(slot).slot());
			}
		}
		assertEquals(List.of("R", "V", "N"), CharacterActions.current().layout().slots()
				.stream().map(CharacterActions.LayoutSlot::key).toList());
	}

	@Test
	void legacySlotsAndCooldownsStillPointAtTheRuntimeCatalogue() {
		for (String id : List.of("aya", "mmj")) {
			List<String> runtime = GameplayData.skillsOf(id);
			List<String> data = CharacterActions.current().actionsOf(id).subList(0, 2).stream()
					.map(CharacterActions.Action::id).toList();
			assertEquals(runtime, data, id + " slots 0/1 must keep the stable ids");
			for (int slot = 0; slot < 2; slot++) {
				CharacterActions.Action action = CharacterActions.current().actionsOf(id).get(slot);
				assertEquals("legacy_runtime", action.origin().id());
				assertFalse(action.configurable());
				assertEquals(action.id(), action.effect());
				assertEquals(GameplayData.skill(action.id()).cooldownTicks(), action.cooldownTicks(),
						action.id() + " cooldown drift");
			}
		}
	}

	@Test
	void everyActionReusesOneOfTheFourImplementedEffects() {
		Set<String> used = new LinkedHashSet<>();
		for (CharacterActions.CharacterEntry character : CharacterActions.current().characters()) {
			for (CharacterActions.Action action : character.actions()) {
				used.add(action.effect());
			}
		}
		assertEquals(GameplayData.skills().keySet(), used);
		assertEquals(CharacterActions.EFFECT_IDS, used);
	}

	@Test
	void adaptationIsExplicitAndNeverFrozen() {
		for (CharacterActions.CharacterEntry character : CharacterActions.current().characters()) {
			boolean known = character.id().equals("aya") || character.id().equals("mmj");
			if (known) {
				assertEquals("legacy_runtime", character.passive().origin().id());
				assertFalse(character.passive().configurable());
			} else {
				assertEquals("mc_adaptation", character.passive().origin().id());
				assertTrue(character.passive().configurable());
				assertTrue(character.passive().id().startsWith("mc_"));
			}
			for (CharacterActions.Action action : character.actions()) {
				if (action.origin() == CharacterActions.Origin.MC_ADAPTATION) {
					assertTrue(action.configurable(), action.id());
					assertTrue(action.id().startsWith("mc_"), action.id());
				}
			}
		}
		CharacterActions.Action third = CharacterActions.current().action("aya_hammer");
		assertNotNull(third);
		assertEquals("decoded_asset_adapted", third.origin().id());
		assertTrue(third.configurable());
		assertFalse(third.id().startsWith("mc_"));
	}

	@Test
	void decodedAssetsAreAccountedForInsteadOfDropped() {
		assertEquals(List.of("BP_S_96_armor"),
				CharacterActions.current().character("aya").unmappedAssets());
		assertEquals(List.of("BP_MMJ_sword"),
				CharacterActions.current().character("mmj").unmappedAssets());
		for (String id : List.of("nue", "res", "ten", "yuk")) {
			assertTrue(CharacterActions.current().character(id).unmappedAssets().isEmpty(), id);
		}
		assertEquals(List.of("BP_S_96_hammer"),
				CharacterActions.current().action("aya_hammer").sourceAssets());
	}

	@Test
	void decodedAssetInventoryMatchesTheExistingSkillsReferenceBlock() {
		JsonObject skills = read(SKILLS);
		JsonObject original = skills.getAsJsonObject("reference").getAsJsonObject("original_assets");
		JsonObject actions = read(RESOURCE).getAsJsonObject("source").getAsJsonObject("decoded_assets");
		for (String id : List.of("aya", "mmj")) {
			assertEquals(strings(original.getAsJsonArray(id)), strings(actions.getAsJsonArray(id)),
					id + " asset inventory drift");
		}
		JsonObject reference = skills.getAsJsonObject("reference");
		JsonObject tables = read(RESOURCE).getAsJsonObject("source").getAsJsonObject("decoded_tables");
		assertEquals(doubles(reference.getAsJsonArray("table_skill_CD_seconds")),
				doubles(tables.getAsJsonArray("cd_seconds")), "CD seconds drift");
		assertEquals(ints(reference.getAsJsonArray("table_skill_CD_ticks")),
				ints(tables.getAsJsonArray("cd_ticks")), "CD ticks drift");
	}

	@Test
	void passiveChannelsStayInsideTheRuntimeAttributeVocabulary() {
		Set<String> channels = new LinkedHashSet<>();
		for (CharacterActions.CharacterEntry character : CharacterActions.current().characters()) {
			for (CharacterActions.PassiveEffect effect : character.passive().effects()) {
				channels.add(effect.channel());
			}
		}
		assertEquals(Set.of("movement_speed_percent", "max_health_flat", "armor_flat"), channels);
		assertEquals(0.10, passiveValue("aya", "movement_speed_percent"), 1e-9);
		assertEquals(4.0, passiveValue("mmj", "max_health_flat"), 1e-9);
		assertEquals(2.0, passiveValue("mmj", "armor_flat"), 1e-9);
	}

	@Test
	void theLoadedTablesAreImmutable() {
		assertThrows(UnsupportedOperationException.class,
				() -> CharacterActions.current().characters().add(null));
		assertThrows(UnsupportedOperationException.class,
				() -> CharacterActions.current().actionsOf("aya").add(null));
		assertThrows(UnsupportedOperationException.class,
				() -> CharacterActions.current().character("aya").unmappedAssets().add("BP_FAKE"));
	}

	@Test
	void rejectsBrokenCharacterSetsAndOrder() {
		JsonObject wrongSchema = mutable();
		wrongSchema.addProperty("schema", 2);
		assertRejected(wrongSchema);

		JsonObject five = mutable();
		five.getAsJsonArray("characters").remove(0);
		assertRejected(five);

		JsonObject seven = mutable();
		JsonArray rows = seven.getAsJsonArray("characters");
		rows.add(rows.get(0).deepCopy());
		assertRejected(seven);

		JsonObject renamed = mutable();
		character(renamed, "aya").addProperty("id", "aya_typo");
		assertRejected(renamed);
	}

	@Test
	void rejectsBrokenSlots() {
		JsonObject legacyDrift = mutable();
		action(character(legacyDrift, "aya"), 0).addProperty("id", "wind_blade");
		assertRejected(legacyDrift);

		JsonObject duplicateSlot = mutable();
		action(character(duplicateSlot, "aya"), 2).addProperty("slot", 1);
		assertRejected(duplicateSlot);

		JsonObject gap = mutable();
		action(character(gap, "aya"), 2).addProperty("slot", 3);
		assertRejected(gap);

		JsonObject wrongThirdAsset = mutable();
		action(character(wrongThirdAsset, "aya"), 2).add("source_assets", arrayOf("BP_S_96_armor"));
		assertRejected(wrongThirdAsset);
	}

	@Test
	void rejectsBrokenOriginsAndFlags() {
		JsonObject frozenAdaptation = mutable();
		action(character(frozenAdaptation, "nue"), 0).addProperty("configurable", false);
		assertRejected(frozenAdaptation);

		JsonObject configurableLegacy = mutable();
		action(character(configurableLegacy, "aya"), 0).addProperty("configurable", true);
		assertRejected(configurableLegacy);

		JsonObject missingPrefix = mutable();
		action(character(missingPrefix, "nue"), 0).addProperty("id", "nue_step");
		assertRejected(missingPrefix);

		JsonObject emptyThirdSource = mutable();
		action(character(emptyThirdSource, "aya"), 2).add("source_assets", new JsonArray());
		assertRejected(emptyThirdSource);

		JsonObject fakeLegacyOrigin = mutable();
		action(character(fakeLegacyOrigin, "aya"), 2).addProperty("origin", "legacy_runtime");
		assertRejected(fakeLegacyOrigin);
	}

	@Test
	void rejectsBrokenEffectsAndNumbers() {
		JsonObject unknownEffect = mutable();
		action(character(unknownEffect, "aya"), 2).addProperty("effect", "meteor");
		assertRejected(unknownEffect);

		JsonObject zeroCooldown = mutable();
		action(character(zeroCooldown, "aya"), 2).addProperty("cooldown_ticks", 0);
		assertRejected(zeroCooldown);

		JsonObject blankName = mutable();
		action(character(blankName, "aya"), 2).addProperty("name", "");
		assertRejected(blankName);
	}

	@Test
	void rejectsBrokenPassives() {
		JsonObject unknownChannel = mutable();
		passive(unknownChannel, "nue").getAsJsonArray("effects").get(0).getAsJsonObject()
				.addProperty("channel", "meteor_damage");
		assertRejected(unknownChannel);

		JsonObject zeroValue = mutable();
		passive(zeroValue, "nue").getAsJsonArray("effects").get(0).getAsJsonObject()
				.addProperty("value", 0.0);
		assertRejected(zeroValue);

		JsonObject configurableLegacy = mutable();
		passive(configurableLegacy, "aya").addProperty("configurable", true);
		assertRejected(configurableLegacy);
	}

	@Test
	void rejectsDroppedOrInventedAssets() {
		JsonObject droppedSword = mutable();
		character(droppedSword, "mmj").add("unmapped_assets", new JsonArray());
		assertRejected(droppedSword);

		JsonObject inventedAsset = mutable();
		character(inventedAsset, "res").getAsJsonArray("unmapped_assets").add("BP_FAKE");
		assertRejected(inventedAsset);

		JsonObject droppedArmour = mutable();
		character(droppedArmour, "aya").add("unmapped_assets", new JsonArray());
		assertRejected(droppedArmour);
	}

	@Test
	void rejectsDuplicateIdsUnknownKeysAndFalseDisplayClaims() {
		JsonObject duplicateId = mutable();
		action(character(duplicateId, "nue"), 0).addProperty("id", "mc_yuk_snowfall");
		assertRejected(duplicateId);

		JsonObject unknownKey = mutable();
		action(character(unknownKey, "aya"), 2).addProperty("extra", 1);
		assertRejected(unknownKey);

		JsonObject falseDisplay = mutable();
		character(falseDisplay, "nue").addProperty("display", "鵺");
		assertRejected(falseDisplay);
	}
}
