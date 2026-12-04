package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.serialization.JsonOps;

import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import org.junit.jupiter.api.Test;

class ProfileCodecTest {
	@Test
	void characterStateRoundTrips() {
		CharacterState state = new CharacterState();
		state.level = 12;
		state.exp = 34.5;
		state.skillPoints = 3;
		state.statePoints = 2;
		state.stats.put("vit", 4);
		state.skills.put("wind_dash", 1);

		var json = CharacterState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
		CharacterState decoded = CharacterState.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

		assertEquals(state.level, decoded.level);
		assertEquals(state.exp, decoded.exp);
		assertEquals(3, decoded.skillPoints);
		assertEquals(4, decoded.stat("vit"));
		assertEquals(1, decoded.skillLevel("wind_dash"));
	}

	@Test
	void profileFillsEveryCharacter() {
		PlayerProfile profile = new PlayerProfile();
		profile.ensureDefaults();

		assertEquals(2, profile.characters.size());
		assertEquals("aya", profile.active);
	}

	@Test
	void profileRoundTripsWithEconomy() {
		PlayerProfile profile = new PlayerProfile();
		profile.ensureDefaults();
		profile.active = "mmj";
		profile.credits = 1200;
		profile.tech = 300;
		profile.ascension = 3;
		profile.current().level = 7;

		var json = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, profile).getOrThrow();
		PlayerProfile decoded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

		assertEquals("mmj", decoded.active);
		assertEquals(1200, decoded.credits);
		assertEquals(300, decoded.tech);
		assertEquals(3, decoded.ascension);
		assertEquals(7, decoded.of("mmj").level);
	}
}
