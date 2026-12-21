package dev.g2xmc.equipment;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class VanillaArmorEntryGateTest {
	@AfterEach
	void reset() {
		VanillaArmorEntryGate.resetClient();
	}

	@Test
	void ordinaryPlayerIsNeverBlockedByClientClaim() {
		assertFalse(VanillaArmorEntryGate.shouldBlock(true, false, true));
		assertFalse(VanillaArmorEntryGate.shouldBlock(true, false, false));
	}

	@Test
	void logicalServerUsesOnlyOperatorPermission() {
		assertTrue(VanillaArmorEntryGate.shouldBlock(true, true, false));
		assertFalse(VanillaArmorEntryGate.shouldBlock(true, true, false) == false);
		assertFalse(VanillaArmorEntryGate.shouldBlock(true, false, true));
	}

	@Test
	void clientUsesSyncedState() {
		assertFalse(VanillaArmorEntryGate.shouldBlock(false, false, false));
		assertTrue(VanillaArmorEntryGate.shouldBlock(false, false, true));
		assertTrue(VanillaArmorEntryGate.shouldBlock(false, true, true));
	}

	@Test
	void clientStateStartsUnlockedAndResets() {
		assertFalse(VanillaArmorEntryGate.clientLocked());
		VanillaArmorEntryGate.applyClientLock(true);
		assertTrue(VanillaArmorEntryGate.clientLocked());
		VanillaArmorEntryGate.resetClient();
		assertFalse(VanillaArmorEntryGate.clientLocked());
	}
}
