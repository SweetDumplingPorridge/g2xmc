package dev.g2xmc.attachment;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AttachmentSelectionTest {
	@Test void requiresAccessAndFreshSelectionOnBothClicks() {
		var selection = new AttachmentSelection();
		assertFalse(selection.confirm(false, true));
		assertFalse(selection.confirm(true, true));
		assertFalse(selection.confirm(false, true));
		assertFalse(selection.confirm(true, true));
		assertFalse(selection.confirm(true, false));
		assertFalse(selection.confirm(true, true));
		selection.changed();
		assertFalse(selection.armed());
		assertFalse(selection.confirm(true, true));
		assertTrue(selection.confirm(true, true));
	}

	@Test void silenceDoesNotRetryOrApprove() {
		var selection = new AttachmentSelection();
		assertFalse(selection.confirm(true, true));
		assertTrue(selection.confirm(true, true));
		for (int i = 0; i < 40; i++) {
			assertFalse(selection.confirm(true, true));
			selection.tick();
		}
		assertTrue(selection.unconfirmed());
		assertFalse(selection.confirm(true, true));
	}

	@Test void refreshCancelsSelectionWithoutShorteningDebounce() {
		var selection = new AttachmentSelection();
		assertFalse(selection.confirm(true, true));
		assertTrue(selection.confirm(true, true));
		selection.changed();
		assertTrue(selection.waiting());
		for (int i = 0; i < 40; i++) selection.tick();
		assertFalse(selection.waiting());
		assertFalse(selection.unconfirmed());
		assertFalse(selection.confirm(true, true));
	}
}
