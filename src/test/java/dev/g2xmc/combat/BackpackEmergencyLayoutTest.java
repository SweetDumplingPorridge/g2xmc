package dev.g2xmc.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** D188: the emergency strip stays inside the existing panel at the #120 sizes. */
final class BackpackEmergencyLayoutTest {
	@Test
	void narrowSideLayoutsKeepTheStripInsideThePanel() {
		int[] widths = {345, 352, 353};
		for (int width : widths) {
			BackpackLayout p = BackpackLayout.fit(width, 168);
			assertTrue(p.side(), width + " must use the side layout");
			assertEquals(p.y() + p.height() - 21, p.emergencyCellY(), width + " strip y");
			assertTrue(p.emergencyCellY() >= p.cellY(0) + p.pitch(),
					width + " strip must clear the hotbar row");
			assertTrue(p.emergencyCellY() + BackpackLayout.EMERGENCY_CELL <= p.y() + p.height() - 3,
					width + " strip must stay above the panel border");
			assertTrue(p.emergencyTextRight() > p.emergencyCellX() + BackpackLayout.EMERGENCY_CELL,
					width + " needs label space");
			assertTrue(p.emergencyTextRight() < p.actionX(),
					width + " label must stop before the action column");
			assertTrue(p.emergencyAt(p.emergencyCellX(), p.emergencyCellY()));
			assertTrue(p.emergencyAt(p.emergencyCellX() + 17, p.emergencyCellY() + 17));
			assertFalse(p.emergencyAt(p.emergencyCellX() + 18, p.emergencyCellY()));
			assertFalse(p.emergencyAt(p.cellX(0), p.cellY(0)), "grid clicks are not the strip");
		}
	}

	@Test
	void compactLayoutsPlaceTheStripAboveTheActionButton() {
		BackpackLayout p = BackpackLayout.fit(300, 150);
		assertFalse(p.side());
		assertEquals(p.actionY() - 21, p.emergencyCellY());
		assertTrue(p.emergencyCellY() >= p.cellY(0) + p.pitch(),
				"strip must start at or below the hotbar row");
		assertTrue(p.emergencyCellY() + BackpackLayout.EMERGENCY_CELL <= p.actionY(),
				"strip must stay above the action button");
		assertTrue(p.emergencyCellX() >= p.x() + 8, "strip must stay inside the panel");
		assertTrue(p.emergencyCellX() + BackpackLayout.EMERGENCY_CELL <= p.actionX(),
				"strip must stay left of the action column");
	}
}
