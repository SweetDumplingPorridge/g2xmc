package dev.g2xmc.world.camp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

class SignalCompassStateTest {
	private static SignalCompassState roundTrip(SignalCompassState state) {
		var ops = NbtOps.INSTANCE;
		var encoded = SignalCompassState.CODEC.encodeStart(ops, state).getOrThrow();
		return SignalCompassState.CODEC.parse(ops, encoded).getOrThrow();
	}

	@Test
	void defaultsToTheFirstCampSearchWithoutCharging() {
		var fresh = SignalCompassState.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow();
		assertEquals(SignalCompassState.DEFAULT, fresh);
		assertEquals(SignalCompassState.Mode.UNEXPLORED, fresh.mode());
		assertEquals(true, fresh.ready(0));
	}

	@Test
	void allThreeModesPersistAndKeepTheSameCooldown() {
		var state = SignalCompassState.DEFAULT.start(73);
		for (var mode : SignalCompassState.Mode.values()) {
			assertEquals(mode, state.mode());
			assertEquals(state, roundTrip(state));
			assertEquals(false, state.ready(672));
			assertEquals(true, state.ready(673));
			state = state.nextMode();
		}
		assertEquals(SignalCompassState.DEFAULT.start(73), state);
	}
}
