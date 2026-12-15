package dev.g2xmc.noise;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import dev.g2xmc.G2xmc;
import net.minecraft.world.phys.Vec3;

/** S6-2 (D101): configured noise model blocks-per-loudness and radius ceiling. */
class ConfiguredNoiseModelTest {
	private static NoiseEvent fire(double loudness) {
		return new NoiseEvent(NoiseKind.FIRE, Vec3.ZERO, G2xmc.id("overworld"), Optional.empty(),
				loudness, 1.0);
	}

	private static Map<NoiseKind, Double> doubledWeights() {
		EnumMap<NoiseKind, Double> weights = new EnumMap<>(NoiseKind.class);
		for (NoiseKind kind : NoiseKind.values()) {
			weights.put(kind, 2.0);
		}
		return weights;
	}

	@Test
	void configuredBlocksPerLoudnessAndCeilingChangeTheRadius() {
		WeightedNoiseModel model = new WeightedNoiseModel(doubledWeights(), 3.0, 10.0);
		assertEquals(3.0, model.blocksPerLoudness(), 0.0);
		assertEquals(10.0, model.maxRadius(), 0.0);
		assertEquals(6.0, model.radius(fire(1.0)), 1e-12,
				"1.0 loudness x 2.0 weight x 3.0 blocks = 6 blocks, below the ceiling");
		assertEquals(10.0, model.radius(fire(5.0)), 0.0,
				"the configured ceiling caps the product");
	}

	@Test
	void aNonPositiveBlocksPerLoudnessIsRefused() {
		assertThrows(IllegalArgumentException.class,
				() -> new WeightedNoiseModel(doubledWeights(), 0.0, 128.0),
				"zero blocks-per-loudness would make every noise inaudible");
		assertThrows(IllegalArgumentException.class,
				() -> new WeightedNoiseModel(doubledWeights(), -1.0, 128.0),
				"negative blocks-per-loudness is a bug");
		assertThrows(IllegalArgumentException.class,
				() -> new WeightedNoiseModel(doubledWeights(), Double.NaN, 128.0),
				"NaN blocks-per-loudness is a bug");
	}

	@Test
	void theRadiusCeilingMustStayFinitePositiveAndUnderTheHardCap() {
		assertThrows(IllegalArgumentException.class,
				() -> new WeightedNoiseModel(doubledWeights(), 8.0, 0.0),
				"a zero radius ceiling would make everything inaudible");
		assertThrows(IllegalArgumentException.class,
				() -> new WeightedNoiseModel(doubledWeights(), 8.0, -1.0),
				"a negative ceiling is a bug");
		assertThrows(IllegalArgumentException.class,
				() -> new WeightedNoiseModel(doubledWeights(), 8.0, Double.POSITIVE_INFINITY),
				"an infinite ceiling would mean every body hears every noise");
		assertThrows(IllegalArgumentException.class,
				() -> new WeightedNoiseModel(doubledWeights(), 8.0, WeightedNoiseModel.MAX_RADIUS + 1.0),
				"a ceiling above the hard 128-block cap must be refused");
	}
}
