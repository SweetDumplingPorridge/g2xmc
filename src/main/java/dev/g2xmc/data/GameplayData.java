package dev.g2xmc.data;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Immutable, read-only catalogue of weapon and skill definitions.
 *
 * <p>The tables live in {@code data/g2xmc/gameplay/*.json} and are read from the
 * classpath, so the mod jar is self-contained and no external directory (or UE
 * tooling) is needed at runtime. Loading is lazy and idempotent: it happens on
 * the first access, which may be triggered by {@code G2Items}' static fields
 * before {@code ModInitializer} runs. {@link #init()} exists so the entrypoint can
 * fail fast with a clear error during startup.
 *
 * <p>Only JDK + Gson (already on Minecraft's compile classpath) are used, and
 * no Minecraft class is referenced here, which keeps the whole catalogue
 * unit-testable without a game bootstrap.
 */
public final class GameplayData {
	private static final String WEAPONS_RESOURCE = "/data/g2xmc/gameplay/weapons.json";
	private static final String SKILLS_RESOURCE = "/data/g2xmc/gameplay/skills.json";

	private static final Map<String, WeaponDefinition> WEAPONS = loadWeapons();
	private static final Map<String, SkillDefinition> SKILLS = loadSkills();
	private static final Map<String, List<String>> CHARACTER_SKILLS = loadCharacterSkills();

	private GameplayData() {
	}

	/** Forces class initialisation so a broken table fails during mod startup. */
	public static void init() {
		if (WEAPONS.isEmpty() || SKILLS.isEmpty()) {
			throw new IllegalStateException("gameplay definition tables are empty");
		}
	}

	public static WeaponDefinition weapon(String id) {
		return WEAPONS.get(id);
	}

	public static Map<String, WeaponDefinition> weapons() {
		return WEAPONS;
	}

	public static SkillDefinition skill(String id) {
		return SKILLS.get(id);
	}

	public static Map<String, SkillDefinition> skills() {
		return SKILLS;
	}

	/** Skill ids in their declared order, for a given character. */
	public static List<String> skillsOf(String characterId) {
		return CHARACTER_SKILLS.getOrDefault(characterId, List.of());
	}

	private static Map<String, WeaponDefinition> loadWeapons() {
		JsonObject root = read(WEAPONS_RESOURCE);
		requireSchema(root, "weapons.json", 1);
		JsonArray rows = array(root, "weapons", "weapons.json");
		Map<String, WeaponDefinition> out = new LinkedHashMap<>();
		for (JsonElement element : rows) {
			JsonObject row = element.getAsJsonObject();
			String id = string(row, "id", "weapon");
			JsonObject source = obj(row, "original", id);
			JsonObject mc = obj(row, "mc", id);
			WeaponDefinition def = new WeaponDefinition(
					id,
					integer(row, "source_row", id),
					string(row, "blueprint", id),
					new WeaponDefinition.Mc(
							number(mc, "damage", id).floatValue(),
							number(mc, "range", id).doubleValue(),
							integer(mc, "magazine", id),
							integer(mc, "reload_ticks", id),
							integer(mc, "fire_rate_ticks", id),
							integer(mc, "empty_magazine_cooldown_ticks", id),
							number(mc, "spread", id).doubleValue(),
							number(mc, "noise", id).doubleValue(),
							string(mc, "ammo_type", id)),
					new WeaponDefinition.Original(
							number(source, "gun_damage", id).doubleValue(),
							number(source, "shooting_delay", id).doubleValue(),
							number(source, "shooting_spread", id).doubleValue(),
							number(source, "shooting_range", id).doubleValue(),
							number(source, "reload_time", id).doubleValue(),
							integer(source, "ammo_max", id)));
			validate(id, def);
			if (out.putIfAbsent(id, def) != null) {
				throw new IllegalStateException("duplicate weapon id in " + WEAPONS_RESOURCE + ": " + id);
			}
		}
		if (!out.containsKey("light_pistol")) {
			throw new IllegalStateException(WEAPONS_RESOURCE + " is missing the light_pistol anchor");
		}
		return Collections.unmodifiableMap(out);
	}

	private static void validate(String id, WeaponDefinition def) {
		WeaponDefinition.Mc mc = def.mc();
		if (mc.damage() <= 0 || mc.range() <= 0 || mc.magazine() <= 0 || mc.fireRateTicks() <= 0
				|| mc.reloadTicks() < 0 || mc.emptyMagazineCooldownTicks() < 0) {
			throw new IllegalStateException("weapon " + id + " has a non-positive runtime value");
		}
	}

	private static Map<String, SkillDefinition> loadSkills() {
		JsonObject root = read(SKILLS_RESOURCE);
		requireSchema(root, "skills.json", 1);
		JsonArray rows = array(root, "skills", "skills.json");
		Map<String, SkillDefinition> out = new LinkedHashMap<>();
		for (JsonElement element : rows) {
			JsonObject row = element.getAsJsonObject();
			String id = string(row, "id", "skill");
			SkillDefinition def = new SkillDefinition(
					id,
					string(row, "name", id),
					string(row, "owner", id),
					integer(row, "cooldown_ticks", id),
					integer(row, "cost", id),
					number(row, "power", id).doubleValue(),
					integer(row, "max_level", id),
					number(row, "gain_per_level", id).doubleValue(),
					integer(row, "unlock_level", id),
					integer(row, "skill_point_cost", id),
					string(row, "source_asset", id));
			if (def.cooldownTicks() <= 0) {
				throw new IllegalStateException("skill " + id + " has a non-positive cooldown");
			}
			if (out.putIfAbsent(id, def) != null) {
				throw new IllegalStateException("duplicate skill id in " + SKILLS_RESOURCE + ": " + id);
			}
		}
		return Collections.unmodifiableMap(out);
	}

	private static Map<String, List<String>> loadCharacterSkills() {
		JsonObject root = read(SKILLS_RESOURCE);
		JsonArray rows = array(root, "characters", "skills.json");
		Map<String, List<String>> out = new LinkedHashMap<>();
		for (JsonElement element : rows) {
			JsonObject row = element.getAsJsonObject();
			String id = string(row, "id", "character");
			List<String> ids = new java.util.ArrayList<>();
			for (JsonElement skill : array(row, "skills", id)) {
				String skillId = skill.getAsString();
				if (!SKILLS.containsKey(skillId)) {
					throw new IllegalStateException("character " + id + " references unknown skill " + skillId);
				}
				if (!SKILLS.get(skillId).owner().equals(id)) {
					throw new IllegalStateException("skill " + skillId + " is owned by "
							+ SKILLS.get(skillId).owner() + ", not " + id);
				}
				ids.add(skillId);
			}
			out.put(id, List.copyOf(ids));
		}
		return Collections.unmodifiableMap(out);
	}

	private static JsonObject read(String resource) {
		try (InputStream in = GameplayData.class.getResourceAsStream(resource)) {
			if (in == null) {
				throw new IllegalStateException("missing gameplay definition resource: " + resource);
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				return JsonParser.parseReader(reader).getAsJsonObject();
			}
		} catch (IOException e) {
			throw new IllegalStateException("could not read " + resource, e);
		}
	}

	private static void requireSchema(JsonObject root, String name, int expected) {
		if (integer(root, "schema", name) != expected) {
			throw new IllegalStateException(name + " has an unsupported schema version");
		}
	}

	private static JsonObject obj(JsonObject parent, String key, String context) {
		JsonElement value = parent.get(key);
		if (value == null || !value.isJsonObject()) {
			throw new IllegalStateException(context + ": missing object '" + key + "'");
		}
		return value.getAsJsonObject();
	}

	private static JsonArray array(JsonObject parent, String key, String context) {
		JsonElement value = parent.get(key);
		if (value == null || !value.isJsonArray() || value.getAsJsonArray().isEmpty()) {
			throw new IllegalStateException(context + ": missing/empty array '" + key + "'");
		}
		return value.getAsJsonArray();
	}

	private static String string(JsonObject parent, String key, String context) {
		JsonElement value = parent.get(key);
		if (value == null || value.isJsonNull()) {
			throw new IllegalStateException(context + ": missing string '" + key + "'");
		}
		return value.getAsString();
	}

	private static int integer(JsonObject parent, String key, String context) {
		JsonElement value = parent.get(key);
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(context + ": missing integer '" + key + "'");
		}
		return value.getAsInt();
	}

	private static Number number(JsonObject parent, String key, String context) {
		JsonElement value = parent.get(key);
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(context + ": missing number '" + key + "'");
		}
		return value.getAsNumber();
	}
}
