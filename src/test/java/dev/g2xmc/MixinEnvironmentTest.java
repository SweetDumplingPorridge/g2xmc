package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Which physical side each mixin config loads on.
 *
 * <p>The S2 food limit lives in {@code FoodDataMixin}, which must run in the
 * <em>logical</em> server. A single-player or LAN-hosted world runs that logical server
 * inside the physical client, so putting the mixin in a config declared as
 * {@code environment: server} silently disables S2 there while dedicated-server
 * GameTests still pass. This test pins the split: the food mixin loads on both sides,
 * and the packet-listener mixin (which needs a real server connection) stays server-only.
 */
class MixinEnvironmentTest {
	private static final String FOOD_MIXIN = "dev.g2xmc.mixin.server.FoodDataMixin";
	private static final String PACKET_MIXIN = "dev.g2xmc.mixin.server.ServerGamePacketListenerMixin";

	@Test
	void theFoodMixinLoadsOnBothPhysicalSides() throws IOException {
		JsonObject mod = read("fabric.mod.json");
		boolean common = false;
		boolean serverOnly = false;
		int occurrences = 0;
		for (JsonElement entry : mod.getAsJsonArray("mixins")) {
			Entry config = entry(entry);
			JsonObject mixins = read(config.config());
			if (!classNames(mixins).contains("FoodDataMixin")) {
				continue;
			}
			occurrences++;
			assertEquals("dev.g2xmc.mixin.server", mixins.get("package").getAsString(),
					"FoodDataMixin must resolve in the dev.g2xmc.mixin.server package");
			if ("server".equals(config.environment())) {
				serverOnly = true;
			} else {
				common = true;
			}
		}
		assertTrue(common,
				"FoodDataMixin must be in a mixin config with no server-only environment: "
						+ "a single-player world hosts the logical server in the physical client");
		assertFalse(serverOnly,
				"FoodDataMixin must not also stay in the server-only config");
		assertEquals(1, occurrences, "FoodDataMixin must be registered exactly once: " + FOOD_MIXIN);
	}

	@Test
	void thePacketListenerMixinStaysServerOnly() throws IOException {
		JsonObject mod = read("fabric.mod.json");
		boolean found = false;
		for (JsonElement element : mod.getAsJsonArray("mixins")) {
			Entry config = entry(element);
			JsonObject mixins = read(config.config());
			if (!classNames(mixins).contains("ServerGamePacketListenerMixin")) {
				continue;
			}
			found = true;
			assertEquals("server", config.environment(),
					"ServerGamePacketListenerMixin needs a real server connection; keep it server-only");
			assertEquals("dev.g2xmc.mixin.server", mixins.get("package").getAsString());
		}
		assertTrue(found, "ServerGamePacketListenerMixin must be registered in a mixin config");
	}

	private record Entry(String config, String environment) {}

	private static Entry entry(JsonElement element) {
		if (element.isJsonPrimitive()) {
			return new Entry(element.getAsString(), "*");
		}
		JsonObject object = element.getAsJsonObject();
		String environment = object.has("environment") ? object.get("environment").getAsString() : "*";
		return new Entry(object.get("config").getAsString(), environment);
	}

	private static List<String> classNames(JsonObject mixins) {
		List<String> names = new ArrayList<>();
		for (String key : List.of("mixins", "server", "client")) {
			if (!mixins.has(key)) {
				continue;
			}
			JsonArray array = mixins.getAsJsonArray(key);
			for (JsonElement element : array) {
				names.add(element.getAsString());
			}
		}
		return names;
	}

	private static JsonObject read(String name) throws IOException {
		try (InputStream stream = MixinEnvironmentTest.class.getClassLoader().getResourceAsStream(name)) {
			assertNotNull(stream, "missing classpath resource " + name);
			try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				return JsonParser.parseReader(reader).getAsJsonObject();
			}
		}
	}

}
