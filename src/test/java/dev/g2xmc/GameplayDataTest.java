package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import dev.g2xmc.data.CharacterActions;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.SkillDefinition;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.skill.Skills;

/**
 * Guards the gameplay definition tables: the decoded original numbers, the
 * proportional conversion, and the wiring between JSON, the runtime catalogue
 * and the skill effect switch.
 *
 * <p>These are pure-JDK/Gson tests on purpose — no Minecraft bootstrap needed.
 * A GameTest in {@code SliceGameTest} covers the in-game side (item registered
 * with the definition's magazine capacity).
 */
class GameplayDataTest {
	private static final String WEAPONS = "/data/g2xmc/gameplay/weapons.json";
	private static final String SKILLS = "/data/g2xmc/gameplay/skills.json";

	private static JsonObject read(String resource) {
		try (InputStream in = GameplayDataTest.class.getResourceAsStream(resource)) {
			assertNotNull(in, "missing classpath resource " + resource);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new AssertionError("could not read " + resource, e);
		}
	}

	// ---- weapons: provenance ------------------------------------------------

	@Test
	void weaponTableHasAllNineOriginalGunsAndNoSdkTestWeapon() {
		assertEquals(1, read(WEAPONS).get("schema").getAsInt());
		JsonArray rows = read(WEAPONS).getAsJsonArray("weapons");
		assertEquals(9, rows.size(), "the roadmap excludes the 10th (PTRD/PTRS SDK) row");
		for (var row : rows) {
			int n = row.getAsJsonObject().get("source_row").getAsInt();
			assertTrue(n >= 1 && n <= 9, "unexpected source row " + n);
		}
		assertEquals(9, GameplayData.weapons().size(), "the runtime catalogue must load every row");
	}

	@Test
	void decodedOriginalNumbersArePreservedExactly() {
		WeaponDefinition.Original light = GameplayData.weapon("light_pistol").original();
		assertEquals(375.0, light.gunDamage());
		assertEquals(0.2, light.shootingDelay());
		assertEquals(1.65, light.shootingSpread());
		assertEquals(1600.0, light.shootingRange());
		assertEquals(2.5, light.reloadTime());
		assertEquals(12, light.ammoMax());

		assertEquals(700.0, GameplayData.weapon("pistol_heavy").original().gunDamage());
		assertEquals(1500.0, GameplayData.weapon("rf").original().gunDamage());
		assertEquals(50, GameplayData.weapon("lmg").original().ammoMax());
	}

	// ---- weapons: proportional conversion ---------------------------------

	@Test
	void conversionFormulaReproducesEveryDerivedValue() {
		JsonObject conversion = read(WEAPONS).getAsJsonObject("conversion");
		JsonObject k = conversion.getAsJsonObject("coefficients");
		double kd = k.get("damage").getAsDouble();
		double kr = k.get("range").getAsDouble();
		double kReload = k.get("reload_ticks").getAsDouble();
		double kFire = k.get("fire_rate_ticks").getAsDouble();
		double kSpread = k.get("spread_degrees").getAsDouble();

		for (var element : read(WEAPONS).getAsJsonArray("weapons")) {
			JsonObject row = element.getAsJsonObject();
			String id = row.get("id").getAsString();
			JsonObject src = row.getAsJsonObject("original");
			WeaponDefinition.Mc mc = GameplayData.weapon(id).mc();

			assertEquals((float) (src.get("gun_damage").getAsDouble() * kd), mc.damage(), 1e-4f,
					id + " damage must be original * coefficient");
			assertEquals(src.get("shooting_range").getAsDouble() * kr, mc.range(), 1e-6,
					id + " range must be original * coefficient");
			assertEquals(Math.round(src.get("reload_time").getAsDouble() * kReload), mc.reloadTicks(),
					id + " reload ticks");
			assertEquals(Math.round(src.get("shooting_delay").getAsDouble() * kFire), mc.fireRateTicks(),
					id + " fire rate ticks");
			assertEquals(src.get("ammo_max").getAsInt(), mc.magazine(), id + " magazine is 1:1");
			assertEquals(src.get("shooting_spread").getAsDouble() * kSpread, mc.spreadDegrees(), 1e-3,
					id + " spread degrees must be original * coefficient");
		}
	}

