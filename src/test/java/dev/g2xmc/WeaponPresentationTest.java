package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.g2xmc.data.GameplayData;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class WeaponPresentationTest {
	@Test
	void cameraFlashSharesTheDamageLimits() {
		assertEquals(13.5, dev.g2xmc.skill.AyaKit.cameraRange(false), 1e-8);
		assertEquals(18.75, dev.g2xmc.skill.AyaKit.cameraRange(true), 1e-8);
		assertEquals(Math.cos(Math.toRadians(36)), dev.g2xmc.skill.AyaKit.cameraMinCos(), 1e-8);
	}

	private static byte[] asset(String name) throws IOException {
		try (var stream = WeaponPresentationTest.class.getResourceAsStream("/assets/g2xmc/" + name)) {
			assertNotNull(stream, name);
			return stream.readAllBytes();
		}
	}

	private static JsonObject json(String name) throws IOException {
		return JsonParser.parseString(new String(asset(name + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
	}

	@Test
	void skillCuesAndCosmeticModelsResolve() throws IOException {
		for (String id : new String[]{"sword", "trident", "melee", "guard", "exosuit", "light_pistol_open"}) {
			assertEquals("g2xmc:item/view/" + id, json("items/view/" + id)
					.getAsJsonObject("model").get("model").getAsString());
			assertFalse(json("models/item/view/" + id).getAsJsonArray("elements").isEmpty());
		}
		var sounds = json("sounds");
		for (String id : new String[]{"ultra_charge", "ultra_burst", "laser_charge", "laser_fire", "exo_fire", "slide_release"}) {
			var cue = sounds.getAsJsonObject(id);
			assertEquals("g2xmc:" + id, cue.getAsJsonArray("sounds").get(0).getAsString());
			for (String language : new String[]{"zh_cn", "en_us"}) {
				assertTrue(json("lang/" + language).has(cue.get("subtitle").getAsString()));
			}
			byte[] bytes = asset("sounds/" + id + ".ogg");
			assertEquals("OggS", new String(bytes, 0, 4, StandardCharsets.US_ASCII));
		}
	}

	@Test
	void hordeHasDirectionalOutdoorAndEnclosedCues() throws IOException {
		var sounds = json("sounds");
		for (String id : new String[]{"horde", "horde_echo"}) {
			var cue = sounds.getAsJsonObject(id);
			var sample = cue.getAsJsonArray("sounds").get(0).getAsJsonObject();
			assertEquals("g2xmc:" + id, sample.get("name").getAsString());
			assertTrue(sample.get("attenuation_distance").getAsInt() >= 48 + 23);
			for (String language : new String[]{"zh_cn", "en_us"}) {
				var dictionary = json("lang/" + language);
				assertTrue(dictionary.has(cue.get("subtitle").getAsString()));
				assertTrue(dictionary.has("message.g2xmc.horde"));
			}
			byte[] bytes = asset("sounds/" + id + ".ogg");
			assertEquals("OggS", new String(bytes, 0, 4, StandardCharsets.US_ASCII));
			assertEquals("vorbis", new String(bytes, 29, 6, StandardCharsets.US_ASCII));
			assertEquals(1, bytes[39], "positional playback needs mono audio");
		}
	}

	@Test
	void eachPlayableWeaponHasAModelAndTwoLocalizedSounds() throws IOException {
		var sounds = json("sounds");
		var zh = json("lang/zh_cn");
		var en = json("lang/en_us");
		for (String id : GameplayData.weapons().keySet()) {
			var model = json("items/view/" + id).getAsJsonObject("model");
			assertEquals("g2xmc:item/view/" + id, model.get("model").getAsString());
			var geometry = json("models/item/view/" + id);
			assertFalse(geometry.getAsJsonArray("elements").isEmpty(), id);
			for (String cue : new String[]{id.equals("camera") ? "camera_shutter" : id + "_fire", id + "_reload"}) {
				var event = sounds.getAsJsonObject(cue);
				assertNotNull(event, cue);
				String subtitle = event.get("subtitle").getAsString();
				assertTrue(zh.has(subtitle) && en.has(subtitle), subtitle);
				assertEquals("g2xmc:" + cue, event.getAsJsonArray("sounds").get(0).getAsString());
				byte[] ogg = asset("sounds/" + cue + ".ogg");
				assertEquals("OggS", new String(ogg, 0, 4, StandardCharsets.US_ASCII), cue);
			}
		}
	}

	@Test
	void lightPistolClipsAreDistinctLocalizedPositionalSounds() throws IOException {
		var sounds = json("sounds");
		var ids = java.util.Set.of("light_pistol_fire", "light_pistol_suppressed", "light_pistol_dry",
				"light_pistol_reload", "slide_release");
		var clips = new java.util.HashSet<java.nio.ByteBuffer>();
		for (String id : ids) {
			var event = sounds.getAsJsonObject(id);
			assertNotNull(event, id);
			String subtitle = event.get("subtitle").getAsString();
			assertTrue(json("lang/zh_cn").has(subtitle) && json("lang/en_us").has(subtitle), id);
			var samples = event.getAsJsonArray("sounds");
			assertFalse(samples.isEmpty(), id);
			for (var sample : samples) {
				String name = sample.getAsString();
				assertTrue(name.startsWith("g2xmc:"), name);
				byte[] data = asset("sounds/" + name.substring(6) + ".ogg");
				assertEquals("vorbis", new String(data, 29, 6, StandardCharsets.US_ASCII), name);
				assertEquals(1, data[39], name);
				assertTrue(clips.add(java.nio.ByteBuffer.wrap(data)), name);
			}
		}
	}
}
