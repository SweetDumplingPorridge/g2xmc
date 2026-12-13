package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.attachment.Attachment;
import dev.g2xmc.attachment.Attachments;

/**
 * The item side of the S4 attachments from the outside: the resources an item
 * needs to exist at all, and the registration that makes a stack an attachment.
 *
 * <p>Why these are unit tests and not GameTest: they are file and JSON checks,
 * which Gradle's test worker can do from the repository root; a GameTest server
 * runs from {@code run/gametest}, where a relative source path does not resolve.
 * The in-game behaviour (install/remove) is covered by
 * {@code AttachmentInstallGameTest}; this file covers the three failures that are
 * silent in game — a missing item definition (purple missing-model cube), a
 * missing translation key (raw {@code item.g2xmc.suppressor} in the tooltip), and
 * a GameTest class that was written but never registered (it simply does not
 * run).
 *
 * <p>The ids are taken from {@link Attachments}, not repeated as strings, so
 * renaming an attachment moves these assertions with it. See DECISIONS D92.
 */
class AttachmentItemResourceTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/g2xmc");
	private static final Path LANG = ASSETS.resolve("lang");

	/** The first-slice attachments, by definition rather than by name. */
	private static Map<String, Attachment> attachments() {
		Map<String, Attachment> out = new LinkedHashMap<>();
		out.put("suppressor", Attachments.SUPPRESSOR);
		out.put("scope", Attachments.SCOPE);
		return out;
	}

	private static JsonObject json(Path path) throws IOException {
		assertTrue(Files.exists(path), "missing file: " + path);
		return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
	}

	private static String text(JsonObject object, String... path) {
		JsonElement element = object;
		for (String key : path) {
			assertTrue(element != null && element.isJsonObject(), "missing object " + String.join(".", path));
			element = element.getAsJsonObject().get(key);
		}
		assertTrue(element != null && element.isJsonPrimitive(),
				"missing value " + String.join(".", path));
		return element.getAsString();
	}

	private static int[] pngSize(Path path) throws IOException {
		byte[] header = new byte[24];
		try (InputStream in = Files.newInputStream(path)) {
			assertEquals(24, in.readNBytes(header, 0, 24), "truncated PNG: " + path);
		}
		assertEquals((byte) 0x89, header[0], "not a PNG: " + path);
		assertEquals((byte) 'P', header[1], "not a PNG: " + path);
		int w = ((header[16] & 0xFF) << 24) | ((header[17] & 0xFF) << 16)
				| ((header[18] & 0xFF) << 8) | (header[19] & 0xFF);
		int h = ((header[20] & 0xFF) << 24) | ((header[21] & 0xFF) << 16)
				| ((header[22] & 0xFF) << 8) | (header[23] & 0xFF);
		return new int[] { w, h };
	}

	/**
	 * The resources follow the definition ids: renaming {@code g2xmc:scope} without
	 * renaming the files would leave an item that exists in the registry and
	 * renders as nothing.
	 */
	@Test
	void everyAttachmentHasADefinitionAModelAndAPlaceholderTexture() throws IOException {
		for (Attachment attachment : attachments().values()) {
			String id = attachment.id().getPath();

			JsonObject definition = json(ASSETS.resolve("items/" + id + ".json"));
			assertEquals("minecraft:model", text(definition, "model", "type"),
					id + " item definition must be a model definition");
			assertEquals("g2xmc:item/" + id, text(definition, "model", "model"),
					id + " item definition must point at its own model");

			JsonObject model = json(ASSETS.resolve("models/item/" + id + ".json"));
			assertEquals("minecraft:item/generated", text(model, "parent"),
					id + " model must be a generated item model");
			assertEquals("g2xmc:item/" + id, text(model, "textures", "layer0"),
					id + " model must use the texture of the same name");

			Path texture = ASSETS.resolve("textures/item/" + id + ".png");
			assertTrue(Files.exists(texture), "missing placeholder texture: " + texture);
			int[] size = pngSize(texture);
			assertEquals(16, size[0], id + " placeholder texture width");
			assertEquals(16, size[1], id + " placeholder texture height");
		}
	}

	/** Both shipped languages name the item; a missing key shows the raw key. */
	@Test
	void bothLanguagesNameEveryAttachment() throws IOException {
		for (String language : List.of("en_us", "zh_cn")) {
			JsonObject lang = json(LANG.resolve(language + ".json"));
			for (Attachment attachment : attachments().values()) {
				String key = "item.g2xmc." + attachment.id().getPath();
				assertTrue(lang.has(key), language + " is missing " + key);
				assertTrue(!lang.get(key).getAsString().isBlank(), language + " left " + key + " blank");
			}
		}
	}

	/**
	 * A GameTest class that is not listed in {@code fabric-gametest} compiles and
	 * then never runs, which looks exactly like a passing suite with fewer tests.
	 */
	@Test
	void theInstallGameTestsAreRegistered() throws IOException {
		JsonObject mod = json(Path.of("src/main/resources/fabric.mod.json"));
		JsonElement entrypoints = mod.getAsJsonObject("entrypoints").get("fabric-gametest");
		assertTrue(entrypoints != null && entrypoints.isJsonArray(), "fabric-gametest entrypoint is missing");
		List<String> registered = entrypoints.getAsJsonArray().asList().stream()
				.map(JsonElement::getAsString)
				.toList();
		assertTrue(registered.contains("dev.g2xmc.attachment.AttachmentGameTest"),
				"the S4 data/effect GameTests must stay registered, found " + registered);
		assertTrue(registered.contains("dev.g2xmc.attachment.AttachmentInstallGameTest"),
				"the S4 install/remove GameTests must be registered or they never run, found " + registered);
	}
}
