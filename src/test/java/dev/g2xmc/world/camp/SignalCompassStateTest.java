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
	void defaultsTrackActivatedTerminalsAndStayUngranted() {
		assertEquals(false, SignalCompassState.DEFAULT.granted());
		assertEquals(false, SignalCompassState.DEFAULT.exploring());
		assertEquals(SignalCompassState.DEFAULT, roundTrip(SignalCompassState.DEFAULT));
	}

	@Test
	void roundTripPreservesGrantedAndExploring() {
		assertEquals(new SignalCompassState(true, true), roundTrip(new SignalCompassState(true, true)));
		assertEquals(new SignalCompassState(true, false), roundTrip(new SignalCompassState(true, false)));
	}

	@Test
	void missingFieldsDecodeToDefaults() {
		SignalCompassState parsed = SignalCompassState.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow();
		assertEquals(SignalCompassState.DEFAULT, parsed);
	}

	@Test
	void toggledFlipsOnlyExploring() {
		assertEquals(new SignalCompassState(false, true), SignalCompassState.DEFAULT.toggled());
		assertEquals(new SignalCompassState(true, false), new SignalCompassState(true, true).toggled());
		assertEquals(new SignalCompassState(true, true), new SignalCompassState(false, true).withGranted(true));
		assertEquals(new SignalCompassState(false, true), new SignalCompassState(true, true).withGranted(false));
	}
}
