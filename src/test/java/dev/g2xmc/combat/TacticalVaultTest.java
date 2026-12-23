package dev.g2xmc.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.world.entity.player.Input;

class TacticalVaultTest {
	@Test
	void vaultRequestNeedsForwardCrouchAndFreshJump() {
		Input combo = new Input(true, false, false, false, true, true, false);
		assertTrue(TacticalVault.vaultRequested(combo, false));
		assertFalse(TacticalVault.vaultRequested(combo, true), "holding jump must not retrigger");
		assertFalse(TacticalVault.vaultRequested(
				new Input(true, false, false, false, true, false, false), false), "crouch required");
		assertFalse(TacticalVault.vaultRequested(
				new Input(false, false, false, false, true, true, false), false), "forward required");
		assertFalse(TacticalVault.vaultRequested(
				new Input(true, false, false, false, false, true, false), false), "jump required");
		assertFalse(TacticalVault.vaultRequested(null, false));
	}

	@Test
	void liftPhaseRaisesFirstThenMovesForwardWithinSixTicks() {
		assertEquals(6, TacticalVault.LIFT_TICKS);
		assertEquals(4, TacticalVault.SETTLE_TICKS);
		assertEquals(10, TacticalVault.TOTAL_TICKS);
		assertEquals(0.0, TacticalVault.liftHeightFraction(0));
		assertEquals(0.0, TacticalVault.liftForwardFraction(0));

		double previousHeight = 0.0;
		double previousForward = 0.0;
		for (int step = 1; step <= TacticalVault.LIFT_TICKS; step++) {
			double height = TacticalVault.liftHeightFraction(step);
			double forward = TacticalVault.liftForwardFraction(step);
			assertTrue(height >= previousHeight - 1.0E-9, "height must not fall at step " + step);
			assertTrue(forward >= previousForward - 1.0E-9, "forward must not fall at step " + step);
			assertTrue(height >= 0.0 && height <= 1.0);
			assertTrue(forward >= 0.0 && forward <= 1.0);
			previousHeight = height;
			previousForward = forward;
		}
		assertEquals(1.0, TacticalVault.liftHeightFraction(3), 1.0E-9,
				"height must lead the forward move");
		assertEquals(0.0, TacticalVault.liftForwardFraction(3), 1.0E-9,
				"forward must wait until the body clears the wall");
		assertEquals(1.0, TacticalVault.liftHeightFraction(6), 1.0E-9);
		assertEquals(1.0, TacticalVault.liftForwardFraction(6), 1.0E-9);
		assertTrue(TacticalVault.liftForwardFraction(4) > 0.0, "forward must finish within the lift");
	}

	@Test
	void settleTicksCompleteTheHalfSecondAction() {
		for (int step = 1; step <= TacticalVault.TOTAL_TICKS; step++) {
			assertEquals(step > TacticalVault.LIFT_TICKS, TacticalVault.isSettleTick(step),
					"step " + step + " phase");
		}
		assertFalse(TacticalVault.isSettleTick(0));
		assertFalse(TacticalVault.isSettleTick(TacticalVault.TOTAL_TICKS + 1));
	}
}
