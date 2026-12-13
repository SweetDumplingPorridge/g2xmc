package dev.g2xmc.noise;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.G2xmc;
import net.minecraft.world.phys.Vec3;

/**
 * S5 data contract: an emitter states facts, the model decides the numbers.
 *
 * <p>What is asserted here is deliberately split the way the framework is:
 *
 * <ul>
 *   <li>the <b>event</b> carries kind, base loudness, attachment factor, position,
 *       dimension and source, and refuses illegal values;</li>
 *   <li>the <b>model</b> turns that event into loudness and radius, and can be
 *       replaced without touching any call site;</li>
 *   <li>the <b>default</b> model reproduces the placeholder numbers exactly, so S5
 *       does not rebalance anything on its way in.</li>
 * </ul>
 *
 * <p>No level is needed for any of it: {@code NoiseBus.resolve} is pure, which is
 * the property that makes the model testable at all.
 */
class NoiseModelTest {
	/** Radius comparisons use this; loudness comparisons that claim exactness use 0.0. */
	private static final double EPSILON = 1e-9;

	@AfterEach
	void restoreTheShippedModel() {
		NoiseBus.clear();
	}

	/** An event with no source, used for the arithmetic tests. */
	private static NoiseEvent event(NoiseKind kind, double baseLoudness, double multiplier) {
		return new NoiseEvent(kind, Vec3.ZERO, G2xmc.id("overworld"), Optional.empty(), baseLoudness,
				multiplier);
	}

	private static NoiseEvent fire(double multiplier) {
		return event(NoiseKind.FIRE, 1.0, multiplier);
	}

	// ---- the placeholder numbers survive the move to a model ----------------

	@Test
	void theDefaultModelReproducesThePlaceholderRadius() {
		// The pre-S5 placeholder was `loudness * weight * 8`; these are its values.
		assertEquals(11.2, NoiseBus.resolve(fire(1.0)).radius(), EPSILON,
				"a light pistol shot must still put an 11.2-block radius on the map");
		assertEquals(2.4, NoiseBus.resolve(event(NoiseKind.RELOAD, 0.5, 1.0)).radius(), EPSILON,
				"a reload must still be 2.4 blocks");
		assertEquals(8.0, NoiseBus.resolve(event(NoiseKind.SKILL, 1.0, 1.0)).radius(), EPSILON,
				"a skill at loudness 1.0 must still be 8 blocks");
		assertEquals(11.2, NoiseBus.resolve(event(NoiseKind.SKILL, 1.4, 1.0)).radius(), EPSILON,
				"the loudest skill must still be 11.2 blocks");
	}

	@Test
	void everyKindHasAWeightAndTheNewKindIsTheLoudest() {
		for (NoiseKind kind : NoiseKind.values()) {
			double weight = WeightedNoiseModel.DEFAULT.weight(kind);
			assertTrue(weight > 0.0, "every kind needs a positive weight, " + kind + " has " + weight);
		}
		assertEquals(20.0, NoiseBus.resolve(event(NoiseKind.EXPLOSION,
				NoiseEvent.EXPLOSION_BASE_LOUDNESS, 1.0)).radius(), EPSILON,
				"an explosion must be the loudest noise at 20 blocks");
		assertTrue(WeightedNoiseModel.DEFAULT.weight(NoiseKind.EXPLOSION)
				> WeightedNoiseModel.DEFAULT.weight(NoiseKind.FIRE),
				"an explosion must be louder than a gunshot");
	}

	// ---- the event is the input, the model the result ----------------------

	@Test
	void theSuppressorScalesTheResultAndLeavesTheEventIntact() {
		NoiseEvent suppressed = fire(0.35);
		assertEquals(1.0, suppressed.baseLoudness(), 0.0,
				"the event must keep the weapon's own loudness, not a pre-multiplied one");
		assertEquals(0.35, suppressed.multiplier(), 0.0,
				"the event must carry the attachment factor as its own field");

		NoiseSnapshot snapshot = NoiseBus.resolve(suppressed);
		assertEquals(0.35, snapshot.loudness(), 0.0,
				"the model must apply the factor exactly once");
		assertEquals(3.92, snapshot.radius(), 1e-12,
				"11.2 blocks * 0.35 must be 3.92, got " + snapshot.radius());
		assertTrue(snapshot.radius() < NoiseBus.resolve(fire(1.0)).radius(),
				"a suppressor must lower the radius, not merely change it");
	}

