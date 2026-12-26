package dev.g2xmc.world.camp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;

class SignalCompassTargetsTest {
	@Test
	void activeModeUsesNearestActivatedTerminal() {
		BlockPos active = new BlockPos(4, 64, -8);
		AtomicBoolean inactiveCalled = new AtomicBoolean(false);
		BlockPos result = SignalCompassTargets.select(false, () -> active,
				() -> {
					inactiveCalled.set(true);
					return new BlockPos(1, 64, 1);
				},
				() -> new BlockPos(2, 64, 2));
		assertEquals(active, result);
		assertFalse(inactiveCalled.get(), "active mode must not query unactivated terminals");
	}

	@Test
	void activeModeReturnsNullWhenNoActivatedTerminalExists() {
		assertNull(SignalCompassTargets.select(false, () -> null,
				() -> new BlockPos(1, 64, 1), () -> new BlockPos(2, 64, 2)));
	}

	@Test
	void exploringModeUsesNearestUnactivatedTerminal() {
		BlockPos inactive = new BlockPos(-3, 70, 5);
		AtomicBoolean plannedCalled = new AtomicBoolean(false);
		BlockPos result = SignalCompassTargets.select(true,
				() -> {
					throw new AssertionError("active supplier must not be queried while exploring");
				},
				() -> inactive,
				() -> {
					plannedCalled.set(true);
					return new BlockPos(0, 64, 0);
				});
		assertEquals(inactive, result);
		assertFalse(plannedCalled.get(), "a found unactivated terminal must win over the fallback");
	}

	@Test
	void exploringModeFallsBackToPlannedStarterCamp() {
		BlockPos planned = new BlockPos(8, 64, 8);
		BlockPos result = SignalCompassTargets.select(true,
				() -> {
					throw new AssertionError("active supplier must not be queried while exploring");
				},
				() -> null,
				() -> planned);
		assertEquals(planned, result);
	}
}
