package dev.g2xmc.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.skill.Skills;

/**
 * Guards the D188 one-active/one-ultimate table: fixed ids, ownership,
 * layout, cooldown consistency and passive shape.
 */
class CharacterActionsTest {
	private static final String RESOURCE = "/data/g2xmc/gameplay/character_actions.json";
	private static final Map<String, Integer> COOLDOWNS = Map.ofEntries(
			Map.entry("aya_active", 1200),
			Map.entry("aya_ultimate", 18000),
			Map.entry("mmj_active", 3000),
			Map.entry("mmj_ultimate", 18000),
			Map.entry("nue_active", 1000),
			Map.entry("nue_ultimate", 18000),
			Map.entry("res_active", 1200),
			Map.entry("res_ultimate", 1200),
			Map.entry("ten_active", 1500),
			Map.entry("ten_ultimate", 18000),
			Map.entry("yuk_active", 0),
			Map.entry("yuk_ultimate", 30000));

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

	private static JsonObject layoutSlot(JsonObject root, int index) {
		return root.getAsJsonObject("layout").getAsJsonArray("slots")
				.get(index).getAsJsonObject();
	}

	private static JsonObject action(JsonObject character, int slot) {
		return character.getAsJsonArray("actions").get(slot).getAsJsonObject();
	}

	private static void assertRejected(JsonObject root) {
		assertThrows(IllegalStateException.class, () -> CharacterActions.parse(root),
				"mutated table must be rejected");
	}