	@Test
	void theEmptyFactorIsExact() {
		// IEEE-754: x * 1.0 == x, which is what makes "no attachment changes nothing"
		// a bit-level claim rather than an approximate one.
		assertEquals(1.0, NoiseBus.resolve(fire(1.0)).loudness(), 0.0,
				"an unattached shot must resolve to exactly the base loudness");
		assertEquals(11.2, NoiseBus.resolve(fire(1.0)).radius(), EPSILON);
		assertEquals(NoiseEvent.MAX_MULTIPLIER, fire(1.0).multiplier(), 0.0,
				"the baseline event must state its factor, not leave it implied");
	}

	@Test
	void theEventCarriesKindPositionDimensionAndSource() {
		UUID source = UUID.randomUUID();
		NoiseEvent event = new NoiseEvent(NoiseKind.RELOAD, new Vec3(1.5, 70.0, -3.5), G2xmc.id("overworld"),
				Optional.of(source), 0.5, 1.0);
		assertEquals(NoiseKind.RELOAD, event.kind());
		assertEquals(new Vec3(1.5, 70.0, -3.5), event.position());
		assertEquals("g2xmc:overworld", event.dimension().toString());
		assertEquals(Optional.of(source), event.source());
		assertEquals(NoiseKind.RELOAD, NoiseBus.resolve(event).kind(),
				"the snapshot must expose the kind the consumers switch on");
	}

	@Test
	void anAmbientEventHasNoSource() {
		assertTrue(event(NoiseKind.MOVE, 0.4, 1.0).source().isEmpty(),
				"a noise nobody caused must say so, not invent a source");
	}

	// ---- the model is replaceable ------------------------------------------

	@Test
	void aReplacementModelChangesEveryEmitterAtOnce() {
		NoiseModel previous = NoiseBus.setModel(new NoiseModel() {
			@Override
			public double loudness(NoiseEvent event) {
				return event.baseLoudness() * event.multiplier();
			}

			@Override
			public double radius(NoiseEvent event) {
				return 1.0;
			}
		});
		assertSame(WeightedNoiseModel.DEFAULT, previous, "setModel must report what it replaced");
		assertEquals(1.0, NoiseBus.resolve(fire(1.0)).radius(), 0.0,
				"the bus must resolve through the installed model, not the default one");

		NoiseBus.setModel(previous);
		assertEquals(11.2, NoiseBus.resolve(fire(1.0)).radius(), EPSILON,
				"restoring the previous model must restore its numbers");
	}

	@Test
	void clearingTheRecordRestoresTheShippedModel() {
		Map<NoiseKind, Double> doubled = new EnumMap<>(NoiseKind.class);
		for (NoiseKind kind : NoiseKind.values()) {
			doubled.put(kind, 2.0);
		}
		NoiseBus.setModel(new WeightedNoiseModel(doubled));
		assertNotSame(WeightedNoiseModel.DEFAULT, NoiseBus.model(),
				"precondition: a different model is installed");
		assertEquals(16.0, NoiseBus.resolve(fire(1.0)).radius(), EPSILON,
				"precondition: the installed table is in force (1.0 x 2.0 x 8 = 16)");

		NoiseBus.clear();
		assertSame(WeightedNoiseModel.DEFAULT, NoiseBus.model(),
				"clear() must restore the shipped model, so an installed one cannot outlive the server");
	}

	@Test
	void aNullModelIsRefused() {
		assertThrows(NullPointerException.class, () -> NoiseBus.setModel(null),
				"the bus must not accept a missing model");
	}

	// ---- illegal values are refused ---------------------------------------

