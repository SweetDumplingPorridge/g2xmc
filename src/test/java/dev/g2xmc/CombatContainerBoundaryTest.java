package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.g2xmc.combat.CombatContainerPolicy;
import dev.g2xmc.combat.CombatHandPolicy.Stance;
import dev.g2xmc.combat.CombatInteractionPolicy;

/**
 * Pins the WP6 combat container boundary without needing a client or server.
 */
class CombatContainerBoundaryTest {
	@Test
	void vanillaContainersAreRefusedInBothCombatStances() {
		assertTrue(CombatContainerPolicy.refusesVanillaContainer(true, Stance.COMBAT_DRAWN));
		assertTrue(CombatContainerPolicy.refusesVanillaContainer(true, Stance.COMBAT_HOLSTERED),
				"sheathing must not reopen the vanilla inventory screen");
	}

	@Test
	void normalAndUnmanagedPlayersKeepVanillaContainers() {
		assertFalse(CombatContainerPolicy.refusesVanillaContainer(true, Stance.NORMAL));
		assertFalse(CombatContainerPolicy.refusesVanillaContainer(false, Stance.COMBAT_DRAWN),
				"creative/spectator or unknown game mode stays unmanaged");
		assertFalse(CombatContainerPolicy.refusesVanillaContainer(false, Stance.COMBAT_HOLSTERED));
	}

	@Test
	void serverAllowsCombatBackpackButRefusesOtherMenusInCombat() {
		for (Stance stance : new Stance[] { Stance.COMBAT_DRAWN, Stance.COMBAT_HOLSTERED }) {
			assertFalse(CombatContainerPolicy.allowsServerMenu(true, stance, false),
					"vanilla container clicks must be refused: " + stance);
			assertTrue(CombatContainerPolicy.allowsServerMenu(true, stance, true),
					"combat backpack must remain usable: " + stance);
		}
		assertTrue(CombatContainerPolicy.allowsServerMenu(true, Stance.NORMAL, false));
		assertTrue(CombatContainerPolicy.allowsServerMenu(false, Stance.COMBAT_DRAWN, false));
	}

	@Test
	void containerBoundaryDoesNotChangeSheathedDeviceWhitelist() {
		assertTrue(CombatInteractionPolicy.refuses(Stance.COMBAT_DRAWN,
				CombatInteractionPolicy.Action.USE, true));
		assertFalse(CombatInteractionPolicy.refuses(Stance.COMBAT_HOLSTERED,
				CombatInteractionPolicy.Action.USE, true),
				"sheathed device whitelist remains intact");
		assertTrue(CombatInteractionPolicy.refuses(Stance.COMBAT_HOLSTERED,
				CombatInteractionPolicy.Action.USE, false),
				"work stations remain closed while sheathed");
	}
}
