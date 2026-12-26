package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Pure data checks for the survival recipes and facility resources. */
class SurvivalRecipeResourcesTest {
	private static final Path ASSET_ROOT = Path.of("src/main/resources/assets");
	private static final Path ASSETS = ASSET_ROOT.resolve("g2xmc");
	private static final Path DATA = Path.of("src/main/resources/data/g2xmc");
	private static final Path RECIPES = DATA.resolve("recipe");
	private static final Path BLOCK_LOOT = DATA.resolve("loot_table/blocks");
	private static final Pattern ID = Pattern.compile("[a-z0-9_]+:[a-z0-9_/]+");
	private static final Pattern TAG = Pattern.compile("#[a-z0-9_]+:[a-z0-9_/]+");

	private static final List<String> REQUIRED_RECIPES = List.of(
			"facility_frame", "communication_core", "camp_terminal", "signal_compass",
			"weapon_vault", "ammo_press", "disassembly_machine",
			"raccoon_market", "warehouse", "respec_station", "weapon_bench",
			"armor_bench", "commission_board");
	private static final Set<String> BLOCK_RECIPES = Set.of(
			"camp_terminal", "weapon_vault", "ammo_press", "disassembly_machine",
			"raccoon_market", "warehouse", "respec_station", "weapon_bench",
			"armor_bench", "commission_board");
	private static final Set<String> ITEM_ONLY_RECIPES = Set.of(
			"facility_frame", "communication_core", "signal_compass");
	private static final Set<String> DROPPING_BLOCKS = Set.of(
			"ammo_press", "disassembly_machine", "weapon_vault",
			"raccoon_market", "warehouse", "respec_station", "weapon_bench",
			"armor_bench", "commission_board");

	@Test
	void requiredRecipesExistOnceAndAreWellFormed() throws IOException {
		Map<String, List<String>> outputs = new HashMap<>();
		for (Path file : jsonFiles(RECIPES)) {
			JsonObject recipe = readJson(file).getAsJsonObject();
			String type = recipe.get("type").getAsString();
			JsonObject result = recipe.getAsJsonObject("result");
			assertNotNull(result, file + " result");
			String output = result.get("id").getAsString();
			assertTrue(ID.matcher(output).matches(), file + " result id " + output);
			int count = result.has("count") ? result.get("count").getAsInt() : 1;
			assertTrue(count > 0, file + " result count");
			validateIngredients(file, type, recipe);
			outputs.computeIfAbsent(output, ignored -> new ArrayList<>())
					.add(file.getFileName().toString());
			validateOutputResources(output, file);
		}
		for (String required : REQUIRED_RECIPES) {
			List<String> files = outputs.get("g2xmc:" + required);
			assertTrue(files != null && files.size() == 1,
					"expected exactly one recipe for g2xmc:" + required + ", got " + files);
		}
		for (Map.Entry<String, List<String>> entry : outputs.entrySet()) {
			assertEquals(1, entry.getValue().size(),
					"duplicate recipes for " + entry.getKey() + ": " + entry.getValue());
		}
	}

	@Test
	void recipesFollowThePlannedUnlocks() throws IOException {
		JsonObject frame = readJson(RECIPES.resolve("facility_frame.json")).getAsJsonObject();
		assertEquals("minecraft:crafting_shaped", frame.get("type").getAsString());
		JsonArray pattern = frame.getAsJsonArray("pattern");
		assertEquals(3, pattern.size());
		assertEquals("ISI,SCS,ISI", joinPattern(pattern));
		JsonObject key = frame.getAsJsonObject("key");
		assertEquals("minecraft:iron_ingot", key.get("I").getAsString());
		assertEquals("minecraft:stick", key.get("S").getAsString());
		assertEquals("minecraft:crafting_table", key.get("C").getAsString());

		assertEquals(Set.of("minecraft:nether_star", "minecraft:lightning_rod",
				"minecraft:shulker_shell", "minecraft:redstone"), recipeIds("communication_core"));
		assertEquals(Set.of("g2xmc:facility_frame", "g2xmc:communication_core"),
				recipeIds("camp_terminal"));
		assertEquals(Set.of("g2xmc:communication_core", "minecraft:compass"),
				recipeIds("signal_compass"));
		assertEquals(Set.of("g2xmc:facility_frame", "minecraft:iron_ingot",
				"minecraft:gunpowder"), recipeIds("weapon_vault"));
		assertEquals(Set.of("g2xmc:facility_frame", "minecraft:grindstone",
				"minecraft:blast_furnace"), recipeIds("ammo_press"));
		for (String station : List.of("raccoon_market", "warehouse", "respec_station",
				"weapon_bench", "armor_bench", "commission_board", "disassembly_machine")) {
			assertTrue(recipeIds(station).contains("g2xmc:facility_frame"),
					station + " must be crafted from facility_frame");
		}
	}

