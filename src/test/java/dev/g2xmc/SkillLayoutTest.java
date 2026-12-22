package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.skill.SkillLayout;
import org.junit.jupiter.api.Test;

class SkillLayoutTest {
	@Test
	void savedProgressSurvivesReorderingAndUnassignedSlots() {
		String oldSave = "{\"schema\":1,\"active\":\"aya\",\"characters\":{"
				+ "\"aya\":{\"skills\":{\"aya_active\":1,\"aya_ultimate\":1}}}}";
		PlayerProfile profile = PlayerProfile.CODEC
				.parse(JsonOps.INSTANCE, JsonParser.parseString(oldSave))
				.getOrThrow();

		List<String> layout = SkillLayout.ordered(
				List.of("aya_active", "aya_ultimate", "unassigned_third"));
		assertEquals("aya_active", SkillLayout.skillAt(layout, 0));
		assertEquals("aya_ultimate", SkillLayout.skillAt(layout, 1));
		assertEquals(1, profile.current().skillLevel(SkillLayout.skillAt(layout, 0)));
		assertEquals(1, profile.current().skillLevel(SkillLayout.skillAt(layout, 1)));
		assertEquals(0, profile.current().skillLevel(SkillLayout.skillAt(layout, 2)));

		List<String> reordered = List.of("aya_ultimate", "aya_active");
		assertEquals(1, profile.current().skillLevel(SkillLayout.skillAt(reordered, 0)));
		assertEquals(1, profile.current().skillLevel(SkillLayout.skillAt(reordered, 1)));
	}

	@Test
	void activeIsSlotZeroAndUltimateIsSlotOneForEveryCharacter() {
		for (String id : List.of("aya", "mmj", "nue", "res", "ten", "yuk")) {
			List<String> skills = SkillLayout.ordered(GameplayData.skillsOf(id));
			assertEquals(id + "_active", SkillLayout.skillAt(skills, 0), id + " active slot");
			assertEquals(id + "_ultimate", SkillLayout.skillAt(skills, 1), id + " ultimate slot");
			assertNull(SkillLayout.skillAt(skills, 2), id + " has only two slots");
			assertEquals(2, SkillLayout.keySlotCount(skills.size()));
			assertTrue(SkillLayout.hasBoundKey(0));
			assertTrue(SkillLayout.hasBoundKey(1));
			assertFalse(SkillLayout.hasBoundKey(2));
		}
	}

	@Test
	void variableLengthIsNotCappedByTheBoundKeys() {
		List<String> five = List.of("s0", "s1", "s2", "s3", "s4");
		assertEquals("s4", SkillLayout.skillAt(five, 4));
		assertEquals(2, SkillLayout.keySlotCount(five.size()));
		assertTrue(SkillLayout.hasBoundKey(1));
		assertFalse(SkillLayout.hasBoundKey(2));
		assertEquals(five, SkillLayout.ordered(five));
	}

	@Test
	void invalidSlotsAreRejectedWithoutThrowing() {
		List<String> two = List.of("mmj_active", "mmj_ultimate");
		assertNull(SkillLayout.skillAt(two, -1));
		assertNull(SkillLayout.skillAt(two, 2));
		assertNull(SkillLayout.skillAt(two, Integer.MAX_VALUE));
		assertNull(SkillLayout.skillAt(null, 0));
		assertTrue(SkillLayout.ordered(null).isEmpty());
		assertEquals(0, SkillLayout.keySlotCount(-1));
	}
}
