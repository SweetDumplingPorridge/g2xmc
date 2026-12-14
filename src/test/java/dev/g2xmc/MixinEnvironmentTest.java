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

	/**
	 * The number-key guard of issue #55 must be registered on the client only.
	 *
	 * <p>A mixin that is never listed in a config still compiles and still looks
	 * right in the source, so it is the silent way to lose this fix: nothing fails
	 * and the keys quietly move the slot again. {@code MinecraftMixin} also has to
	 * be in the {@code client} array of a config whose environment is
	 * {@code client}, because it targets {@code net.minecraft.client.Minecraft},
	 * which does not exist on a dedicated server.
	 */
	@Test
	void theHotbarNumberKeyMixinLoadsOnlyOnTheClient() throws IOException {
		JsonObject mod = read("fabric.mod.json");
		boolean found = false;
		for (JsonElement element : mod.getAsJsonArray("mixins")) {
			Entry config = entry(element);
			JsonObject mixins = read(config.config());
			if (!classNames(mixins).contains("MinecraftMixin")) {
				continue;
			}
			found = true;
			assertEquals("client", config.environment(),
					"MinecraftMixin targets a client class; it must not load on a dedicated server");
			assertEquals("dev.g2xmc.mixin.client", mixins.get("package").getAsString(),
					"MinecraftMixin must resolve in the dev.g2xmc.mixin.client package");
			assertTrue(contains(mixins, "client", "MinecraftMixin"),
					"MinecraftMixin must be in the \"client\" array, not the common one");
		}
		assertTrue(found, "MinecraftMixin must be registered in a mixin config: an unregistered "
				+ "mixin compiles fine and silently does nothing, which is issue #55 all over again");
	}

	/**
	 * The D91 slot counter must run wherever the <em>logical</em> server runs.
	 *
	 * <p>{@code InventoryMixin} bumps {@link dev.g2xmc.combat.CombatSlotVersions} so a
	 * same-tick "write then write back" cannot hide from the backpack eat session. A
	 * single-player or LAN-hosted world runs the logical server inside the physical
	 * client, so a {@code server}-only config would silently lose the guard there while
	 * dedicated-server GameTests still pass - the same trap the food mixin test above
	 * documents. The hook is inert on the client because it only counts writes to a
	 * {@code ServerPlayer}'s inventory, so listing it in the common array is safe.
	 */
	@Test
	void theSlotVersionMixinLoadsWhereTheLogicalServerRuns() throws IOException {
		JsonObject mod = read("fabric.mod.json");
		boolean found = false;
		int occurrences = 0;
		for (JsonElement element : mod.getAsJsonArray("mixins")) {
			Entry config = entry(element);
			JsonObject mixins = read(config.config());
			if (!classNames(mixins).contains("InventoryMixin")) {
				continue;
			}
			occurrences++;
			found = true;
			assertEquals("dev.g2xmc.mixin.server", mixins.get("package").getAsString(),
					"InventoryMixin must resolve in the dev.g2xmc.mixin.server package");
			assertEquals("*", config.environment(),
					"InventoryMixin must not be limited to one physical side: "
							+ "a single-player world hosts the logical server in the client");
			assertTrue(contains(mixins, "mixins", "InventoryMixin"),
					"InventoryMixin must be in the \"mixins\" array, not the server/client one");
		}
		assertTrue(found, "InventoryMixin must be registered in a mixin config: an unregistered "
				+ "mixin compiles fine and silently stops counting slot writes");
		assertEquals(1, occurrences, "InventoryMixin must be registered exactly once");
	}

	/**
	 * The creeper fuse hook must run wherever the <em>logical</em> server runs
	 * (S5-2, D96).
	 *
	 * <p>{@code CreeperMixin} is what turns a {@link dev.g2xmc.entity.NecromorphCreeper}'s
	 * fuse detonation into a noise event, because 26.2 has no explosion callback and
	 * {@code Creeper#explodeCreeper} is private. A single-player or LAN-hosted world
	 * hosts the logical server inside the physical client, so a {@code server}-only
	 * config would silently lose the noise there while dedicated-server GameTests
	 * still passed — exactly the trap the food and slot-version tests above document.
	 * The hook is inert on the client because it only emits when the entity's level is
	 * a {@code ServerLevel}, so listing it in the common array is safe.
	 *
	 * <p>An unregistered mixin compiles fine and silently stops the feature, so
	 * "it is in a config, once, in the common one" is the assertion that matters.
	 */
	@Test
	void theCreeperFuseMixinLoadsWhereTheLogicalServerRuns() throws IOException {
		JsonObject mod = read("fabric.mod.json");
		boolean found = false;
		int occurrences = 0;
		for (JsonElement element : mod.getAsJsonArray("mixins")) {
			Entry config = entry(element);
			JsonObject mixins = read(config.config());
			if (!classNames(mixins).contains("CreeperMixin")) {
				continue;
			}
			occurrences++;
			found = true;
			assertEquals("dev.g2xmc.mixin.server", mixins.get("package").getAsString(),
					"CreeperMixin must resolve in the dev.g2xmc.mixin.server package");
			assertEquals("*", config.environment(),
					"CreeperMixin must not be limited to one physical side: "
							+ "a single-player world hosts the logical server in the client");
			assertTrue(contains(mixins, "mixins", "CreeperMixin"),
					"CreeperMixin must be in the \"mixins\" array, not the server/client one");
		}
		assertTrue(found, "CreeperMixin must be registered in a mixin config: an unregistered "
				+ "mixin compiles fine and silently stops the creeper fuse from emitting noise");
		assertEquals(1, occurrences, "CreeperMixin must be registered exactly once");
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
		try (InputStream stream = MixinEnvironmentTest.class.getClassLoader().getResourceAsStream(name)) {
			assertNotNull(stream, "missing classpath resource " + name);
			try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				return JsonParser.parseReader(reader).getAsJsonObject();
			}
		}
	}

}