	@Test
	void rangeModelUsesConfiguredEffectiveScaleAndFalloffBoundaries() {
		JsonObject model = read(WEAPONS).getAsJsonObject("range_model");
		GameplayData.RangeModel range = GameplayData.rangeModel();
		assertEquals(0.75, model.get("effective_scale").getAsDouble(), 1e-9);
		assertEquals(0.25, model.get("far_falloff_min").getAsDouble(), 1e-9);
		assertEquals(0.75, range.effectiveScale(), 1e-9);
		assertEquals(0.25, range.farFalloffMin(), 1e-9);
		assertEquals(24.0, range.effectiveRange(GameplayData.weapon("light_pistol").mc().range()), 1e-9,
				"the light pistol effective range must be its base range * 0.75 once");
		assertEquals(24.0, GameplayData.weapon("light_pistol").mc().effectiveRange(), 1e-9,
				"the weapon definition must expose the same effective range for HUD use");
		assertEquals(1.0, range.falloffScale(24.0, 32.0), 1e-9,
				"the effective range boundary keeps full damage");
		double midway = range.falloffScale(28.0, 32.0);
		assertEquals(0.625, midway, 1e-9, "falloff must drop linearly across the band");
		assertEquals(0.25, range.falloffScale(32.0, 32.0), 1e-9,
				"the base range boundary keeps the configured floor");
		assertEquals(0.25, range.falloffScale(32.001, 32.0), 1e-9,
				"crossing base range must not cut off firearm damage");
		assertEquals(1.0, range.falloffScale(48.0, 64.0), 1e-9,
				"scaling the base range must preserve attachment ratio");
		assertEquals(0.25, range.falloffScale(64.001, 64.0), 1e-9,
				"an extended range keeps the same floor");
		assertEquals(0.25, range.falloffScale(120, 16.0), 1e-9, "long shot at minimum damage");
		assertTrue(midway < 0.8, "beyond effective range must be clearly weaker");
	}

	@Test
	void cameraConeScaleIsReadFromSkillsData() {
		JsonObject adaptation = read(SKILLS).getAsJsonObject("mc_adaptation");
		assertEquals(0.6, adaptation.get("aya.camera.front_angle_scale").getAsDouble(), 1e-9);
		assertEquals(0.6, GameplayData.skillSetting("aya.camera.front_angle_scale", 0.0), 1e-9,
				"the camera cone must scale the base angle by the configured 0.60");
	}

	@Test
	void armourPiercingAndAutomaticFollowTheOriginalTable() {
		// 内容清单 §2: AP ammo ignores armour. Weapons that the content list marks as
		// AP-capable (rifle / LMG / heavy pistol) carry a non-zero fraction; the
		// light pistol, shotgun and camera do not.
		assertEquals(0.0, GameplayData.weapon("light_pistol").mc().armourPierce(), 1e-9);
		assertTrue(GameplayData.weapon("rf").mc().armourPierce() > 0.0, "the rifle carries AP rounds");
		assertTrue(GameplayData.weapon("lmg").mc().armourPierce() > 0.0, "the LMG carries AP rounds");

		// Automatic is an authored flag recorded per row (see weapons.json
		// automatic_conversion): the authored cadence allows held fire. Assert the
		// rule on the rows the table documents as automatic.
		assertTrue(GameplayData.weapon("smg").mc().automatic(), "the SMG is held-fire");
		assertTrue(GameplayData.weapon("ar").mc().automatic(), "the AR is held-fire");
		assertTrue(GameplayData.weapon("lmg").mc().automatic(), "the LMG is held-fire");
		assertFalse(GameplayData.weapon("rf").mc().automatic(), "the rifle is per-click");
		assertTrue(GameplayData.weapon("revolve").mc().automatic(),
				"the paired revolvers must repeat while held");
		for (WeaponDefinition def : GameplayData.weapons().values()) {
			if (def.mc().automatic()) {
				assertTrue(def.original().shootingDelay() <= 0.16,
						def.id() + " is held-fire but its original delay is " + def.original().shootingDelay());
			} else {
				assertTrue(def.original().shootingDelay() >= 0.15,
						def.id() + " is per-click but its original delay is " + def.original().shootingDelay());
			}
		}
	}

	@Test
	void anchorRoundTripsToTheOriginalRuntimeValues() {
		WeaponDefinition.Mc mc = GameplayData.weapon("light_pistol").mc();
		assertEquals(6.0f, mc.damage(), 1e-6f, "the playable item must keep its old damage");
		assertEquals(32.0, mc.range(), 1e-6);
		assertEquals(12, mc.magazine());
		assertEquals(30, mc.reloadTicks());
		assertEquals(6, mc.fireRateTicks());
		assertEquals(10, mc.emptyMagazineCooldownTicks());
		assertEquals(1.0, mc.noise(), 1e-6);
		assertEquals("g2xmc:ammo_light", mc.ammoType());
		assertEquals(3.0, mc.spreadDegrees(), 1e-6, "the anchor keeps its 3-degree cone");
		assertEquals(0.0, mc.armourPierce(), 1e-9, "the light pistol has no AP rounds");
		assertFalse(mc.automatic(), "the light pistol is semi-automatic");
	}

