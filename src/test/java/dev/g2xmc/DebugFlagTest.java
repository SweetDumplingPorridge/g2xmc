package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.g2xmc.command.G2Permissions;

/**
 * The debug-command gate (security audit SEC-01, from review).
 *
 * <p>The first version defaulted the flag to on, so every server that never
 * thought about it shipped the diagnostic commands. The review asked for opt-in,
 * and these pin that: unset must mean off, and only an explicit {@code true}
 * turns them on.
 *
 * <p>The property is process-global, so each test restores it. That is also why
 * this lives here rather than in the GameTest suite: it needs no world.
 */
class DebugFlagTest {
	private String previous;

	private void snapshot() {
		previous = System.getProperty(G2Permissions.DEBUG_FLAG);
	}

	@AfterEach
	void restore() {
		if (previous == null) {
			System.clearProperty(G2Permissions.DEBUG_FLAG);
		} else {
			System.setProperty(G2Permissions.DEBUG_FLAG, previous);
		}
	}

	@Test
	void unsetMeansOff() {
		snapshot();
		System.clearProperty(G2Permissions.DEBUG_FLAG);
		assertFalse(G2Permissions.debugEnabled(),
				"an unset flag must mean the debug commands are off, not on");
	}

	@Test
	void explicitFalseMeansOff() {
		snapshot();
		System.setProperty(G2Permissions.DEBUG_FLAG, "false");
		assertFalse(G2Permissions.debugEnabled());
	}

	@Test
	void explicitTrueMeansOn() {
		snapshot();
		System.setProperty(G2Permissions.DEBUG_FLAG, "true");
		assertTrue(G2Permissions.debugEnabled());
	}

	@Test
	void theValueIsCaseInsensitive() {
		snapshot();
		System.setProperty(G2Permissions.DEBUG_FLAG, "TRUE");
		assertTrue(G2Permissions.debugEnabled());
		System.setProperty(G2Permissions.DEBUG_FLAG, "False");
		assertFalse(G2Permissions.debugEnabled());
	}

	@Test
	void anUnrelatedValueCountsAsOff() {
		// Anything other than "true" is a typo, and a typo must fail closed.
		snapshot();
		System.setProperty(G2Permissions.DEBUG_FLAG, "yes");
		assertFalse(G2Permissions.debugEnabled(),
				"only an explicit true may enable the debug commands");
	}
}