	private static List<String> actionIds(CharacterActions.CharacterEntry entry) {
		return entry.actions().stream().map(CharacterActions.Action::id).toList();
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
	void everyCharacterHasOneActiveAndOneUltimate() {
		CharacterActions actions = CharacterActions.current();
		for (String id : CharacterActions.CHARACTER_IDS) {
			CharacterActions.CharacterEntry entry = actions.character(id);
			assertNotNull(entry, id);
			assertEquals(2, entry.actions().size(), id + " has one active and one ultimate");
			CharacterActions.Action active = entry.actions().get(0);
			CharacterActions.Action ultimate = entry.actions().get(1);
			assertEquals(0, active.slot());
			assertEquals(1, ultimate.slot());
			assertEquals(id + "_active", active.id());
			assertEquals(id + "_ultimate", ultimate.id());
			assertEquals(active.id(), active.effect());
			assertEquals(ultimate.id(), ultimate.effect());
			assertEquals(CharacterActions.Origin.UI_TABLE_ABILITY, active.origin(), active.id());
			assertEquals(CharacterActions.Origin.UI_TABLE_ABILITY, ultimate.origin(), ultimate.id());
			assertTrue(active.configurable(), active.id());
			assertTrue(ultimate.configurable(), ultimate.id());
		}
		assertEquals(List.of("Q", "G"), actions.layout().slots().stream()
				.map(CharacterActions.LayoutSlot::key).toList());
		assertEquals(2, actions.layout().slots().size());
		assertTrue(actions.layout().slots().stream()
				.noneMatch(CharacterActions.LayoutSlot::legacy));
	}

	@Test
	void cooldownsMatchTheCombatPlanAndSkillsTable() {
		CharacterActions actions = CharacterActions.current();
		assertEquals(12, COOLDOWNS.size());
		for (CharacterActions.CharacterEntry entry : actions.characters()) {
			for (CharacterActions.Action action : entry.actions()) {
				Integer expected = COOLDOWNS.get(action.id());
				assertNotNull(expected, action.id() + " missing expected cooldown");
				assertEquals(expected.intValue(), action.cooldownTicks(), action.id() + " cooldown");
				SkillDefinition skill = GameplayData.skill(action.id());
				assertNotNull(skill, action.id() + " missing from skills.json");
				assertEquals(action.id(), skill.id());
				assertEquals(entry.id(), skill.owner(), action.id() + " owner");
				assertEquals(action.cooldownTicks(), skill.cooldownTicks(), action.id() + " cooldown drift");
				assertEquals(action.name(), skill.name(), action.id() + " name drift");
			}
		}
	}

	@Test
	void runtimeCatalogueFollowsCharacterActions() {
		CharacterActions actions = CharacterActions.current();
		Set<String> used = new LinkedHashSet<>();
		for (CharacterActions.CharacterEntry entry : actions.characters()) {
			assertEquals(actionIds(entry), GameplayData.skillsOf(entry.id()), entry.id() + " skill order");
			for (CharacterActions.Action action : entry.actions()) {
				used.add(action.id());
				Skills.Def def = Skills.of(action.id());
				assertNotNull(def, "Skills.of missing " + action.id());
				assertEquals(action.id(), def.id());
				assertEquals(entry.id(), def.owner());
				assertEquals(action.name(), def.name());
				assertEquals(action.cooldownTicks(), def.cooldownTicks());
				assertNotNull(Skills.definition(action.id()));
			}
		}
		assertEquals(GameplayData.skills().keySet(), used);
		assertEquals(CharacterActions.EFFECT_IDS, used);
	}

	@Test
	void passivesHaveStableIdsAndOnlyAyaHasAnAlwaysOnEffect() {
		Set<String> channels = new LinkedHashSet<>();
		for (CharacterActions.CharacterEntry entry : CharacterActions.current().characters()) {
			CharacterActions.Passive passive = entry.passive();
			assertEquals(entry.id() + "_passive", passive.id());
			assertEquals(CharacterActions.Origin.UI_TABLE_ABILITY, passive.origin());
			assertTrue(passive.configurable());
			for (CharacterActions.PassiveEffect effect : passive.effects()) {
				channels.add(effect.channel());
				assertTrue(effect.value() > 0.0, entry.id() + " passive value must stay positive");
			}
			if (!entry.id().equals("aya")) {
				assertTrue(passive.effects().isEmpty(), entry.id() + " keeps its passive effects in Kit logic");
			}
		}
		assertEquals(Set.of("movement_speed_percent"), channels);
		assertEquals(0.025, passiveValue("aya", "movement_speed_percent"), 1e-9);
	}

	@Test
	void theLoadedTablesAreImmutable() {
		assertThrows(UnsupportedOperationException.class,
				() -> CharacterActions.current().characters().add(null));
		assertThrows(UnsupportedOperationException.class,
				() -> CharacterActions.current().actionsOf("aya").add(null));
		assertThrows(UnsupportedOperationException.class,
				() -> CharacterActions.current().character("aya").actions().add(null));
		assertThrows(UnsupportedOperationException.class,
				() -> CharacterActions.current().character("aya").passive().effects().add(null));
		assertThrows(UnsupportedOperationException.class,
				() -> CharacterActions.current().character("aya").unmappedAssets().add("BP_FAKE"));
	}

	@Test
	void rejectsBrokenCharacterSetsAndOrder() {
		JsonObject wrongSchema = mutable();
		wrongSchema.addProperty("schema", 3);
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
	void rejectsBrokenLayoutAndActionIds() {
		JsonObject wrongKey = mutable();
		layoutSlot(wrongKey, 0).addProperty("key", "R");
		assertRejected(wrongKey);

		JsonObject legacyLayout = mutable();
		layoutSlot(legacyLayout, 1).addProperty("legacy", true);
		assertRejected(legacyLayout);

		JsonObject wrongActionCount = mutable();
		character(wrongActionCount, "aya").getAsJsonArray("actions").remove(1);
		assertRejected(wrongActionCount);

		JsonObject legacyId = mutable();
		JsonObject ayaAction = action(character(legacyId, "aya"), 0);
		ayaAction.addProperty("id", "wind_dash");
		ayaAction.addProperty("effect", "wind_dash");
		assertRejected(legacyId);

		JsonObject duplicateSlot = mutable();
		action(character(duplicateSlot, "aya"), 1).addProperty("slot", 0);
		assertRejected(duplicateSlot);

		JsonObject gap = mutable();
		action(character(gap, "aya"), 1).addProperty("slot", 2);
		assertRejected(gap);

		JsonObject wrongEffect = mutable();
		action(character(wrongEffect, "aya"), 0).addProperty("effect", "aya_ultimate");
		assertRejected(wrongEffect);
	}

	@Test
	void rejectsBrokenEffectsAndNumbers() {
		JsonObject negativeCooldown = mutable();
		action(character(negativeCooldown, "yuk"), 0).addProperty("cooldown_ticks", -1);
		assertRejected(negativeCooldown);

		JsonObject blankName = mutable();
		action(character(blankName, "aya"), 0).addProperty("name", "");
		assertRejected(blankName);

		JsonObject unknownOrigin = mutable();
		action(character(unknownOrigin, "aya"), 0).addProperty("origin", "made_up");
		assertRejected(unknownOrigin);
	}

	@Test
	void rejectsBrokenPassives() {
		JsonObject unknownChannel = mutable();
		passive(unknownChannel, "aya").getAsJsonArray("effects").get(0).getAsJsonObject()
				.addProperty("channel", "meteor_damage");
		assertRejected(unknownChannel);

		JsonObject zeroValue = mutable();
		passive(zeroValue, "aya").getAsJsonArray("effects").get(0).getAsJsonObject()
				.addProperty("value", 0.0);
		assertRejected(zeroValue);

		JsonObject wrongPassiveId = mutable();
		passive(wrongPassiveId, "nue").addProperty("id", "mc_nue_veil");
		assertRejected(wrongPassiveId);

		JsonObject unknownOrigin = mutable();
		passive(unknownOrigin, "aya").addProperty("origin", "made_up");
		assertRejected(unknownOrigin);
	}

	@Test
	void rejectsDuplicateIdsUnknownKeysAndFalseDisplayClaims() {
		JsonObject duplicateId = mutable();
		JsonObject nueActive = action(character(duplicateId, "nue"), 0);
		nueActive.addProperty("id", "aya_active");
		nueActive.addProperty("effect", "aya_active");
		assertRejected(duplicateId);

		JsonObject unknownKey = mutable();
		action(character(unknownKey, "aya"), 0).addProperty("extra", 1);
		assertRejected(unknownKey);

		JsonObject falseDisplay = mutable();
		character(falseDisplay, "nue").addProperty("display", "鵺");
		assertRejected(falseDisplay);
	}

	private static JsonObject skillTable() {
		return read("/data/g2xmc/gameplay/skills.json");
	}

	@Test
	void decodedAssetsRemainAccountedForWithoutInferringSlotsFromNames() {
		var assets = skillTable().getAsJsonObject("reference").getAsJsonObject("original_assets");
		for (String id : List.of("aya", "mmj")) {
			var character = CharacterActions.current().character(id);
			var expected = new LinkedHashSet<String>();
			assets.getAsJsonArray(id).forEach(name -> expected.add(name.getAsString()));
			assertEquals(id.equals("aya") ? 3 : 2, expected.size());
			assertEquals(expected, new LinkedHashSet<>(character.unmappedAssets()));
			for (var action : character.actions()) assertTrue(action.sourceAssets().isEmpty());
		}
	}

	@Test
	void bothOriginalCooldownArraysPreserveTheSecondsToTicksConversion() {
		JsonObject reference = skillTable().getAsJsonObject("reference");
		for (String key : List.of("table_skill_CD", "U_skill_CD")) {
			var seconds = reference.getAsJsonArray(key + "_seconds");
			var ticks = reference.getAsJsonArray(key + "_ticks");
			assertEquals(6, seconds.size());
			assertEquals(6, ticks.size());
			for (int i = 0; i < 6; i++) assertEquals(seconds.get(i).getAsDouble() * 20, ticks.get(i).getAsDouble());
		}
	}

	@Test
	void actionOriginsFollowTheSameFortyEightRowTable() {
		for (var table : List.of(read(RESOURCE), skillTable())) {
			var source = table.getAsJsonObject("source");
			assertEquals("UI_table_ability", source.get("table").getAsString());
			assertEquals(48, source.get("rows").getAsInt());
		}
		for (var character : CharacterActions.current().characters()) {
			for (var action : character.actions()) {
				assertTrue(action.configurable());
				assertEquals("ui_table_ability", action.origin().id());
			}
		}
	}

	@Test
	void sharedUnitConversionsAreExplicitAndApplyToCappedDamage() {
		assertEquals(0.1, GameplayData.skillSetting("staminaScale", -1));
		double damage = GameplayData.skillSetting("damageScale", -1);
		assertEquals(0.01, damage);
		assertEquals(0.5, damage * GameplayData.skillSetting("res.g.selfDamageCap", -1));
	}

	@Test
	void unverifiedGeometryAndTimingAreExposedForEveryKit() {
		for (String key : List.of("aya.q.segments", "aya.q.windup_ticks", "aya.q.recovery_ticks",
				"aya.q.hop_height", "mmj.ult.frontCos", "nue.q.reveal_delay_ticks",
				"res.smoke.radius", "ten.q.segments", "yuk.ultimate.width")) {
			assertTrue(GameplayData.skillSetting(key, 0) > 0, key);
		}
	}
}
