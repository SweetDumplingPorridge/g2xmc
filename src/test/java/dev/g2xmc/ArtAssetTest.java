package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/**
 * Locks the v0.2 art delivery: the eight reworked textures must be present with
 * the exact dimensions the renderers expect, and the field armour must point at
 * our own equipment asset instead of vanilla iron.
 *
 * <p>These are cheap structural checks (file presence + PNG header + JSON text).
 * They cannot tell whether the art looks right, but they catch the two failure
 * modes that are actually silent in game: a texture that did not get merged, and
 * armour still resolving to `minecraft:iron` so the redraw never shows.
 */
class ArtAssetTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/g2xmc");

	private static int[] pngSize(Path path) throws IOException {
		byte[] header = new byte[24];
		try (InputStream in = Files.newInputStream(path)) {
			int read = in.readNBytes(header, 0, 24);
			assertEquals(24, read, "truncated PNG: " + path);
		}
		assertEquals((byte) 0x89, header[0], "not a PNG: " + path);
		assertEquals((byte) 'P', header[1], "not a PNG: " + path);
		int w = ((header[16] & 0xFF) << 24) | ((header[17] & 0xFF) << 16)
				| ((header[18] & 0xFF) << 8) | (header[19] & 0xFF);
		int h = ((header[20] & 0xFF) << 24) | ((header[21] & 0xFF) << 16)
				| ((header[22] & 0xFF) << 8) | (header[23] & 0xFF);
		return new int[] { w, h };
	}

	@Test
	void v02TexturesAreMergedAtTheExpectedSizes() throws IOException {
		// Note: file existence is checked here, not in a GameTest: Gradle's test
		// worker runs with the repository root as its working directory, while the
		// GameTest server runs from run/gametest, where a relative source path does
		// not resolve. This is the same pattern ItemResourcesTest already uses.
		checkPng("textures/block/ammo_press.png", 16, 16);
		checkPng("textures/block/necro_spawner.png", 16, 16);

		// Vanilla mob UV layout, 64x32 — not 64x64.
		checkPng("textures/entity/necromorph_skeleton.png", 64, 32);
		checkPng("textures/entity/necromorph_spider.png", 64, 32);
		checkPng("textures/entity/necromorph_creeper.png", 64, 32);
		checkPng("textures/entity/necromorph_enderman.png", 64, 32);

		// Worn-armour layers (vanilla humanoid UV).
		checkPng("textures/entity/equipment/humanoid/field.png", 64, 32);
		checkPng("textures/entity/equipment/humanoid_leggings/field.png", 64, 32);
	}

	private static void checkPng(String rel, int expectedWidth, int expectedHeight) throws IOException {
		Path path = ASSETS.resolve(rel);
		assertTrue(Files.exists(path), "missing merged texture: " + rel);
		int[] size = pngSize(path);
		assertEquals(expectedWidth, size[0], rel + " width");
		assertEquals(expectedHeight, size[1], rel + " height");
	}

	@Test
	void fieldEquipmentAssetCoversBothHumanoidLayers() throws IOException {
		Path path = ASSETS.resolve("equipment/field.json");
		assertTrue(Files.exists(path), "the field armour equipment asset is missing");
		String json = Files.readString(path, StandardCharsets.UTF_8);
		assertTrue(json.contains("\"humanoid\""), "asset must define the humanoid layer");
		assertTrue(json.contains("\"humanoid_leggings\""), "asset must define the leggings layer");
		assertTrue(json.contains("g2xmc:field"), "asset must point at the g2xmc:field texture");
	}
}
