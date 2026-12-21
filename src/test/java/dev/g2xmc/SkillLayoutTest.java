package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.skill.SkillLayout;
import org.junit.jupiter.api.Test;

class SkillLayoutTest {
	@Test
	void oldSaveIdsSurviveAFutureThirdSlotAndReordering() {
		String oldSave = "{\"schema\":1,\"active\":\"aya\",\"characters\":{"
				+ "\"aya\":{\"skills\":{\"wind_dash\":1,\"wind_blade\":1}}}}";
		PlayerProfile profile = PlayerProfile.CODEC
				.parse(JsonOps.INSTANCE, JsonParser.parseString(oldSave))
				.getOrThrow();

		List<String> layout = SkillLayout.ordered(
				List.of("wind_dash", "wind_blade", "unassigned_third"));
		assertEquals("wind_dash", SkillLayout.skillAt(layout, 0));
		assertEquals("wind_blade", SkillLayout.skillAt(layout, 1));
		assertEquals(1, profile.current().skillLevel(SkillLayout.skillAt(layout, 0)));
		assertEquals(1, profile.current().skillLevel(SkillLayout.skillAt(layout, 1)));
		assertEquals(0, profile.current().skillLevel(SkillLayout.skillAt(layout, 2)));

		List<String> reordered = List.of("wind_blade", "wind_dash", "unassigned_third");
		assertEquals(1, profile.current().skillLevel(SkillLayout.skillAt(reordered, 0)));
		assertEquals(1, profile.current().skillLevel(SkillLayout.skillAt(reordered, 1)));
	}

	@Test
	void variableLengthIsNotCappedByTheThreeBoundKeys() {
		List<String> five = List.of("s0", "s1", "s2", "s3", "s4");
		assertEquals("s4", SkillLayout.skillAt(five, 4));
		assertEquals(3, SkillLayout.keySlotCount(five.size()));
		assertTrue(SkillLayout.hasBoundKey(2));
		assertFalse(SkillLayout.hasBoundKey(3));
		assertEquals(five, SkillLayout.ordered(five));
	}

	@Test
	void invalidSlotsAreRejectedWithoutThrowing() {
		List<String> two = List.of("iron_wall", "shield_bash");
		assertNull(SkillLayout.skillAt(two, -1));
		assertNull(SkillLayout.skillAt(two, 2));
		assertNull(SkillLayout.skillAt(two, Integer.MAX_VALUE));
		assertNull(SkillLayout.skillAt(null, 0));
		assertTrue(SkillLayout.ordered(null).isEmpty());
		assertEquals(0, SkillLayout.keySlotCount(-1));
	}
}
