package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.g2xmc.player.DisassemblyLayout;

/** WP1 #150 disassembly panel size-gate boundaries and window recovery. */
class DisassemblyLayoutTest {
	@Test
	void exactMinimumPanelSizeFits() {
		assertTrue(DisassemblyLayout.fitsPanel(220, 176),
				"212+8 width and 168+8 height must fit the panel");
		assertTrue(DisassemblyLayout.fitsPanel(1280, 720),
				"larger windows keep the panel visible");
	}

	@Test
	void onePixelBelowEitherMinimumDoesNotFit() {
		assertFalse(DisassemblyLayout.fitsPanel(219, 176),
				"one pixel short on width hides the panel");
		assertFalse(DisassemblyLayout.fitsPanel(220, 175),
				"one pixel short on height hides the panel");
		assertFalse(DisassemblyLayout.fitsPanel(219, 175),
				"short on both axes must not fit either");
	}

	@Test
	void restoringTheWindowFromBelowMinimumReopensTheGate() {
		int width = 1280;
		int height = 720;
		assertTrue(DisassemblyLayout.fitsPanel(width, height));
		width = 219;
		assertFalse(DisassemblyLayout.fitsPanel(width, height));
		width = 220;
		assertTrue(DisassemblyLayout.fitsPanel(width, height),
				"restoring width to the minimum must reopen the panel");
		height = 175;
		assertFalse(DisassemblyLayout.fitsPanel(width, height));
		height = 176;
		assertTrue(DisassemblyLayout.fitsPanel(width, height),
				"restoring height to the minimum must reopen the panel");
	}
}