	@Test
	void blockLootTablesDoNotDuplicateDrops() throws IOException {
		Set<String> expected = DROPPING_BLOCKS;
		Set<String> present = new HashSet<>();
		for (Path file : jsonFiles(BLOCK_LOOT)) {
			String id = file.getFileName().toString().replace(".json", "");
			present.add(id);
			JsonObject table = readJson(file).getAsJsonObject();
			assertEquals("minecraft:block", table.get("type").getAsString(), file + " type");
			JsonArray pools = table.getAsJsonArray("pools");
			assertEquals(1, pools.size(), file + " pool count");
			JsonObject pool = pools.get(0).getAsJsonObject();
			assertEquals(1, pool.get("rolls").getAsInt(), file + " rolls");
			JsonArray entries = pool.getAsJsonArray("entries");
			assertEquals(1, entries.size(), file + " entry count");
			JsonObject entry = entries.get(0).getAsJsonObject();
			assertEquals("minecraft:item", entry.get("type").getAsString(), file + " entry type");
			assertEquals("g2xmc:" + id, entry.get("name").getAsString(), file + " drop");
		}
		assertTrue(present.containsAll(expected),
				"missing block loot tables: " + missing(expected, present));
		for (String noDrop : Set.of("camp_terminal")) {
			assertFalse(present.contains(noDrop),
					"block uses noLootTable(); do not add a drop for " + noDrop);
		}
	}

	@Test
	void droppingBlocksAreMineableWithPickaxe() throws IOException {
		JsonObject tag = readJson(Path.of("src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json"))
				.getAsJsonObject();
		Set<String> values = new HashSet<>();
		for (JsonElement value : tag.getAsJsonArray("values")) {
			values.add(value.getAsString());
		}
		for (String id : DROPPING_BLOCKS) {
			assertTrue(values.contains("g2xmc:" + id), "pickaxe tag missing g2xmc:" + id);
		}
	}

	@Test
	void facilityResourcesHaveNamesInBothLanguages() throws IOException {
		for (String lang : List.of("zh_cn", "en_us")) {
			JsonObject translations = readJson(ASSETS.resolve("lang/" + lang + ".json"))
					.getAsJsonObject();
			for (String id : ITEM_ONLY_RECIPES) {
				requireText(translations, "item.g2xmc." + id, lang);
			}
			for (String id : BLOCK_RECIPES) {
				requireText(translations, "block.g2xmc." + id, lang);
			}
		}
	}

	private static void validateIngredients(Path file, String type, JsonObject recipe) {
		if ("minecraft:crafting_shaped".equals(type)) {
			JsonArray pattern = recipe.getAsJsonArray("pattern");
			assertNotNull(pattern, file + " pattern");
			assertTrue(pattern.size() >= 1 && pattern.size() <= 3, file + " pattern rows");
			JsonObject key = recipe.getAsJsonObject("key");
			assertNotNull(key, file + " key");
			assertFalse(key.isEmpty(), file + " key");
			int width = -1;
			Set<String> used = new HashSet<>();
			for (JsonElement rowElement : pattern) {
				String row = rowElement.getAsString();
				assertTrue(row.length() >= 1 && row.length() <= 3, file + " pattern width");
				if (width < 0) {
					width = row.length();
				}
				assertEquals(width, row.length(), file + " ragged pattern");
				for (char symbol : row.toCharArray()) {
					if (symbol == ' ') {
						continue;
					}
					String name = String.valueOf(symbol);
					assertTrue(key.has(name), file + " missing key " + name);
					used.add(name);
				}
			}
			assertEquals(key.keySet(), used, file + " unused key entries");
			for (Map.Entry<String, JsonElement> entry : key.entrySet()) {
				validateIngredient(file, entry.getValue());
			}
		} else if ("minecraft:crafting_shapeless".equals(type)) {
			JsonArray ingredients = recipe.getAsJsonArray("ingredients");
			assertNotNull(ingredients, file + " ingredients");
			assertTrue(ingredients.size() >= 1 && ingredients.size() <= 9,
					file + " ingredient count");
			for (JsonElement ingredient : ingredients) {
				validateIngredient(file, ingredient);
			}
		} else {
			throw new AssertionError(file + " unsupported recipe type " + type);
		}
	}

	private static void validateIngredient(Path file, JsonElement ingredient) {
		if (ingredient.isJsonPrimitive()) {
			validateIngredientId(file, ingredient.getAsString());
		} else if (ingredient.isJsonArray()) {
			JsonArray options = ingredient.getAsJsonArray();
			assertFalse(options.isEmpty(), file + " empty ingredient alternatives");
			for (JsonElement option : options) {
				validateIngredient(file, option);
			}
		} else {
			throw new AssertionError(file + " unsupported ingredient " + ingredient);
		}
	}

