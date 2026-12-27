package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Data-level guards for the Marker Jigsaw structures.
 *
 * <p>{@code size} must stay at 1 or more: {@code JigsawPlacement.addPieces}
 * only appends the collected pieces to the builder inside {@code if (maxDepth > 0)},
 * so a {@code size: 0} structure produces a valid generation point but an empty
 * {@code StructureStart} — the structure then silently never generates, and
 * {@code /locate} walks the whole search radius finding nothing.
 *
 * <p>{@code size} is also pinned to {@link dev.g2xmc.world.MarkerStructures#MAX_DEPTH}:
 * the debug builder assembles the same pieces with that depth, so the two would
 * silently disagree if one changed without the other.
 */
class MarkerStructureJsonTest {
	private static final String DIR = "/data/g2xmc/worldgen/structure/";
	private static final String POOLS = "/data/g2xmc/worldgen/template_pool/marker/";
	private static final String TAGS = "/data/g2xmc/tags/worldgen/biome/";

	@ParameterizedTest
	@ValueSource(strings = { "marker_overworld", "marker_nether", "marker_end" })
	void markerStructureIsAJigsawWithAtLeastOnePiece(String name) throws Exception {
		JsonObject json = read(name);

		assertEquals("minecraft:jigsaw", json.get("type").getAsString(), name + " must use the vanilla jigsaw type");
		assertEquals("g2xmc:marker/start" + (name.equals("marker_overworld") ? "" : name.substring(6)), json.get("start_pool").getAsString(), name + " start pool");
		assertTrue(json.has("project_start_to_heightmap") || json.has("start_height"),
				name + " needs an explicit start height");

		int size = json.get("size").getAsInt();
		assertTrue(size >= 1, name + " declares size " + size
				+ ", which yields an empty StructureStart and never generates");
		assertEquals(dev.g2xmc.world.MarkerStructures.MAX_DEPTH, size, name
				+ " must match MarkerStructures.MAX_DEPTH, otherwise worldgen and /g2 marker build different pieces");
	}

	/**
	 * The wing pool needs a rigid projection (a wing must not be re-levelled onto
	 * the terrain independently of the core) and at least two variants, otherwise
	 * "side wing" means a single repeated alcove.
	 */
	@Test
	void sidePoolOffersRigidWingVariants() throws Exception {
		JsonObject pool = readJson(POOLS + "side.json");
		assertEquals("minecraft:empty", pool.get("fallback").getAsString(),
				"an empty fallback keeps a wing optional rather than forcing a filler piece");

		JsonArray elements = pool.getAsJsonArray("elements");
		assertTrue(elements.size() >= 2, "a single wing variant would make every Marker identical");
		for (JsonElement element : elements) {
			JsonObject descriptor = element.getAsJsonObject().getAsJsonObject("element");
			assertEquals("minecraft:single_pool_element", descriptor.get("element_type").getAsString(),
					"wings are single template pieces");
			assertEquals("rigid", descriptor.get("projection").getAsString(),
					"a rigid wing keeps its floor flush with the core platform");
			String location = descriptor.get("location").getAsString();
			assertTrue(location.startsWith("g2xmc:marker/side"),
					"unexpected wing template: " + location);
		}
	}

	/**
	 * The overworld Marker must not generate under water. {@code #minecraft:is_overworld}
	 * contains every ocean and river, so the structure points at our own land tag;
	 * that tag in turn must never pull in a water or cave biome.
	 */
	@Test
	void overworldMarkerIsRestrictedToLandBiomes() throws Exception {
		JsonObject structure = read("marker_overworld");
		assertEquals("#g2xmc:marker_land", structure.get("biomes").getAsString(),
				"marker_overworld must use the land-only biome tag, not #minecraft:is_overworld");

		JsonObject tag = readJson(TAGS + "marker_land.json");
		List<String> values = new ArrayList<>();
		tag.getAsJsonArray("values").forEach(entry -> values.add(entry.getAsString()));

		assertFalse(values.contains("#minecraft:is_overworld"),
				"#minecraft:is_overworld contains oceans and rivers");
		assertFalse(values.contains("#minecraft:is_ocean"), "ocean biomes would drown the Marker");
		assertFalse(values.contains("#minecraft:is_river"), "river biomes would waterlog the Marker");

		for (String value : values) {
			String path = value.startsWith("#") ? value : value.substring(value.indexOf(':') + 1);
			assertFalse(path.endsWith("_ocean") || path.equals("ocean") || path.equals("river")
					|| path.equals("frozen_river"), "water biome leaked into marker_land: " + value);
			assertFalse(path.contains("_caves") || path.equals("deep_dark"),
					"cave biome leaked into marker_land: " + value);
		}

		assertTrue(values.contains("minecraft:plains"), "plains must host Markers");
		assertTrue(values.contains("#minecraft:is_forest"), "forests must host Markers");
	}

	@Test
	void netherMarkerDoesNotProjectOntoTheRoof() throws Exception {
		JsonObject json = read("marker_nether");
		assertTrue(!json.has("project_start_to_heightmap"),
				"in the nether WORLD_SURFACE_WG is the bedrock roof; the nether Marker must use an absolute Y");
		assertEquals(33, json.getAsJsonObject("start_height").get("absolute").getAsInt() + 3,
				"nether Marker should sit just above the lava sea, like a bastion");
	}

	/**
	 * Terrain adaptation stays {@code beard_thin}; this has been measured, not guessed.
	 *
	 * <p>{@code Beardifier.compute} feeds {@code BEARD_THIN} and {@code BEARD_BOX} from the
	 * same {@code dyToGround} term, the same {@code BEARD_KERNEL} (a symmetric
	 * {@code exp(-d^2/16)} kernel) and the same {@code value} factor. Only the vertical
	 * distance entering the kernel differs, and for {@code BEARD_BOX} that distance is
	 * {@code |blockY - groundY|} where {@code BEARD_THIN} uses {@code blockY - groundY} —
	 * equal in magnitude, so every block at or below the ground line gets a bit-identical
	 * contribution (verified numerically over depths 1–10 and four horizontal offsets).
	 * {@code beard_box} therefore cannot close a gap under the base, which is the only
	 * reason to consider it. Above the platform it carves air 3–4× harder across the full
	 * 12-block kernel radius, i.e. it strips more surrounding terrain and vegetation.
	 *
	 * <p>A/B on seed {@code g2xmc-marker-ab}, 8 Markers ({@code tools/check_marker_sites.py}):
	 * {@code beard_thin} already settles all 49 base columns at spread 0 and leaves the
	 * ring at 1/2/4 blocks flush (drop 0.0 except one site at 1.0). Vanilla likewise uses
	 * {@code beard_thin} for every surface structure and reserves {@code beard_box} for the
	 * ancient city. Keep it.
	 */
	@ParameterizedTest
	@ValueSource(strings = { "marker_overworld", "marker_nether", "marker_end" })
	void markerKeepsBeardThinTerrainAdaptation(String name) throws Exception {
		JsonObject json = read(name);

		assertTrue(json.has("terrain_adaptation"), name + " must declare terrain_adaptation");
		assertEquals("beard_thin", json.get("terrain_adaptation").getAsString(),
				name + " must keep beard_thin: beard_box is identical below the ground line and"
						+ " carves 3-4x harder above it, so it cannot fix an overhang");
	}

	private static JsonObject read(String name) throws Exception {
		return readJson(DIR + name + ".json");
	}

	private static JsonObject readJson(String path) throws Exception {
		try (InputStream in = MarkerStructureJsonTest.class.getResourceAsStream(path)) {
			assertNotNull(in, "missing resource: " + path);
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				return JsonParser.parseReader(reader).getAsJsonObject();
			}
		}
	}
}
