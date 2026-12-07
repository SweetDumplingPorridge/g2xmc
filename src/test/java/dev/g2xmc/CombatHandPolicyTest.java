package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.combat.CombatHandPolicy.Stance;
import dev.g2xmc.combat.CombatInteractionPolicy;

/**
 * The hand and hotbar rules of combat mode (PLAN §8.1, DECISIONS D68).
 *
 * <p>Pure function tests on purpose: the whole point of
 * {@link CombatHandPolicy} is that the server and the client reach the same
 * verdict without a world, so the truth table has to be pinned somewhere that
 * needs no game bootstrap. Block states come from {@link Blocks}, whose static
 * fields are plain objects and need no registry.
 */
class CombatHandPolicyTest {
	@Test
	void stanceFollowsTheCombatFlagAndTheActiveSlot() {
		assertTrue(CombatHandPolicy.stance(false, 0) == Stance.NORMAL);
		assertTrue(CombatHandPolicy.stance(false, -1) == Stance.NORMAL,
				"out of combat there is no such thing as a sheathed stance");
		assertTrue(CombatHandPolicy.stance(true, 0) == Stance.COMBAT_DRAWN);
		assertTrue(CombatHandPolicy.stance(true, 3) == Stance.COMBAT_DRAWN);
		assertTrue(CombatHandPolicy.stance(true, -1) == Stance.COMBAT_HOLSTERED);
	}

	@Test
	void theHotbarIsHiddenInBothCombatStances() {
		assertFalse(CombatHandPolicy.hidesHotbar(Stance.NORMAL));
		assertTrue(CombatHandPolicy.hidesHotbar(Stance.COMBAT_DRAWN));
		assertTrue(CombatHandPolicy.hidesHotbar(Stance.COMBAT_HOLSTERED),
				"a sheathed player still cannot pick a hotbar item");
	}

	@Test
	void handActionsAreOnlyAllowedOutOfCombat() {
		for (Stance stance : new Stance[] { Stance.COMBAT_DRAWN, Stance.COMBAT_HOLSTERED }) {
			assertFalse(CombatHandPolicy.allowsHotbarSwitch(stance), "hotbar switch: " + stance);
			assertFalse(CombatHandPolicy.allowsItemUse(stance), "item use: " + stance);
			assertFalse(CombatHandPolicy.allowsEntityAttack(stance), "entity attack: " + stance);
			assertFalse(CombatHandPolicy.allowsDrop(stance), "drop: " + stance);
		}
		assertTrue(CombatHandPolicy.allowsHotbarSwitch(Stance.NORMAL));
		assertTrue(CombatHandPolicy.allowsItemUse(Stance.NORMAL));
		assertTrue(CombatHandPolicy.allowsEntityAttack(Stance.NORMAL));
		assertTrue(CombatHandPolicy.allowsDrop(Stance.NORMAL));
	}

	/**
	 * Sheathing is the escape hatch: a device comes back, a work station does not,
	 * and nothing becomes breakable in either case.
	 *
	 * <p>Uses the entity-free overload because {@code Blocks} needs a registry
	 * bootstrap this test source set deliberately does not start.
	 */
	@Test
	void sheathingRestoresDevicesButNotWorkStationsOrBreaking() {
		// Drawn: the world is off limits entirely, devices included.
		assertTrue(CombatInteractionPolicy.refuses(Stance.COMBAT_DRAWN,
				CombatInteractionPolicy.Action.USE, true),
				"a drawn weapon refuses even a device");

		// Sheathed: the device whitelist is back, work stations are still closed.
		assertFalse(CombatInteractionPolicy.refuses(Stance.COMBAT_HOLSTERED,
				CombatInteractionPolicy.Action.USE, true),
				"sheathing must give a device back");
		assertTrue(CombatInteractionPolicy.refuses(Stance.COMBAT_HOLSTERED,
				CombatInteractionPolicy.Action.USE, false),
				"sheathing must not reopen a work station");

		// Breaking is refused everywhere.
		assertTrue(CombatInteractionPolicy.refuses(Stance.COMBAT_DRAWN,
				CombatInteractionPolicy.Action.ATTACK, true));
		assertTrue(CombatInteractionPolicy.refuses(Stance.COMBAT_HOLSTERED,
				CombatInteractionPolicy.Action.ATTACK, true),
				"a sheathed player must still not break a device");
	}

	@Test
	void outOfCombatNothingIsRefused() {
		assertFalse(CombatInteractionPolicy.refuses(Stance.NORMAL,
				CombatInteractionPolicy.Action.USE, false));
		assertFalse(CombatInteractionPolicy.refuses(Stance.NORMAL,
				CombatInteractionPolicy.Action.ATTACK, false));
	}
}
