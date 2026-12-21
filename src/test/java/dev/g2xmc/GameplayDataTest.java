package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;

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
	void armourPiercingAndAutomaticFollowTheOriginalTable() {
		// 内容清单 §2: AP ammo ignores armour. Weapons that the content list marks as
		// AP-capable (rifle / LMG / heavy pistol) carry a non-zero fraction; the
		// light pistol, shotgun and camera do not.
		assertEquals(0.0, GameplayData.weapon("light_pistol").mc().armourPierce(), 1e-9);
		assertTrue(GameplayData.weapon("rf").mc().armourPierce() > 0.0, "the rifle carries AP rounds");
		assertTrue(GameplayData.weapon("lmg").mc().armourPierce() > 0.0, "the LMG carries AP rounds");

		// Automatic is an authored flag recorded per row (see weapons.json
		// automatic_conversion): only the 0.1 s weapons are held-fire. Assert the
		// rule on the rows the table documents as automatic.
		assertTrue(GameplayData.weapon("smg").mc().automatic(), "the SMG is held-fire");
		assertTrue(GameplayData.weapon("ar").mc().automatic(), "the AR is held-fire");
		assertTrue(GameplayData.weapon("lmg").mc().automatic(), "the LMG is held-fire");
		assertFalse(GameplayData.weapon("rf").mc().automatic(), "the rifle is per-click");
		assertFalse(GameplayData.weapon("revolve").mc().automatic(),
				"the revolver is per-click even though its hammer pull is fast");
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
		assertEquals(1, read(SKILLS).get("schema").getAsInt());
		assertEquals(4, GameplayData.skills().size(), "the original four effect templates stay frozen");
		for (var element : read(SKILLS).getAsJsonArray("skills")) {
			String id = element.getAsJsonObject().get("id").getAsString();
			SkillDefinition def = GameplayData.skill(id);
			assertNotNull(def, id + " missing from the runtime catalogue");
			assertNotNull(Skills.of(id), id + " missing from Skills.of()");
			assertEquals(def.cooldownTicks(), Skills.of(id).cooldownTicks(), id + " cooldown drift");
			assertEquals(def.name(), Skills.of(id).name(), id + " name drift");
			assertEquals(def.owner(), Skills.of(id).owner(), id + " owner drift");
		}
		assertEquals(4, Skills.all().keySet().stream().filter(GameplayData.skills()::containsKey).count());
		assertEquals(13, Skills.all().size());
		for (var entry : Skills.all().entrySet()) {
			SkillDefinition def = Skills.definition(entry.getKey());
			assertEquals(entry.getValue().owner(), def.owner());
			assertEquals(entry.getValue().cooldownTicks(), def.cooldownTicks());
			assertTrue(def.skillPointCost() > 0);
		}
	}

	@Test
	void everyDataSkillStillHasAnEffectImplementation() {
		// SkillExecutor dispatches effects by id in a switch. A definition without a
		// case would silently return false at runtime, so lock the two sets together.
		Path source = Path.of("src/main/java/dev/g2xmc/skill/SkillExecutor.java");
		String text;
		try {
			text = Files.readString(source, StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new AssertionError("could not read " + source, e);
		}
		Set<String> implemented = java.util.regex.Pattern.compile("case\\s+\"([a-z_]+)\"\\s*->")
				.matcher(text).results().map(m -> m.group(1)).collect(Collectors.toSet());
		assertEquals(Set.of("wind_dash", "wind_blade", "iron_wall", "shield_bash"), implemented,
				"SkillExecutor's effect switch must cover exactly the JSON skills");
		assertEquals(implemented, GameplayData.skills().keySet(),
				"every JSON skill needs an effect case and no case may be orphaned");
	}

	@Test
	void characterSkillGroupsComeFromDataAndStayTwoPerCharacter() {
		assertEquals(java.util.List.of("wind_dash", "wind_blade"), GameplayData.skillsOf("aya"));
		assertEquals(java.util.List.of("iron_wall", "shield_bash"), GameplayData.skillsOf("mmj"));
		for (var element : read(SKILLS).getAsJsonArray("characters")) {
			String id = element.getAsJsonObject().get("id").getAsString();
			assertEquals(2, GameplayData.skillsOf(id).size(), id + " has 2 R/V slots");
			for (String skillId : GameplayData.skillsOf(id)) {
				assertEquals(id, GameplayData.skill(skillId).owner(), skillId + " owner mismatch");
			}
		}
	}

	@Test
	void originalCdTableIsConvertedAtTwentyTicksPerSecond() {
		JsonObject ref = read(SKILLS).getAsJsonObject("reference");
		JsonArray seconds = ref.getAsJsonArray("table_skill_CD_seconds");
		JsonArray ticks = ref.getAsJsonArray("table_skill_CD_ticks");
		assertEquals(6, seconds.size());
		assertEquals(seconds.size(), ticks.size());
		for (int i = 0; i < seconds.size(); i++) {
			assertEquals(Math.round(seconds.get(i).getAsDouble() * 20), ticks.get(i).getAsInt(),
					"CD row " + i + " must use 1 s = 20 ticks");
		}
		assertEquals(3, ref.getAsJsonObject("original_assets").getAsJsonArray("aya").size(),
				"aya: wind / hammer / armour");
		assertEquals(2, ref.getAsJsonObject("original_assets").getAsJsonArray("mmj").size(),
				"mmj: shield / sword");
	}

	@Test
	void runtimeCooldownsAreUnchangedByTheDataMigration() {
		assertEquals(160, Skills.of("wind_dash").cooldownTicks());
		assertEquals(120, Skills.of("wind_blade").cooldownTicks());
		assertEquals(400, Skills.of("iron_wall").cooldownTicks());
		assertEquals(200, Skills.of("shield_bash").cooldownTicks());
	}
}