	@Test
	void anIllegalEventIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> event(NoiseKind.FIRE, -0.1, 1.0),
				"a negative loudness is a bug, not a quiet noise");
		assertThrows(IllegalArgumentException.class,
				() -> event(NoiseKind.FIRE, Double.NaN, 1.0),
				"a NaN loudness must not reach the model");
		assertThrows(IllegalArgumentException.class, () -> event(NoiseKind.FIRE, 1.0, 0.0),
				"a factor of 0 would delete the event instead of quietening it");
		assertThrows(IllegalArgumentException.class, () -> event(NoiseKind.FIRE, 1.0, 1.5),
				"a factor above 1 would let an attachment amplify a noise");
		assertThrows(NullPointerException.class,
				() -> new NoiseEvent(null, Vec3.ZERO, G2xmc.id("overworld"), Optional.empty(), 1.0, 1.0),
				"a noise needs a kind");
		assertThrows(IllegalArgumentException.class,
				() -> new NoiseEvent(NoiseKind.FIRE, new Vec3(Double.NaN, 0.0, 0.0),
						G2xmc.id("overworld"), Optional.empty(), 1.0, 1.0),
				"a non-finite position must not reach the targeting box");
		assertThrows(NullPointerException.class,
				() -> new NoiseEvent(NoiseKind.FIRE, Vec3.ZERO, G2xmc.id("overworld"), null, 1.0, 1.0),
				"an absent source is Optional.empty(), not null");
	}

	@Test
	void aModelThatBreaksTheContractIsRefused() {
		NoiseBus.setModel(new NoiseModel() {
			@Override
			public double loudness(NoiseEvent event) {
				return event.baseLoudness();
			}

			@Override
			public double radius(NoiseEvent event) {
				return Double.NaN;
			}
		});
		IllegalArgumentException rejected = assertThrows(IllegalArgumentException.class,
				() -> NoiseBus.resolve(fire(1.0)),
				"a NaN radius must not decide who hears a shot");
		assertTrue(rejected.getMessage().contains("radius"),
				"the refusal must name the value, was: " + rejected.getMessage());
	}

	@Test
	void anAbsurdLoudnessIsBoundedByTheModel() {
		// Reachable from a datapack or a future skill: a legal event whose product
		// would be infinite. The event constructor accepts it, the model bounds it.
		NoiseSnapshot snapshot = NoiseBus.resolve(event(NoiseKind.EXPLOSION, Double.MAX_VALUE, 1.0));
		assertTrue(Double.isFinite(snapshot.radius()),
				"the radius must stay finite, was " + snapshot.radius());
		assertEquals(WeightedNoiseModel.MAX_RADIUS, snapshot.radius(), 0.0,
				"an absurd loudness must hit the ceiling, not wrap to infinity");
	}

	@Test
	void aWeightTableMustCoverEveryKind() {
		Map<NoiseKind, Double> incomplete = new EnumMap<>(NoiseKind.class);
		for (NoiseKind kind : NoiseKind.values()) {
			if (kind != NoiseKind.EXPLOSION) {
				incomplete.put(kind, 1.0);
			}
		}
		IllegalArgumentException missing = assertThrows(IllegalArgumentException.class,
				() -> new WeightedNoiseModel(incomplete),
				"a kind without a weight must fail at construction, not fall through to zero");
		assertTrue(missing.getMessage().contains("EXPLOSION"),
				"the refusal must name the kind, was: " + missing.getMessage());

		Map<NoiseKind, Double> zero = new EnumMap<>(NoiseKind.class);
		for (NoiseKind kind : NoiseKind.values()) {
			zero.put(kind, 0.0);
		}
		assertThrows(IllegalArgumentException.class, () -> new WeightedNoiseModel(zero),
				"a zero weight would make every noise inaudible");
	}

	@Test
	void theSnapshotIsAValue() {
		NoiseSnapshot first = NoiseBus.resolve(fire(0.35));
		NoiseSnapshot second = NoiseBus.resolve(fire(0.35));
		assertEquals(first, second, "the same event and model must resolve to the same value");
		assertNotNull(first.event(), "a snapshot must keep the event it resolved");
	}

	/**
	 * A GameTest class that is not listed in {@code fabric-gametest} compiles and
	 * then never runs, which looks exactly like a passing suite with fewer tests.
	 *
	 * <p>This guard exists because that is what happened while writing this slice:
	 * the first {@code runGameTest} reported a green suite that did not contain a
	 * single noise test.
	 */
	@Test
	void theNoiseGameTestsAreRegistered() throws IOException {
		JsonObject mod = JsonParser.parseString(
				Files.readString(Path.of("src/main/resources/fabric.mod.json"), StandardCharsets.UTF_8))
				.getAsJsonObject();
		JsonElement entrypoints = mod.getAsJsonObject("entrypoints").get("fabric-gametest");
		assertTrue(entrypoints != null && entrypoints.isJsonArray(), "fabric-gametest entrypoint is missing");
		List<String> registered = entrypoints.getAsJsonArray().asList().stream()
				.map(JsonElement::getAsString)
				.toList();
		assertTrue(registered.contains("dev.g2xmc.noise.NoiseGameTest"),
				"the S5 noise GameTests must be registered or they never run, found " + registered);
	}
}
