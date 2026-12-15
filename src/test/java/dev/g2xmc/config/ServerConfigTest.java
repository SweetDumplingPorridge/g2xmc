package dev.g2xmc.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.g2xmc.G2xmc;
import dev.g2xmc.hearing.HearingPriority;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.noise.NoiseSnapshot;
import dev.g2xmc.noise.WeightedNoiseModel;
import net.minecraft.world.phys.Vec3;

/** S6-2 (D101): server config defaults, parsing, fallback/clamping and model wiring. */
class ServerConfigTest {
	@AfterEach
	void restoreDefaults() {
		NoiseBus.clear();
		ServerConfig.reset();
		System.clearProperty(ServerConfig.CONFIG_PROPERTY);
	}

	private static NoiseEvent fire(double loudness) {
		return new NoiseEvent(NoiseKind.FIRE, Vec3.ZERO, G2xmc.id("overworld"), Optional.empty(),
				loudness, 1.0);
	}

	@Test
	void missingFileAndEmptyJsonUseDefaults(@TempDir Path tempDir) {
		ServerConfig missing = ServerConfig.load(tempDir.resolve("does-not-exist.json"));
		assertEquals(ServerConfig.DEFAULTS.hearing(), missing.hearing(), "missing file must use defaults");
		assertEquals(ServerConfig.DEFAULTS.noise(), missing.noise(), "missing file must use defaults");

		assertEquals(ServerConfig.DEFAULTS.hearing(), ServerConfig.parse("{}").hearing(),
				"an empty object must use defaults");
		assertEquals(ServerConfig.DEFAULTS.noise(), ServerConfig.parse("").noise(),
				"an empty string must use defaults");
	}

	@Test
	void defaultsReproduceTheShippedNoiseModel() {
		assertSame(WeightedNoiseModel.DEFAULT, ServerConfig.DEFAULTS.noise().model(),
				"the default noise section must keep the exact shipped model instance");
		NoiseSnapshot shot = NoiseBus.resolve(fire(1.0));
		assertEquals(11.2, shot.radius(), 1e-12, "the default shot radius must stay 11.2 blocks");
		assertEquals(WeightedNoiseModel.MAX_RADIUS, ServerConfig.DEFAULTS.noise().maxRadius(), 0.0,
				"the default radius ceiling must stay 128");
	}

	@Test
	void partialConfigOnlyChangesTheKeysItNames() {
		ServerConfig parsed = ServerConfig.parse("""
				{"hearing":{"loudness":{"suspicious":0.4},"vision":{"range":4.5}}}
				""");
		assertEquals(0.4, parsed.hearing().loudnessSuspicious(), 0.0, "the named key must change");
		assertEquals(4.5, parsed.hearing().visionRange(), 0.0, "the named key must change");
		assertEquals(ServerConfig.Hearing.DEFAULTS.loudnessSearching(),
				parsed.hearing().loudnessSearching(), 0.0, "missing keys must keep defaults");
		assertEquals(ServerConfig.Hearing.DEFAULTS.repeatWindowTicks(),
				parsed.hearing().repeatWindowTicks(), "missing sections must keep defaults");
		assertEquals(ServerConfig.Noise.DEFAULTS, parsed.noise(),
				"a missing noise section must keep the defaults");
	}

	@Test
	void aNonDefaultNoiseSectionBuildsAConfiguredModel() {
		ServerConfig parsed = ServerConfig.parse("""
				{"noise":{"fire":2.0,"explosion":3.0,"blocksPerLoudness":4.0,"maxRadius":50.0}}
				""");
		WeightedNoiseModel model = parsed.noise().model();
		assertNotSame(WeightedNoiseModel.DEFAULT, model,
				"a changed noise section must build its own model");
		assertEquals(8.0, model.radius(fire(1.0)), 1e-12,
				"1.0 loudness x fire 2.0 x 4.0 blocks = 8 blocks");
		assertEquals(12.0, model.radius(new NoiseEvent(NoiseKind.EXPLOSION, Vec3.ZERO,
				G2xmc.id("overworld"), Optional.empty(), 1.0, 1.0)), 1e-12,
				"1.0 x explosion 3.0 x 4.0 = 12 blocks");
		assertEquals(50.0, model.maxRadius(), 0.0, "the configured ceiling must be reported");
	}

	@Test
	void noiseSectionDefaultsAreStillValidatedByTheModel() {
		ServerConfig parsed = ServerConfig.parse("""
				{"noise":{"fire":0.0,"reload":-1.0,"maxRadius":999.0,"blocksPerLoudness":-2.0}}
				""");
		assertEquals(1.4, parsed.noise().weights().get(NoiseKind.FIRE), 0.0,
				"a non-positive weight must fall back to the default");
		assertEquals(0.6, parsed.noise().weights().get(NoiseKind.RELOAD), 0.0,
				"a negative weight must fall back to the default");
		assertEquals(128.0, parsed.noise().maxRadius(), 0.0,
				"maxRadius above 128 must be clamped to the hard ceiling");
		assertEquals(8.0, parsed.noise().blocksPerLoudness(), 0.0,
				"a non-positive blocksPerLoudness must fall back to the default");
	}

