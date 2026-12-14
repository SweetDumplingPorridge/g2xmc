package dev.g2xmc.noise;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import dev.g2xmc.G2xmc;
import net.minecraft.world.phys.Vec3;

/**
 * S6-1 (D100): the shape of a hearing memory and its refusal of illegal values.
 *
 * <p>No level is needed: a memory is built from a resolved {@link NoiseSnapshot},
 * which {@link NoiseBus#resolve} produces purely, so the field-by-field contract
 * can be checked without a world. The world-facing half — "which body hears what"
 * — is asserted in {@link NoiseGameTest}, because that answer needs real entities
 * and a real box.
 */
class HearingMemoryTest {
	private static NoiseEvent event(NoiseKind kind, Vec3 position, double loudness, double multiplier) {
		return new NoiseEvent(kind, position, G2xmc.id("overworld"), Optional.empty(), loudness, multiplier);
	}

	@Test
	void aMemoryCarriesTheResolvedFactsOfOneEmission() {
		Vec3 where = new Vec3(10.5, 64.0, -3.25);
		// A suppressed shot: base 1.0 x 0.35 = 0.35 loudness, 3.92 blocks of radius.
		NoiseSnapshot snapshot = NoiseBus.resolve(event(NoiseKind.FIRE, where, 1.0, 0.35));

		HearingMemory memory = HearingMemory.of(7L, 1_234L, snapshot);

		assertEquals(where, memory.position(), "the memory must keep the position it heard");
		assertEquals(1_234L, memory.gameTime(), "the memory must keep the tick it heard it on");
		assertEquals(7L, memory.sequence(), "the memory must keep the bus sequence, not a copy of the tick");
		assertEquals(NoiseKind.FIRE, memory.kind(), "the memory must keep the kind it heard");
		assertEquals(0.35, memory.loudness(), 0.0,
				"the remembered loudness must be the resolved one, after the attachment factor");
		assertEquals(3.92, memory.radius(), 1e-12,
				"the remembered radius must be the box radius the bus actually used");
	}

	@Test
	void aMemoryIsAValue() {
		HearingMemory first = HearingMemory.of(1L, 20L, NoiseBus.resolve(event(NoiseKind.MOVE, Vec3.ZERO, 0.4, 1.0)));
		HearingMemory same = HearingMemory.of(1L, 20L, NoiseBus.resolve(event(NoiseKind.MOVE, Vec3.ZERO, 0.4, 1.0)));
		HearingMemory later = HearingMemory.of(2L, 20L, NoiseBus.resolve(event(NoiseKind.MOVE, Vec3.ZERO, 0.4, 1.0)));

		assertEquals(first, same, "the same facts must be the same memory");
		assertNotEquals(first, later, "a different sequence must be a different memory");
	}

	@Test
	void illegalValuesAreRefused() {
		assertThrows(NullPointerException.class,
				() -> new HearingMemory(null, 0L, 0L, NoiseKind.FIRE, 1.0, 1.0),
				"a memory needs the position it heard");
		assertThrows(NullPointerException.class,
				() -> new HearingMemory(Vec3.ZERO, 0L, 0L, null, 1.0, 1.0),
				"a memory needs the kind it heard");
		assertThrows(IllegalArgumentException.class,
				() -> new HearingMemory(new Vec3(Double.NaN, 0.0, 0.0), 0L, 0L, NoiseKind.FIRE, 1.0, 1.0),
				"a non-finite position must not become a memory");
		assertThrows(IllegalArgumentException.class,
				() -> new HearingMemory(Vec3.ZERO, -1L, 0L, NoiseKind.FIRE, 1.0, 1.0),
				"a negative tick is a bug, not an old memory");
		assertThrows(IllegalArgumentException.class,
				() -> new HearingMemory(Vec3.ZERO, 0L, -1L, NoiseKind.FIRE, 1.0, 1.0),
				"a negative sequence is a bug, not a negative order");
		assertThrows(IllegalArgumentException.class,
				() -> new HearingMemory(Vec3.ZERO, 0L, 0L, NoiseKind.FIRE, -0.1, 1.0),
				"a negative loudness must not become a memory");
		assertThrows(IllegalArgumentException.class,
				() -> new HearingMemory(Vec3.ZERO, 0L, 0L, NoiseKind.FIRE, Double.NaN, 1.0),
				"a NaN loudness must not become a memory");
		assertThrows(IllegalArgumentException.class,
				() -> new HearingMemory(Vec3.ZERO, 0L, 0L, NoiseKind.FIRE, 1.0, -1.0),
				"a negative radius must not become a memory");
		assertThrows(IllegalArgumentException.class,
				() -> new HearingMemory(Vec3.ZERO, 0L, 0L, NoiseKind.FIRE, 1.0, Double.POSITIVE_INFINITY),
				"an infinite radius would mean 'heard everything', which is not a memory");
		assertThrows(NullPointerException.class, () -> HearingMemory.of(0L, 0L, null),
				"a memory needs the snapshot it remembers");
	}

	@Test
	void aZeroValueMemoryIsLegal() {
		// A zero loudness is refused by the model, but a zero radius/loudness in a
		// memory is still a legal value (a model may return 0 for a kind it silences),
		// so the record must accept it instead of inventing a second rule.
		HearingMemory silent = new HearingMemory(Vec3.ZERO, 0L, 0L, NoiseKind.MOVE, 0.0, 0.0);
		assertTrue(silent.loudness() == 0.0 && silent.radius() == 0.0,
				"a zero-valued memory must be representable");
	}
}
