package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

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
 */
class MarkerStructureJsonTest {
	private static final String DIR = "/data/g2xmc/worldgen/structure/";

	@ParameterizedTest
	@ValueSource(strings = { "marker_overworld", "marker_nether", "marker_end" })
	void markerStructureIsAJigsawWithAtLeastOnePiece(String name) throws Exception {
		JsonObject json = read(name);

		assertEquals("minecraft:jigsaw", json.get("type").getAsString(), name + " must use the vanilla jigsaw type");
		assertEquals("g2xmc:marker/start", json.get("start_pool").getAsString(), name + " start pool");
		assertTrue(json.has("project_start_to_heightmap") || json.has("start_height"),
				name + " needs an explicit start height");

		int size = json.get("size").getAsInt();
		assertTrue(size >= 1, name + " declares size " + size
				+ ", which yields an empty StructureStart and never generates");
	}

	@Test
	void netherMarkerDoesNotProjectOntoTheRoof() throws Exception {
		JsonObject json = read("marker_nether");
		assertTrue(!json.has("project_start_to_heightmap"),
				"in the nether WORLD_SURFACE_WG is the bedrock roof; the nether Marker must use an absolute Y");
		assertEquals(33, json.getAsJsonObject("start_height").get("absolute").getAsInt(),
				"nether Marker should sit just above the lava sea, like a bastion");
	}

	private static JsonObject read(String name) throws Exception {
		String path = DIR + name + ".json";
		try (InputStream in = MarkerStructureJsonTest.class.getResourceAsStream(path)) {
			assertNotNull(in, "missing structure definition: " + path);
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				return JsonParser.parseReader(reader).getAsJsonObject();
			}
		}
	}
}