	@Test
	void outOfRangeValuesAreClamped() {
		ServerConfig parsed = ServerConfig.parse("""
				{
				  "hearing": {
				    "loudness": {"suspicious": 20.0, "searching": 5.0},
				    "repeat": {"windowTicks": 0, "count": 99},
				    "search": {"walkTicks": 99999, "dwellTicks": -5},
				    "return": {"ticks": 0},
				    "targetLoss": {"ticks": 999},
				    "vision": {"range": 999.0, "fovDegrees": 999.0, "confirmTicks": 999},
				    "priority": "NEITHER"
				  }
				}
				""");
		ServerConfig.Hearing h = parsed.hearing();
		assertEquals(5.0, h.loudnessSearching(), 0.0, "searching is clamped to 10 max and stays 5");
		assertEquals(5.0, h.loudnessSuspicious(), 0.0,
				"suspicious is clamped to 10 then down to searching (cross-field rule)");
		assertEquals(1, h.repeatWindowTicks(), "windowTicks out of range clamps to 1");
		assertEquals(10, h.repeatCount(), "count out of range clamps to 10");
		assertEquals(1200, h.searchWalkTicks(), "walkTicks out of range clamps to 1200");
		assertEquals(0, h.searchDwellTicks(), "dwellTicks out of range clamps to 0");
		assertEquals(1, h.returnTicks(), "return ticks out of range clamps to 1");
		assertEquals(200, h.targetLossTicks(), "targetLoss ticks out of range clamps to 200");
		assertEquals(64.0, h.visionRange(), 0.0, "vision range clamps to 64");
		assertEquals(360.0, h.visionFovDegrees(), 0.0, "fov clamps to 360");
		assertEquals(200, h.visionConfirmTicks(), "confirmTicks clamps to 200");
		assertEquals(HearingPriority.HEARING_FIRST, h.priority(),
				"an unknown priority falls back to the default");
	}

	@Test
	void suspiciousIsClampedDownToSearchingWhenTheyCross() {
		ServerConfig parsed = ServerConfig.parse("""
				{"hearing":{"loudness":{"suspicious":0.8,"searching":0.5}}}
				""");
		assertEquals(0.5, parsed.hearing().loudnessSearching(), 0.0, "searching remains 0.5");
		assertEquals(0.5, parsed.hearing().loudnessSuspicious(), 0.0,
				"suspicious must be <= searching, so it is clamped down");
	}

	@Test
	void wrongTypesAndMalformedJsonFallBackToDefaults() {
		ServerConfig wrongTypes = ServerConfig.parse("""
				{
				  "hearing": {
				    "loudness": {"suspicious": "loud", "searching": true},
				    "repeat": {"windowTicks": 10.5, "count": 2.5},
				    "vision": {"range": {"x": 1}},
				    "priority": 123
				  },
				  "noise": {"fire": "hot", "reload": null, "maxRadius": "big"},
				  "unknown": {"ignored": true}
				}
				""");
		assertEquals(ServerConfig.Hearing.DEFAULTS, wrongTypes.hearing(),
				"every wrong-typed hearing value must fall back to its default");
		assertEquals(ServerConfig.Noise.DEFAULTS, wrongTypes.noise(),
				"every wrong-typed noise value must fall back to its default");
		assertEquals(ServerConfig.DEFAULTS.hearing(), ServerConfig.parse("{not json").hearing(),
				"malformed JSON must fall back to defaults");
		assertEquals(ServerConfig.DEFAULTS.hearing(), ServerConfig.parse("[1,2,3]").hearing(),
				"a non-object root must fall back to defaults");
	}

	@Test
	void zeroMaxRadiusFallsBackToDefaultAndLowerCeilingIsAllowed() {
		ServerConfig invalid = ServerConfig.parse("""
				{"noise":{"maxRadius":0.0}}
				""");
		assertEquals(128.0, invalid.noise().maxRadius(), 0.0,
				"a non-positive maxRadius falls back to the default");
		ServerConfig lower = ServerConfig.parse("""
				{"noise":{"maxRadius":12.5}}
				""");
		assertEquals(12.5, lower.noise().model().radius(fire(2.0)), 0.0,
				"a lower ceiling must cap the resolved radius (2.0 x 1.4 x 8 = 22.4 > 12.5)");
	}

	@Test
	void propertyOverrideSelectsTheConfigFile(@TempDir Path tempDir) throws Exception {
		Path file = tempDir.resolve("custom-server.json");
		Files.writeString(file, """
				{"hearing":{"priority":"VISION_FIRST","repeat":{"count":3}}}
				""", StandardCharsets.UTF_8);
		System.setProperty(ServerConfig.CONFIG_PROPERTY, file.toString());
		assertEquals(file, ServerConfig.configuredPath(),
				"-Dg2xmc.config must override the config file path");
		ServerConfig loaded = ServerConfig.load(ServerConfig.configuredPath());
		assertEquals(HearingPriority.VISION_FIRST, loaded.hearing().priority(),
				"the override file must be parsed");
		assertEquals(3, loaded.hearing().repeatCount(), "the override file must be parsed");
	}

	@Test
	void applyInstallsTheModelAndResetRestoresDefaults() {
		ServerConfig configured = ServerConfig.parse("""
				{"hearing":{"priority":"VISION_FIRST"},"noise":{"blocksPerLoudness":4.0}}
				""");
		ServerConfig.apply(configured);
		assertSame(configured, ServerConfig.current(), "apply must make the config current");
		assertEquals(5.6, NoiseBus.resolve(fire(1.0)).radius(), 1e-12,
				"apply must install the configured noise model on the bus (1.0 x 1.4 x 4.0 = 5.6)");
		assertEquals(HearingPriority.VISION_FIRST,
				dev.g2xmc.hearing.HearingController.machine().config().priority(),
				"apply must reconfigure the hearing state machine");

		ServerConfig.reset();
		assertSame(ServerConfig.DEFAULTS, ServerConfig.current(),
				"reset must restore the default config");
		assertSame(WeightedNoiseModel.DEFAULT, NoiseBus.model(),
				"reset must restore the shipped model instance");
		assertEquals(HearingPriority.HEARING_FIRST,
				dev.g2xmc.hearing.HearingController.machine().config().priority(),
				"reset must restore the default hearing priority");
	}
}
