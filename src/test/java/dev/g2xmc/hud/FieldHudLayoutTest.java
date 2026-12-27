package dev.g2xmc.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class FieldHudLayoutTest {
	@Test
	void combatVisibilityRequiresActiveManagedAliveAndRoom() {
		assertTrue(FieldHudLayout.combatVisible(true, true, true, false, false, false, 310, 200));
		assertFalse(FieldHudLayout.combatVisible(false, true, true, false, false, false, 310, 200));
		assertFalse(FieldHudLayout.combatVisible(true, false, true, false, false, false, 310, 200));
		assertFalse(FieldHudLayout.combatVisible(true, true, false, false, false, false, 310, 200));
		assertFalse(FieldHudLayout.combatVisible(true, true, true, true, false, false, 310, 200));
		assertFalse(FieldHudLayout.combatVisible(true, true, true, false, true, false, 310, 200));
		assertFalse(FieldHudLayout.combatVisible(true, true, true, false, false, true, 310, 200));
		assertFalse(FieldHudLayout.combatVisible(true, true, true, false, false, false, 141, 200));
		assertFalse(FieldHudLayout.combatVisible(true, true, true, false, false, false, 142, 144));
		assertTrue(FieldHudLayout.combatVisible(true, true, true, false, false, false, 142, 145));
	}

	@Test
	void widthAndHeightThresholdsMatchTheHudContract() {
		assertFalse(FieldHudLayout.split(309));
		assertTrue(FieldHudLayout.split(310));
		assertFalse(FieldHudLayout.wide(899, 300));
		assertTrue(FieldHudLayout.wide(900, 300));
		assertFalse(FieldHudLayout.wide(900, 299));
		assertFalse(FieldHudLayout.wide(624, 321));
		assertFalse(FieldHudLayout.showDial(true, 575, 200));
		assertTrue(FieldHudLayout.showDial(true, 576, 200));
		assertTrue(FieldHudLayout.showDial(true, 624, 321));
		assertFalse(FieldHudLayout.showDial(false, 624, 321));
		assertFalse(FieldHudLayout.showDial(true, 310, 200));
	}

	@Test
	void narrowScreensKeepCompassClearOfHeaderAndXpInsideScreen() {
		assertFalse(FieldHudLayout.compassVisible(309, 168));
		assertTrue(FieldHudLayout.compassVisible(309, 169));
		assertTrue(FieldHudLayout.compassVisible(310, 145));
		for (int width : new int[] {142, 309, 310, 400, 624}) {
			for (int height : new int[] {145, 168, 169, 174, 225, 321}) {
				if (!FieldHudLayout.canRender(width, height)) {
					continue;
				}
				FieldHudLayout.Compass compass = FieldHudLayout.compass(width, height);
				assertTrue(compass.left() >= 0 && compass.right() <= width, width + "x" + height + " compass bounds");
				int panelY = FieldHudLayout.panelY(width, height);
				if (FieldHudLayout.compassVisible(width, height)) {
					int headerTop = width < 310 ? panelY - 25 : panelY;
					assertTrue(compass.bottom() <= headerTop,
							width + "x" + height + " compass overlaps header or panel");
				}
				int railY = panelY + 20;
				FieldHudLayout.Instrument instrument = FieldHudLayout.instrument(
						railY, FieldHudLayout.wide(width, height), true);
				FieldHudLayout.Xp xp = FieldHudLayout.xp(width, height, instrument.bottom());
				assertTrue(xp.barX() >= 0, width + "x" + height + " xp left");
				assertTrue(xp.right() <= width, width + "x" + height + " xp right");
				assertTrue(xp.bottom() <= height, width + "x" + height + " xp bottom");
				if (width < FieldHudLayout.DIAL_MIN_WIDTH) {
					assertTrue(xp.barY() > instrument.bottom(),
							width + "x" + height + " narrow xp must sit under the instrument");
				}
			}
		}
		FieldHudLayout.Compass wideCompass = FieldHudLayout.compass(900, 300);
		assertTrue(wideCompass.bottom() <= FieldHudLayout.panelY(900, 300));
	}

	@Test
	void instrumentHidesShieldAndKeepsHungerNextToStamina() {
		FieldHudLayout.Instrument withShield = FieldHudLayout.instrument(40, false, true);
		FieldHudLayout.Instrument withoutShield = FieldHudLayout.instrument(40, false, false);
		assertTrue(withShield.shieldY() > 40);
		assertEquals(-1, withoutShield.shieldY());
		assertTrue(withoutShield.lifeY() < withShield.lifeY());
		assertTrue(withShield.hungerY() > withShield.staminaY());
		assertEquals(withShield.staminaY() + withShield.staminaHeight() + 3, withShield.hungerY());
		assertEquals(withoutShield.staminaY() + withoutShield.staminaHeight() + 3, withoutShield.hungerY());
		assertTrue(withShield.bottom() > withoutShield.bottom());
		FieldHudLayout.Instrument wide = FieldHudLayout.instrument(40, true, true);
		assertEquals(wide.staminaY() + wide.staminaHeight() + 1, wide.hungerY());
		assertTrue(wide.lifeY() > wide.shieldY());
	}

	@Test
	void xpPlacementRespectsPanelAndDialEdges() {
		for (int width : new int[] {576, 624, 899, 900}) {
			int height = width >= 900 ? 300 : 321;
			int panelX = FieldHudLayout.panelX(width, height);
			int railY = FieldHudLayout.panelY(width, height) + 20;
			FieldHudLayout.Instrument instrument = FieldHudLayout.instrument(
					railY, FieldHudLayout.wide(width, height), true);
			FieldHudLayout.Xp xp = FieldHudLayout.xp(width, height, instrument.bottom());
			assertTrue(xp.barX() >= 0, width + " xp left");
			assertTrue(xp.right() <= Math.min(width, panelX - 4), width + " xp overlaps panel");
			assertEquals(FieldHudLayout.dialBaseline(width, height) + 4, xp.barY(), width + " xp row");
		}
	}

	@Test
	void compassAnglesWrapAcrossNorthAndClampAtEdges() {
		assertEquals(-180.0, FieldHudLayout.wrapDegrees(180.0), 1e-9);
		assertEquals(-10.0, FieldHudLayout.wrapDegrees(350.0), 1e-9);
		assertEquals(10.0, FieldHudLayout.wrapDegrees(-350.0), 1e-9);
		assertEquals(10.0, FieldHudLayout.relativeBearing(0.0, 170.0), 1e-9);
		assertEquals(-10.0, FieldHudLayout.relativeBearing(0.0, -170.0), 1e-9);
		assertEquals(0.0, FieldHudLayout.relativeBearing(90.0, -90.0), 1e-9);
		assertEquals(100, FieldHudLayout.compassX(100, 50, 0.0));
		assertEquals(150, FieldHudLayout.compassX(100, 50, 90.0));
		assertEquals(50, FieldHudLayout.compassX(100, 50, -90.0));
		assertEquals(150, FieldHudLayout.compassX(100, 50, 180.0));
		assertEquals(50, FieldHudLayout.compassX(100, 50, -180.0));
		assertEquals(1, FieldHudLayout.verticalArrow(12.0));
		assertEquals(-1, FieldHudLayout.verticalArrow(-12.0));
		assertEquals(0, FieldHudLayout.verticalArrow(0.0));
		assertEquals(0, FieldHudLayout.verticalArrow(0.25));
	}

	@Test
	void holoLayoutStaysBesidePlayerAndInsideEdges() {
		assertFalse(FieldHudLayout.holoVisible(559, 240));
		assertFalse(FieldHudLayout.holoVisible(560, 199));
		assertTrue(FieldHudLayout.holoVisible(560, 200));
		for (int width : new int[] {560, 624, 900, 1920}) {
			for (int height : new int[] {200, 230, 321, 1080}) {
				FieldHudLayout.Holo base = FieldHudLayout.holo(width, height, 0.0, 0.0);
				assertTrue(base.floating(), width + "x" + height);
				assertTrue(base.panelX() >= 0, width + "x" + height + " left");
				assertTrue(base.panelX() + base.panelWidth() <= width - FieldHudLayout.HOLO_RIGHT_RESERVE,
						width + "x" + height + " right reserve");
				assertTrue(base.panelY() - 28 >= FieldHudLayout.compass(width, height).bottom(),
						width + "x" + height + " compass clearance");
				assertTrue(base.panelY() + 118 <= height - 8, width + "x" + height + " bottom");
				for (double mx : new double[] {-20.0, 0.0, 20.0}) {
					for (double my : new double[] {-20.0, 0.0, 20.0}) {
						FieldHudLayout.Holo shifted = FieldHudLayout.holo(width, height, mx, my);
						assertTrue(shifted.panelX() >= 0
								&& shifted.panelX() + shifted.panelWidth()
										<= width - FieldHudLayout.HOLO_RIGHT_RESERVE,
								width + "x" + height + " shifted x");
						assertTrue(shifted.panelY() - 28 >= FieldHudLayout.compass(width, height).bottom(),
								width + "x" + height + " shifted compass");
						assertTrue(shifted.panelY() + 118 <= height - 8,
								width + "x" + height + " shifted bottom");
						assertTrue(Math.abs(shifted.panelX() - base.panelX()) <= FieldHudLayout.HOLO_LIMIT_X,
								width + "x" + height + " x limit");
						assertTrue(Math.abs(shifted.panelY() - base.panelY()) <= FieldHudLayout.HOLO_LIMIT_Y,
								width + "x" + height + " y limit");
					}
				}
			}
		}
		assertFalse(FieldHudLayout.holo(310, 200, 0.0, 0.0).floating());
		assertFalse(FieldHudLayout.holo(559, 240, 0.0, 0.0).floating());
	}

	@Test
	void holoMotionClampsAndSettles() {
		FieldHudLayout.Motion motion = FieldHudLayout.Motion.ZERO;
		for (int i = 0; i < 40; i++) {
			motion = FieldHudLayout.settleMotion(motion, 30.0, -30.0, 0.016);
			assertTrue(Math.abs(motion.x()) <= FieldHudLayout.HOLO_LIMIT_X);
			assertTrue(Math.abs(motion.y()) <= FieldHudLayout.HOLO_LIMIT_Y);
		}
		assertTrue(Math.abs(motion.x()) > 0.0);
		for (int i = 0; i < 240; i++) {
			motion = FieldHudLayout.settleMotion(motion, 0.0, 0.0, 0.016);
		}
		assertTrue(Math.abs(motion.x()) < 0.05, "x settled " + motion.x());
		assertTrue(Math.abs(motion.y()) < 0.05, "y settled " + motion.y());
		assertTrue(Math.abs(motion.velocityX()) < 0.5);
		assertTrue(Math.abs(motion.velocityY()) < 0.5);
		assertEquals(FieldHudLayout.Motion.ZERO, FieldHudLayout.settleMotion(null, 30.0, 30.0, 0.016));
	}
}
