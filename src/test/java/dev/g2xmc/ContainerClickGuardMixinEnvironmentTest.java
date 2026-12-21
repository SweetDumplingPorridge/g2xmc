package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * The container packet gate must load wherever the logical server runs.
 *
 * <p>A singleplayer world or LAN host runs the logical server inside the physical
 * client, so putting this hook in the server-only config silently disables the
 * authoritative container gate there while dedicated-server GameTests still pass.
 * The gate belongs in the common mixin array exactly once.
 */
class ContainerClickGuardMixinEnvironmentTest {
	private static final String MIXIN = "ContainerClickGuardMixin";

	@Test
	void theContainerPacketGateLoadsWhereTheLogicalServerRuns() throws IOException {
		JsonObject mod = read("fabric.mod.json");
		int occurrences = 0;
		boolean common = false;
		for (JsonElement element : mod.getAsJsonArray("mixins")) {
			Entry config = entry(element);
			JsonObject mixins = read(config.config());
			if (!classNames(mixins).contains(MIXIN)) {
				continue;
			}
			occurrences++;
			assertEquals("dev.g2xmc.mixin.server", mixins.get("package").getAsString(),
					"ContainerClickGuardMixin must resolve in the dev.g2xmc.mixin.server package");
			if ("server".equals(config.environment())) {
				continue;
			}
			common = true;
			assertEquals("*", config.environment(),
					"ContainerClickGuardMixin must load on both physical sides");
			assertTrue(contains(mixins, "mixins", MIXIN),
					"ContainerClickGuardMixin must be in the common mixins array");
		}
		assertEquals(1, occurrences,
				"ContainerClickGuardMixin must be registered exactly once");
		assertTrue(common,
				"ContainerClickGuardMixin must not be restricted to a server-only config");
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

	private static boolean contains(JsonObject mixins, String key, String name) {
		if (!mixins.has(key)) {
			return false;
		}
		for (JsonElement element : mixins.getAsJsonArray(key)) {
			if (name.equals(element.getAsString())) {
				return true;
			}
		}
		return false;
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
		try (InputStream stream = ContainerClickGuardMixinEnvironmentTest.class.getClassLoader()
				.getResourceAsStream(name)) {
			assertNotNull(stream, "missing classpath resource " + name);
			try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				return JsonParser.parseReader(reader).getAsJsonObject();
			}
		}
	}
}