	private static void validateIngredientId(Path file, String id) {
		if (id.startsWith("#")) {
			assertTrue(TAG.matcher(id).matches(), file + " tag " + id);
			return;
		}
		assertTrue(ID.matcher(id).matches(), file + " ingredient id " + id);
		if (id.startsWith("g2xmc:")) {
			Path definition = ASSETS.resolve("items/" + id.substring("g2xmc:".length()) + ".json");
			assertTrue(Files.isRegularFile(definition),
					file + " ingredient has no visible item definition: " + id);
		}
	}

	private static void validateOutputResources(String output, Path file) throws IOException {
		assertTrue(output.startsWith("g2xmc:"), file + " output must be a mod item: " + output);
		String id = output.substring("g2xmc:".length());
		Path definition = ASSETS.resolve("items/" + id + ".json");
		assertTrue(Files.isRegularFile(definition), file + " missing items JSON for " + id);
		JsonObject modelRef = readJson(definition).getAsJsonObject().getAsJsonObject("model");
		assertNotNull(modelRef, definition + " model");
		if ("signal_compass".equals(id)) {
			assertEquals("minecraft:range_dispatch", modelRef.get("type").getAsString());
			assertEquals("g2xmc:signal_direction", modelRef.get("property").getAsString());
			var entries = modelRef.getAsJsonArray("entries");
			assertEquals(33, entries.size());
			for (int i = 0; i <= 32; i++) {
				var entry = entries.get(i).getAsJsonObject();
				assertEquals(Math.max(0, i - .5), entry.get("threshold").getAsDouble());
				var frame = entry.getAsJsonObject("model");
				assertEquals("minecraft:item/compass_%02d".formatted((i + 16) % 32), frame.get("model").getAsString());
				assertEquals(1, frame.getAsJsonArray("tints").size());
			}
			return;
		}
		Path itemModel = modelPath(modelRef.get("model").getAsString());
		assertTrue(Files.isRegularFile(itemModel), definition + " missing model " + itemModel);
		if (BLOCK_RECIPES.contains(id)) {
			Path statePath = ASSETS.resolve("blockstates/" + id + ".json");
			assertTrue(Files.isRegularFile(statePath), file + " missing blockstate for " + id);
			JsonObject variants = readJson(statePath).getAsJsonObject().getAsJsonObject("variants");
			assertNotNull(variants, statePath + " variants");
			assertFalse(variants.isEmpty(), statePath + " variants");
			for (Map.Entry<String, JsonElement> entry : variants.entrySet()) {
				JsonObject variant = entry.getValue().getAsJsonObject();
				Path blockModel = modelPath(variant.get("model").getAsString());
				assertTrue(Files.isRegularFile(blockModel),
						statePath + " missing block model " + blockModel);
			}
		}
	}

	private static Set<String> recipeIds(String name) throws IOException {
		JsonObject recipe = readJson(RECIPES.resolve(name + ".json")).getAsJsonObject();
		Set<String> ids = new HashSet<>();
		if (recipe.has("ingredients")) {
			for (JsonElement ingredient : recipe.getAsJsonArray("ingredients")) {
				ids.add(ingredient.getAsString());
			}
		} else {
			for (Map.Entry<String, JsonElement> entry : recipe.getAsJsonObject("key").entrySet()) {
				ids.add(entry.getValue().getAsString());
			}
		}
		return ids;
	}

	private static String joinPattern(JsonArray pattern) {
		List<String> rows = new ArrayList<>();
		for (JsonElement row : pattern) {
			rows.add(row.getAsString());
		}
		return String.join(",", rows);
	}

	private static Path modelPath(String modelId) {
		String[] parts = modelId.split(":", 2);
		assertEquals(2, parts.length, "model id " + modelId);
		return ASSET_ROOT.resolve(parts[0]).resolve("models").resolve(parts[1] + ".json");
	}

	private static void requireText(JsonObject translations, String key, String lang) {
		assertTrue(translations.has(key), lang + " missing translation " + key);
		assertFalse(translations.get(key).getAsString().isBlank(),
				lang + " blank translation " + key);
	}

	private static Set<String> missing(Set<String> expected, Set<String> present) {
		Set<String> out = new HashSet<>(expected);
		out.removeAll(present);
		return out;
	}

	private static List<Path> jsonFiles(Path directory) throws IOException {
		assertTrue(Files.isDirectory(directory), "missing directory " + directory);
		try (Stream<Path> files = Files.list(directory)) {
			return files.filter(path -> path.getFileName().toString().endsWith(".json"))
					.sorted()
					.toList();
		}
	}

	private static JsonElement readJson(Path path) throws IOException {
		return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
	}
}
