package dev.placeholder.mod;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

/**
 * Verifies that the packaged {@code fabric.mod.json} stays consistent with the
 * Java code. This is a plain JUnit 5 test: it needs no game bootstrap and runs
 * in a few milliseconds.
 */
class ModMetadataTest {
	private static String readFabricModJson() throws Exception {
		try (InputStream in = ModMetadataTest.class.getResourceAsStream("/fabric.mod.json")) {
			assertNotNull(in, "fabric.mod.json must be on the test runtime classpath");
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	@Test
	void modIdMatchesJavaConstant() throws Exception {
		String json = readFabricModJson();
		assertTrue(json.contains("\"id\": \"" + PlaceholderMod.MOD_ID + "\""),
				"fabric.mod.json id must equal PlaceholderMod.MOD_ID (" + PlaceholderMod.MOD_ID + ")");
	}

	@Test
	void versionIsExpandedByTheBuild() throws Exception {
		String json = readFabricModJson();
		assertFalse(json.contains("${version}"), "processResources must expand ${version}");
		assertTrue(json.contains("\"version\": \"0.1.0-dev\""),
				"expected the pinned development version 0.1.0-dev");
	}

	@Test
	void declaresCommonAndClientEntrypoints() throws Exception {
		String json = readFabricModJson();
		assertTrue(json.contains("dev.placeholder.mod.PlaceholderMod"));
		assertTrue(json.contains("dev.placeholder.mod.client.PlaceholderModClient"));
	}

	@Test
	void targetsMinecraft26AndJava25() throws Exception {
		String json = readFabricModJson();
		assertTrue(json.contains("\"minecraft\": \"~26.2\""), "must depend on Minecraft 26.2");
		assertTrue(json.contains("\"java\": \">=25\""), "must depend on Java 25");
	}
}