	@Test
	void weaponIdsAreUniqueAndRuntimeValuesAreSane() {
		GameplayData.init();
		for (WeaponDefinition def : GameplayData.weapons().values()) {
			assertTrue(def.mc().damage() > 0 && def.mc().range() > 0, def.id());
			assertTrue(def.mc().magazine() > 0 && def.mc().fireRateTicks() > 0, def.id());
			assertFalse(def.blueprint().isBlank(), def.id() + " must record its original blueprint");
		}
	}

	// ---- skills -------------------------------------------------------------

	@Test
	void skillTableMatchesTheRuntimeCatalogue() {
		assertEquals(2, read(SKILLS).get("schema").getAsInt());
		assertEquals(12, GameplayData.skills().size(), "six characters x active/ultimate");
		assertEquals(GameplayData.skills().keySet(), Skills.all().keySet());
		for (var element : read(SKILLS).getAsJsonArray("skills")) {
			JsonObject row = element.getAsJsonObject();
			String id = row.get("id").getAsString();
			SkillDefinition def = GameplayData.skill(id);
			assertNotNull(def, id + " missing from the runtime catalogue");
			Skills.Def runtime = Skills.of(id);
			assertNotNull(runtime, id + " missing from Skills.of()");
			assertEquals(def.cooldownTicks(), runtime.cooldownTicks(), id + " cooldown drift");
			assertEquals(def.name(), runtime.name(), id + " name drift");
			assertEquals(def.owner(), runtime.owner(), id + " owner drift");
			assertFalse(def.description().isBlank(), id + " must document its effect");
			assertEquals(1, def.skillPointCost(), id + " keeps the original one-point unlock");
			assertEquals(id.endsWith("_ultimate") ? 3 : 1, def.maxLevel(), id + " max level");
		}
		for (var entry : Skills.all().entrySet()) {
			SkillDefinition def = Skills.definition(entry.getKey());
			assertNotNull(def, entry.getKey() + " missing from Skills.definition()");
			assertEquals(entry.getValue().owner(), def.owner());
			assertEquals(entry.getValue().cooldownTicks(), def.cooldownTicks());
			assertEquals(entry.getValue().name(), def.name());
		}
	}

	@Test
	void everySkillDefinitionIsBackedByACharacterAction() {
		for (String id : GameplayData.skills().keySet()) {
			CharacterActions.Action action = CharacterActions.current().action(id);
			assertNotNull(action, id + " must be declared by CharacterActions");
			assertEquals(id, action.effect(), id + " effect must be the stable skill id");
			assertEquals(id, GameplayData.skill(action.effect()).id());
			assertTrue(dev.g2xmc.skill.SkillExecutor.supports(id), id + " missing executor");
		}
		assertEquals(GameplayData.skills().keySet(), Skills.all().keySet());
	}

	@Test
	void characterSkillGroupsComeFromDataAndStayTwoPerCharacter() {
		assertEquals(List.of("aya_active", "aya_ultimate"), GameplayData.skillsOf("aya"));
		assertEquals(List.of("mmj_active", "mmj_ultimate"), GameplayData.skillsOf("mmj"));
		for (String id : List.of("aya", "mmj", "nue", "res", "ten", "yuk")) {
			List<String> skills = GameplayData.skillsOf(id);
			assertEquals(2, skills.size(), id + " has one active and one ultimate");
			assertEquals(id + "_active", skills.get(0), id + " active first");
			assertEquals(id + "_ultimate", skills.get(1), id + " ultimate second");
			for (String skillId : skills) {
				assertEquals(id, GameplayData.skill(skillId).owner(), skillId + " owner mismatch");
			}
			CharacterActions.CharacterEntry entry = CharacterActions.current().character(id);
			assertEquals(skills, entry.actions().stream().map(CharacterActions.Action::id).toList(),
					id + " data layout must match CharacterActions order");
		}
	}

	@Test
	void actionCooldownsMatchThePlanAtTwentyTicksPerSecond() {
		assertEquals(60 * 20, Skills.of("aya_active").cooldownTicks());
		assertEquals(900 * 20, Skills.of("aya_ultimate").cooldownTicks());
		assertEquals(150 * 20, Skills.of("mmj_active").cooldownTicks());
		assertEquals(900 * 20, Skills.of("mmj_ultimate").cooldownTicks());
		assertEquals(50 * 20, Skills.of("nue_active").cooldownTicks());
		assertEquals(900 * 20, Skills.of("nue_ultimate").cooldownTicks());
		assertEquals(60 * 20, Skills.of("res_active").cooldownTicks());
		assertEquals(60 * 20, Skills.of("res_ultimate").cooldownTicks());
		assertEquals(75 * 20, Skills.of("ten_active").cooldownTicks());
		assertEquals(900 * 20, Skills.of("ten_ultimate").cooldownTicks());
		assertEquals(0, Skills.of("yuk_active").cooldownTicks(), "yuk active has no cooldown");
		assertEquals(1500 * 20, Skills.of("yuk_ultimate").cooldownTicks());
	}
}
