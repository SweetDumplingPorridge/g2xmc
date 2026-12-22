package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.g2xmc.combat.CombatBindings;
import dev.g2xmc.combat.CombatBindings.Action;

class CombatBindingsTest {
	@Test
	void ownsOnlyWhenCombatHasTheFocusedWindowAndNoScreen() {
		for (boolean active : new boolean[] { false, true }) {
			for (boolean managed : new boolean[] { false, true }) {
				for (boolean focused : new boolean[] { false, true }) {
					for (boolean screenOpen : new boolean[] { false, true }) {
						boolean expected = active && managed && focused && !screenOpen;
						assertEquals(expected, CombatBindings.owns(active, managed, focused, screenOpen),
								"active=" + active + " managed=" + managed
										+ " focused=" + focused + " screenOpen=" + screenOpen);
					}
				}
			}
		}
		assertTrue(CombatBindings.owns(true, true, true, false));
		assertFalse(CombatBindings.owns(true, true, true, true));
		assertFalse(CombatBindings.owns(true, true, false, false));
		assertFalse(CombatBindings.owns(true, false, true, false));
		assertFalse(CombatBindings.owns(false, true, true, false));
	}

	@Test
	void selectSlotMapsOnlyTheThreeWeaponNumberKeys() {
		assertEquals(0, CombatBindings.selectSlot(1));
		assertEquals(1, CombatBindings.selectSlot(2));
		assertEquals(2, CombatBindings.selectSlot(3));
		for (int number : new int[] { Integer.MIN_VALUE, -1, 0, 4, 5, 9, Integer.MAX_VALUE }) {
			assertEquals(-1, CombatBindings.selectSlot(number), "number=" + number);
		}
	}

	@Test
	void defaultKeysMatchTheGLFWTable() {
		assertBinding(Action.FIRE, 0, true);
		assertBinding(Action.AIM, 1, true);
		assertBinding(Action.SCOPE, 2, true);
		assertBinding(Action.PRIMARY, 49, false);
		assertBinding(Action.SECONDARY, 50, false);
		assertBinding(Action.SIDEARM, 51, false);
		assertBinding(Action.LIGHT, 52, false);
		assertBinding(Action.HOLSTER, 53, false);
		assertBinding(Action.RELOAD, 82, false);
		assertBinding(Action.MELEE, 70, false);
		assertBinding(Action.ROLL, 67, false);
		assertBinding(Action.FIRE_MODE, 66, false);
		assertBinding(Action.SKILL, 81, false);
		assertBinding(Action.ULTIMATE, 71, false);
		assertBinding(Action.MEDICINE, 84, false);
		assertBinding(Action.FOOD, 89, false);
		assertBinding(Action.GIVE, 72, false);
		assertBinding(Action.BACKPACK, 73, false);
		assertBinding(Action.USE, 69, false);
		assertBinding(Action.TALENT, 75, false);
		assertBinding(Action.MAP, 77, false);
		assertBinding(Action.CAMERA, 90, false);
		assertBinding(Action.SIDE, 258, false);
		assertBinding(Action.LOOK, 86, false);
		assertBinding(Action.SPRINT, 340, false);
		assertBinding(Action.CROUCH, 341, false);
		assertBinding(Action.JUMP, 32, false);
	}

	@Test
	void defaultBindingsAreOneToOne() {
		Map<String, Action> seen = new HashMap<>();
		for (Action action : Action.values()) {
			String slot = (action.mouse ? "mouse:" : "key:") + action.key;
			Action previous = seen.putIfAbsent(slot, action);
			assertNull(previous, slot + " is shared by " + previous + " and " + action);
		}
	}

	@Test
	void actionIdsAreUniqueTranslationKeysAndExistingNamesArePreserved() {
		Set<String> ids = new HashSet<>();
		for (Action action : Action.values()) {
			assertNotNull(action.id, action + " id");
			assertFalse(action.id.isBlank(), action + " id");
			assertTrue(action.id.startsWith("key.g2xmc."), action + " id=" + action.id);
			assertTrue(ids.add(action.id), "duplicate id " + action.id);
		}
		assertEquals("key.g2xmc.combat_fire", Action.FIRE.id);
		assertEquals("key.g2xmc.combat_aim", Action.AIM.id);
		assertEquals("key.g2xmc.combat_reload", Action.RELOAD.id);
		assertEquals("key.g2xmc.combat_melee", Action.MELEE.id);
		assertEquals("key.g2xmc.combat_roll", Action.ROLL.id);
		assertEquals("key.g2xmc.combat_holster", Action.HOLSTER.id);
		assertEquals("key.g2xmc.skill_one", Action.SKILL.id);
		assertEquals("key.g2xmc.skill_two", Action.ULTIMATE.id);
		assertEquals("key.g2xmc.talent_screen", Action.TALENT.id);
	}

	private static void assertBinding(Action action, int key, boolean mouse) {
		assertEquals(key, action.key, action + " key");
		assertEquals(mouse, action.mouse, action + " mouse");
	}
}
