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

/** S6-2 (D101) and combat (D103): config defaults, parsing, fallback/clamping and wiring. */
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
	void combatDefaultsMatchTheShippedConstantsAndMissingSectionsFallBack() {
		ServerConfig.Combat.Downed downed = ServerConfig.DEFAULTS.combat().downed();
		ServerConfig.Combat.Session session = ServerConfig.DEFAULTS.combat().session();
		assertEquals(dev.g2xmc.combat.Downed.TIMEOUT_TICKS, downed.timeoutTicks(), 0,
				"combat.downed.timeoutTicks default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.Downed.REVIVE_HEALTH_FRACTION, downed.reviveHealthFraction(), 0.0,
				"combat.downed.reviveHealthFraction default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.Downed.ALLY_RADIUS, downed.allyRadius(), 0.0,
				"combat.downed.allyRadius default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CombatSession.REENTRY_COOLDOWN_TICKS,
				session.reentryCooldownTicks(),
				"combat.session.reentryCooldownTicks default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CombatSession.EXIT_REGEN_WINDOW_TICKS,
				session.exitRegenWindowTicks(),
				"combat.session.exitRegenWindowTicks default must come from the shipped constant");

		ServerConfig hearingOnly = ServerConfig.parse("""
				{"hearing":{"priority":"VISION_FIRST"}}
				""");
		assertEquals(ServerConfig.Combat.DEFAULTS, hearingOnly.combat(),
				"a missing combat module must use defaults");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{}}
				""").combat(), "missing downed/session sections must use defaults");
	}

	@Test
	void partialCombatConfigOnlyChangesNamedKeysAndLeavesOtherModulesAlone() {
		ServerConfig parsed = ServerConfig.parse("""
				{
				  "combat": {
				    "downed": {"timeoutTicks": 40},
				    "session": {"exitRegenWindowTicks": 20}
				  }
				}
				""");
		ServerConfig.Combat.Downed downed = parsed.combat().downed();
		ServerConfig.Combat.Session session = parsed.combat().session();
		assertEquals(40, downed.timeoutTicks(), "the named timeout key must change");
		assertEquals(20, session.exitRegenWindowTicks(), "the named exit window key must change");
		assertEquals(ServerConfig.Combat.Downed.DEFAULTS.reviveHealthFraction(),
				downed.reviveHealthFraction(), 0.0, "a missing downed key must keep its default");
		assertEquals(ServerConfig.Combat.Downed.DEFAULTS.allyRadius(), downed.allyRadius(), 0.0,
				"a missing downed key must keep its default");
		assertEquals(ServerConfig.Combat.Session.DEFAULTS.reentryCooldownTicks(),
				session.reentryCooldownTicks(), "a missing session key must keep its default");
		assertEquals(ServerConfig.Hearing.DEFAULTS, parsed.hearing(),
				"the combat section must not change the hearing defaults");
		assertEquals(ServerConfig.Noise.DEFAULTS, parsed.noise(),
				"the combat section must not change the noise defaults");

		ServerConfig otherModules = ServerConfig.parse("""
				{"hearing":{"priority":"VISION_FIRST","repeat":{"count":3}},
				 "noise":{"blocksPerLoudness":4.0}}
				""");
		assertEquals(ServerConfig.Combat.DEFAULTS, otherModules.combat(),
				"hearing/noise changes must not leak into the combat defaults");
	}

	@Test
	void combatWrongTypesFallBackToDefaults() {
		ServerConfig wrongTypes = ServerConfig.parse("""
				{
				  "combat": {
				    "downed": {
				      "timeoutTicks": "far",
				      "reviveHealthFraction": true,
				      "allyRadius": {"x": 1}
				    },
				    "session": {
				      "reentryCooldownTicks": 10.5,
				      "exitRegenWindowTicks": null
				    }
				  }
				}
				""");
		assertEquals(ServerConfig.Combat.DEFAULTS, wrongTypes.combat(),
				"every wrong-typed combat value must fall back to its default");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat": []}
				""").combat(), "a non-object combat section must use defaults");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{"downed":"bad","session":7}}
				""").combat(), "non-object downed/session sections must use defaults");
	}

	@Test
	void combatOutOfRangeValuesAreClamped() {
		ServerConfig high = ServerConfig.parse("""
				{
				  "combat": {
				    "downed": {"timeoutTicks": 99999, "reviveHealthFraction": 2.0, "allyRadius": 99.0},
				    "session": {"reentryCooldownTicks": 99999, "exitRegenWindowTicks": 99999}
				  }
				}
				""");
		assertEquals(1200, high.combat().downed().timeoutTicks(), 0,
				"timeoutTicks above 1200 clamps to 1200");
		assertEquals(1.0, high.combat().downed().reviveHealthFraction(), 0.0,
				"reviveHealthFraction above 1 clamps to 1.0");
		assertEquals(64.0, high.combat().downed().allyRadius(), 0.0,
				"allyRadius above 64 clamps to 64.0");
		assertEquals(2400, high.combat().session().reentryCooldownTicks(), 0,
				"reentryCooldownTicks above 2400 clamps to 2400");
		assertEquals(1200, high.combat().session().exitRegenWindowTicks(), 0,
				"exitRegenWindowTicks above 1200 clamps to 1200");

		ServerConfig low = ServerConfig.parse("""
				{
				  "combat": {
				    "downed": {"timeoutTicks": 0, "reviveHealthFraction": -0.5, "allyRadius": -1.0},
				    "session": {"reentryCooldownTicks": -5, "exitRegenWindowTicks": -1}
				  }
				}
				""");
		assertEquals(1, low.combat().downed().timeoutTicks(), 0,
				"timeoutTicks below 1 clamps to 1");
		assertEquals(0.0, low.combat().downed().reviveHealthFraction(), 0.0,
				"reviveHealthFraction below 0 clamps to 0.0");
		assertEquals(0.0, low.combat().downed().allyRadius(), 0.0,
				"allyRadius below 0 clamps to 0.0");
		assertEquals(0, low.combat().session().reentryCooldownTicks(), 0,
				"reentryCooldownTicks below 0 clamps to 0");
		assertEquals(0, low.combat().session().exitRegenWindowTicks(), 0,
				"exitRegenWindowTicks below 0 clamps to 0");

		ServerConfig exact = ServerConfig.parse("""
				{
				  "combat": {
				    "downed": {"timeoutTicks": 1200, "reviveHealthFraction": 1.0, "allyRadius": 0.0},
				    "session": {"reentryCooldownTicks": 2400, "exitRegenWindowTicks": 0}
				  }
				}
				""");
		assertEquals(1200, exact.combat().downed().timeoutTicks(), 0,
				"the upper timeout boundary is accepted");
		assertEquals(1.0, exact.combat().downed().reviveHealthFraction(), 0.0,
				"the upper revive fraction boundary is accepted");
		assertEquals(0.0, exact.combat().downed().allyRadius(), 0.0,
				"the lower ally radius boundary is accepted");
		assertEquals(2400, exact.combat().session().reentryCooldownTicks(), 0,
				"the upper cooldown boundary is accepted");
		assertEquals(0, exact.combat().session().exitRegenWindowTicks(), 0,
				"the zero exit window boundary is accepted");
	}

	@Test
	void combatRollDefaultsMatchShippedConstants() {
		ServerConfig.Combat.Roll roll = ServerConfig.DEFAULTS.combat().roll();
		assertEquals(dev.g2xmc.combat.CombatRoll.ROLL_INVULNERABLE_TICKS, roll.invulnerableTicks(),
				"combat.roll.invulnerableTicks default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CombatRoll.SLIDE_INVULNERABLE_TICKS,
				roll.slideInvulnerableTicks(),
				"combat.roll.slideInvulnerableTicks default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CombatRoll.ROLL_SPEED, roll.speed(), 0.0,
				"combat.roll.speed default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CombatRoll.SLIDE_SPEED, roll.slideSpeed(), 0.0,
				"combat.roll.slideSpeed default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CombatRoll.COOLDOWN_TICKS, roll.cooldownTicks(),
				"combat.roll.cooldownTicks default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CombatRoll.ROLL_TICKS, roll.rollTicks(),
				"combat.roll.rollTicks default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CombatRoll.SLIDE_TICKS, roll.slideTicks(),
				"combat.roll.slideTicks default must come from the shipped constant");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat": {}}
				""").combat(), "a missing combat.roll section must use defaults");
	}

	@Test
	void partialCombatRollConfigOnlyChangesNamedKeys() {
		ServerConfig parsed = ServerConfig.parse("""
				{"combat":{"roll":{"speed":2.0,"cooldownTicks":5}}}
				""");
		ServerConfig.Combat.Roll roll = parsed.combat().roll();
		assertEquals(2.0, roll.speed(), 0.0, "the named speed key must change");
		assertEquals(5, roll.cooldownTicks(), "the named cooldown key must change");
		assertEquals(ServerConfig.Combat.Roll.DEFAULTS.invulnerableTicks(), roll.invulnerableTicks(),
				"a missing roll key must keep its default");
		assertEquals(ServerConfig.Combat.Roll.DEFAULTS.slideSpeed(), roll.slideSpeed(), 0.0,
				"a missing roll key must keep its default");
		assertEquals(ServerConfig.Combat.Downed.DEFAULTS, parsed.combat().downed(),
				"the roll section must not change downed defaults");
		assertEquals(ServerConfig.Combat.Session.DEFAULTS, parsed.combat().session(),
				"the roll section must not change session defaults");
		assertEquals(ServerConfig.Hearing.DEFAULTS, parsed.hearing(),
				"the roll section must not change hearing defaults");
		assertEquals(ServerConfig.Noise.DEFAULTS, parsed.noise(),
				"the roll section must not change noise defaults");
	}

	@Test
	void combatRollWrongTypesFallBackToDefaults() {
		ServerConfig wrongTypes = ServerConfig.parse("""
				{"combat":{"roll":{"invulnerableTicks":"far","slideInvulnerableTicks":true,
				"speed":{"x":1},"slideSpeed":null,"cooldownTicks":10.5}}}
				""");
		assertEquals(ServerConfig.Combat.Roll.DEFAULTS, wrongTypes.combat().roll(),
				"every wrong-typed roll value must fall back to its default");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{"roll":[]}}
				""").combat(), "a non-object roll section must use defaults");
	}

	@Test
	void combatRollOutOfRangeValuesAreClamped() {
		ServerConfig high = ServerConfig.parse("""
				{"combat":{"roll":{"invulnerableTicks":999,"slideInvulnerableTicks":999,
				"speed":99.0,"slideSpeed":99.0,"cooldownTicks":999}}}
				""");
		assertEquals(100, high.combat().roll().invulnerableTicks(), "invulnerableTicks clamps to 100");
		assertEquals(100, high.combat().roll().slideInvulnerableTicks(),
				"slideInvulnerableTicks clamps to 100");
		assertEquals(4.0, high.combat().roll().speed(), 0.0, "speed clamps to 4.0");
		assertEquals(4.0, high.combat().roll().slideSpeed(), 0.0, "slideSpeed clamps to 4.0");
		assertEquals(240, high.combat().roll().cooldownTicks(), "cooldownTicks clamps to 240");

		ServerConfig low = ServerConfig.parse("""
				{"combat":{"roll":{"invulnerableTicks":-1,"slideInvulnerableTicks":-1,
				"speed":-1.0,"slideSpeed":-1.0,"cooldownTicks":0}}}
				""");
		assertEquals(0, low.combat().roll().invulnerableTicks(), "invulnerableTicks clamps to 0");
		assertEquals(0, low.combat().roll().slideInvulnerableTicks(),
				"slideInvulnerableTicks clamps to 0");
		assertEquals(0.0, low.combat().roll().speed(), 0.0, "speed clamps to 0.0");
		assertEquals(0.0, low.combat().roll().slideSpeed(), 0.0, "slideSpeed clamps to 0.0");
		assertEquals(1, low.combat().roll().cooldownTicks(), "cooldownTicks clamps to 1");
	}

	@Test
	void combatAimSwapDefaultsMatchShippedConstants() {
		ServerConfig.Combat.Aim aim = ServerConfig.DEFAULTS.combat().aim();
		ServerConfig.Combat.Swap swap = ServerConfig.DEFAULTS.combat().swap();
		assertEquals(dev.g2xmc.combat.AimState.RAISE_TICKS, aim.raiseTicks(),
				"combat.aim.raiseTicks default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.AimState.STILL_SPEED_SQR, aim.stillSpeedSqr(), 0.0,
				"combat.aim.stillSpeedSqr default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.WeaponSwap.BASE_SWAP_TICKS, swap.baseTicks(),
				"combat.swap.baseTicks default must come from the shipped constant");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat": {}}
				""").combat(), "missing aim/swap sections must use defaults");
	}

	@Test
	void partialCombatAimSwapConfigOnlyChangesNamedKeys() {
		ServerConfig parsed = ServerConfig.parse("""
				{"combat":{"aim":{"raiseTicks":8},"swap":{"baseTicks":10}}}
				""");
		assertEquals(8, parsed.combat().aim().raiseTicks(), "the named raiseTicks key must change");
		assertEquals(10, parsed.combat().swap().baseTicks(), "the named baseTicks key must change");
		assertEquals(ServerConfig.Combat.Aim.DEFAULTS.stillSpeedSqr(),
				parsed.combat().aim().stillSpeedSqr(), 0.0,
				"a missing stillSpeedSqr key must keep its default");
		assertEquals(ServerConfig.Combat.Roll.DEFAULTS, parsed.combat().roll(),
				"the aim/swap sections must not change roll defaults");
		assertEquals(ServerConfig.Combat.Downed.DEFAULTS, parsed.combat().downed(),
				"the aim/swap sections must not change downed defaults");
		assertEquals(ServerConfig.Hearing.DEFAULTS, parsed.hearing(),
				"the aim/swap sections must not change hearing defaults");
	}

	@Test
	void combatAimSwapWrongTypesFallBackToDefaults() {
		ServerConfig wrongTypes = ServerConfig.parse("""
				{"combat":{"aim":{"raiseTicks":"slow","stillSpeedSqr":true},
				"swap":{"baseTicks":2.5}}}
				""");
		assertEquals(ServerConfig.Combat.Aim.DEFAULTS, wrongTypes.combat().aim(),
				"every wrong-typed aim value must fall back to its default");
		assertEquals(ServerConfig.Combat.Swap.DEFAULTS, wrongTypes.combat().swap(),
				"a wrong-typed swap value must fall back to its default");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{"aim":[],"swap":"fast"}}
				""").combat(), "non-object aim/swap sections must use defaults");
	}

	@Test
	void combatAimSwapOutOfRangeValuesAreClamped() {
		ServerConfig high = ServerConfig.parse("""
				{"combat":{"aim":{"raiseTicks":999,"stillSpeedSqr":99.0},
				"swap":{"baseTicks":999}}}
				""");
		assertEquals(100, high.combat().aim().raiseTicks(), "raiseTicks clamps to 100");
		assertEquals(1.0, high.combat().aim().stillSpeedSqr(), 0.0, "stillSpeedSqr clamps to 1.0");
		assertEquals(20, high.combat().swap().baseTicks(), "baseTicks clamps to 20");

		ServerConfig low = ServerConfig.parse("""
				{"combat":{"aim":{"raiseTicks":0,"stillSpeedSqr":-1.0},
				"swap":{"baseTicks":0}}}
				""");
		assertEquals(1, low.combat().aim().raiseTicks(), "raiseTicks clamps to 1");
		assertEquals(0.0, low.combat().aim().stillSpeedSqr(), 0.0, "stillSpeedSqr clamps to 0.0");
		assertEquals(1, low.combat().swap().baseTicks(), "baseTicks clamps to 1");
	}

	@Test
	void combatDownedFloorAndHungerDefaultsMatchShippedConstants() {
		assertEquals(dev.g2xmc.combat.Downed.FLOOR_HEALTH,
				ServerConfig.DEFAULTS.combat().downed().floorHealth(),
				"combat.downed.floorHealth default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.Downed.SLOW_AMOUNT,
				ServerConfig.DEFAULTS.combat().downed().slowAmount(),
				"combat.downed.slowAmount default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CombatSession.MIN_HUNGER_FRACTION,
				ServerConfig.DEFAULTS.combat().session().minHungerFraction(),
				"combat.session.minHungerFraction default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CombatSession.FULL_HUNGER,
				ServerConfig.DEFAULTS.combat().session().fullHunger(),
				"combat.session.fullHunger default must come from the shipped constant");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{"downed":{},"session":{}}}
				""").combat(), "empty downed/session sections must use defaults");
	}

	@Test
	void partialCombatDownedFloorAndHungerConfigOnlyChangesNamedKeys() {
		ServerConfig parsed = ServerConfig.parse("""
				{"combat":{"downed":{"floorHealth":2.5,"slowAmount":-0.5},
				"session":{"minHungerFraction":0.25,"fullHunger":10.0}}}
				""");
		assertEquals(2.5, parsed.combat().downed().floorHealth(),
				"the named floorHealth key must change");
		assertEquals(-0.5, parsed.combat().downed().slowAmount(),
				"the named slowAmount key must change");
		assertEquals(0.25, parsed.combat().session().minHungerFraction(),
				"the named minHungerFraction key must change");
		assertEquals(10.0, parsed.combat().session().fullHunger(),
				"the named fullHunger key must change");
		assertEquals(ServerConfig.Combat.Roll.DEFAULTS, parsed.combat().roll(),
				"downed/session changes must not change roll defaults");
	}

	@Test
	void combatDownedFloorAndHungerWrongTypesFallBackToDefaults() {
		ServerConfig wrongTypes = ServerConfig.parse("""
				{"combat":{"downed":{"floorHealth":"high","slowAmount":false},
				"session":{"minHungerFraction":"half","fullHunger":true}}}
				""");
		assertEquals(ServerConfig.Combat.Downed.DEFAULTS.floorHealth(),
				wrongTypes.combat().downed().floorHealth(),
				"a wrong-typed floorHealth must fall back to its default");
		assertEquals(ServerConfig.Combat.Downed.DEFAULTS.slowAmount(),
				wrongTypes.combat().downed().slowAmount(),
				"a wrong-typed slowAmount must fall back to its default");
		assertEquals(ServerConfig.Combat.Session.DEFAULTS.minHungerFraction(),
				wrongTypes.combat().session().minHungerFraction(),
				"a wrong-typed minHungerFraction must fall back to its default");
		assertEquals(ServerConfig.Combat.Session.DEFAULTS.fullHunger(),
				wrongTypes.combat().session().fullHunger(),
				"a wrong-typed fullHunger must fall back to its default");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{"downed":[],"session":true}}
				""").combat(), "non-object downed/session sections must use defaults");
	}

	@Test
	void combatDownedFloorAndHungerOutOfRangeValuesAreClamped() {
		ServerConfig high = ServerConfig.parse("""
				{"combat":{"downed":{"floorHealth":999,"slowAmount":1},
				"session":{"minHungerFraction":99,"fullHunger":999}}}
				""");
		assertEquals(100.0, high.combat().downed().floorHealth(), "floorHealth clamps to 100");
		assertEquals(0.0, high.combat().downed().slowAmount(), "slowAmount clamps to 0");
		assertEquals(1.0, high.combat().session().minHungerFraction(),
				"minHungerFraction clamps to 1");
		assertEquals(20.0, high.combat().session().fullHunger(), "fullHunger clamps to 20");

		ServerConfig low = ServerConfig.parse("""
				{"combat":{"downed":{"floorHealth":0,"slowAmount":-5},
				"session":{"minHungerFraction":-1,"fullHunger":0}}}
				""");
		assertEquals(0.1, low.combat().downed().floorHealth(), "floorHealth clamps to 0.1");
		assertEquals(-1.0, low.combat().downed().slowAmount(), "slowAmount clamps to -1");
		assertEquals(0.0, low.combat().session().minHungerFraction(),
				"minHungerFraction clamps to 0");
		assertEquals(1.0, low.combat().session().fullHunger(), "fullHunger clamps to 1");
	}

	@Test
	void combatDangerZoneDefaultsMatchShippedConstants() {
		ServerConfig.Combat.DangerZone d = ServerConfig.DEFAULTS.combat().dangerZone();
		assertEquals(dev.g2xmc.combat.DangerZones.TELEGRAPH_TICKS, d.telegraphTicks(),
				"dangerZone.telegraphTicks default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.DangerZones.DEFAULT_RADIUS, d.defaultRadius(),
				"dangerZone.defaultRadius default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.DangerZones.STRIKE_DAMAGE, d.damage(),
				"dangerZone.damage default must come from the shipped constant");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{"dangerZone":{}}}
				""").combat(), "an empty dangerZone section must use defaults");
	}

	@Test
	void partialCombatDangerZoneConfigOnlyChangesNamedKeys() {
		ServerConfig parsed = ServerConfig.parse("""
				{"combat":{"dangerZone":{"telegraphTicks":5,"damage":7.0}}}
				""");
		assertEquals(5, parsed.combat().dangerZone().telegraphTicks(),
				"the named telegraphTicks key must change");
		assertEquals(7.0, parsed.combat().dangerZone().damage(),
				"the named damage key must change");
		assertEquals(dev.g2xmc.combat.DangerZones.DEFAULT_RADIUS,
				parsed.combat().dangerZone().defaultRadius(),
				"unnamed dangerZone keys must stay at their defaults");
		assertEquals(ServerConfig.Combat.Recoil.DEFAULTS, parsed.combat().recoil(),
				"the dangerZone section must not change recoil defaults");
	}

	@Test
	void combatDangerZoneWrongTypesFallBackToDefaults() {
		ServerConfig wrongTypes = ServerConfig.parse("""
				{"combat":{"dangerZone":{"telegraphTicks":"soon","damage":false}}}
				""");
		assertEquals(ServerConfig.Combat.DangerZone.DEFAULTS.telegraphTicks(),
				wrongTypes.combat().dangerZone().telegraphTicks(),
				"a wrong-typed telegraphTicks must fall back to its default");
		assertEquals(ServerConfig.Combat.DangerZone.DEFAULTS.damage(),
				wrongTypes.combat().dangerZone().damage(),
				"a wrong-typed damage must fall back to its default");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{"dangerZone":[]}}
				""").combat(), "a non-object dangerZone section must use defaults");
	}

	@Test
	void combatDangerZoneOutOfRangeValuesAreClamped() {
		ServerConfig high = ServerConfig.parse("""
				{"combat":{"dangerZone":{"telegraphTicks":999,"defaultRadius":999,
				"damage":999}}}
				""");
		assertEquals(200, high.combat().dangerZone().telegraphTicks(),
				"telegraphTicks clamps to 200");
		assertEquals(32.0, high.combat().dangerZone().defaultRadius(),
				"defaultRadius clamps to 32");
		assertEquals(100.0, high.combat().dangerZone().damage(), "damage clamps to 100");

		ServerConfig low = ServerConfig.parse("""
				{"combat":{"dangerZone":{"telegraphTicks":0,"defaultRadius":0,"damage":-1}}}
				""");
		assertEquals(1, low.combat().dangerZone().telegraphTicks(), "telegraphTicks clamps to 1");
		assertEquals(0.5, low.combat().dangerZone().defaultRadius(),
				"defaultRadius clamps to 0.5");
		assertEquals(0.0, low.combat().dangerZone().damage(), "damage clamps to 0");
	}

	@Test
	void combatMeleeRecoilDefaultsMatchShippedConstants() {
		ServerConfig.Combat.Melee m = ServerConfig.DEFAULTS.combat().melee();
		assertEquals(dev.g2xmc.combat.QuickMelee.REACH, m.reach(),
				"melee.reach default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.QuickMelee.MIN_FACING, m.minFacing(),
				"melee.minFacing default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.QuickMelee.STAMINA_COST, m.staminaCost(),
				"melee.staminaCost default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.Recoil.RECOVERY_PER_TICK,
				ServerConfig.DEFAULTS.combat().recoil().recoveryPerTick(),
				"recoil.recoveryPerTick default must come from the shipped constant");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{"melee":{},"recoil":{}}}
				""").combat(), "empty melee/recoil sections must use defaults");
	}

	@Test
	void partialCombatMeleeRecoilConfigOnlyChangesNamedKeys() {
		ServerConfig parsed = ServerConfig.parse("""
				{"combat":{"melee":{"reach":4.5,"staminaCost":20.0},
				"recoil":{"recoveryPerTick":0.25}}}
				""");
		assertEquals(4.5, parsed.combat().melee().reach(), "the named reach key must change");
		assertEquals(20.0, parsed.combat().melee().staminaCost(),
				"the named staminaCost key must change");
		assertEquals(0.25, parsed.combat().recoil().recoveryPerTick(),
				"the named recoveryPerTick key must change");
		assertEquals(dev.g2xmc.combat.QuickMelee.MIN_FACING,
				parsed.combat().melee().minFacing(),
				"unnamed melee keys must stay at their defaults");
		assertEquals(ServerConfig.Combat.Damage.DEFAULTS, parsed.combat().damage(),
				"the melee/recoil sections must not change damage defaults");
	}

	@Test
	void combatMeleeRecoilWrongTypesFallBackToDefaults() {
		ServerConfig wrongTypes = ServerConfig.parse("""
				{"combat":{"melee":{"reach":"long"},"recoil":{"recoveryPerTick":false}}}
				""");
		assertEquals(ServerConfig.Combat.Melee.DEFAULTS.reach(),
				wrongTypes.combat().melee().reach(),
				"a wrong-typed reach must fall back to its default");
		assertEquals(ServerConfig.Combat.Recoil.DEFAULTS.recoveryPerTick(),
				wrongTypes.combat().recoil().recoveryPerTick(),
				"a wrong-typed recoveryPerTick must fall back to its default");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{"melee":[],"recoil":true}}
				""").combat(), "non-object melee/recoil sections must use defaults");
	}

	@Test
	void combatMeleeRecoilOutOfRangeValuesAreClamped() {
		ServerConfig high = ServerConfig.parse("""
				{"combat":{"melee":{"reach":999,"minFacing":5,"staminaCost":99999},
				"recoil":{"recoveryPerTick":2}}}
				""");
		assertEquals(10.0, high.combat().melee().reach(), "reach clamps to 10");
		assertEquals(1.0, high.combat().melee().minFacing(), "minFacing clamps to 1");
		assertEquals(1000.0, high.combat().melee().staminaCost(),
				"staminaCost clamps to 1000");
		assertEquals(1.0, high.combat().recoil().recoveryPerTick(),
				"recoveryPerTick clamps to 1");

		ServerConfig low = ServerConfig.parse("""
				{"combat":{"melee":{"reach":0,"minFacing":-5,"staminaCost":-1},
				"recoil":{"recoveryPerTick":-1}}}
				""");
		assertEquals(0.5, low.combat().melee().reach(), "reach clamps to 0.5");
		assertEquals(-1.0, low.combat().melee().minFacing(), "minFacing clamps to -1");
		assertEquals(0.0, low.combat().melee().staminaCost(), "staminaCost clamps to 0");
		assertEquals(0.0, low.combat().recoil().recoveryPerTick(),
				"recoveryPerTick clamps to 0");
	}

	@Test
	void combatDamageDefaultsMatchShippedConstants() {
		ServerConfig.Combat.Damage d = ServerConfig.DEFAULTS.combat().damage();
		assertEquals(dev.g2xmc.combat.DamagePipeline.PAIN_FRACTION, d.painFraction(),
				"painFraction default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CriticalHit.BASE_CRIT_MULTIPLIER, d.critMultiplier(),
				"critMultiplier default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CriticalHit.WEAK_POINT_HEIGHT, d.weakPointHeight(),
				"weakPointHeight default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CriticalHit.BASE_BACKSTAB_ARC_DEGREES,
				d.backstabArcDegrees(), "backstabArcDegrees default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CriticalHit.BACKSTAB_MULTIPLIER, d.backstabMultiplier(),
				"backstabMultiplier default must come from the shipped constant");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat": {"damage": {}}}
				""").combat(), "an empty damage section must use defaults");
	}

	@Test
	void partialCombatDamageConfigOnlyChangesNamedKeys() {
		ServerConfig parsed = ServerConfig.parse("""
				{"combat":{"damage":{"painFraction":0.5,"critMultiplier":2.0}}}
				""");
		assertEquals(0.5, parsed.combat().damage().painFraction(),
				"the named painFraction key must change");
		assertEquals(2.0, parsed.combat().damage().critMultiplier(),
				"the named critMultiplier key must change");
		assertEquals(dev.g2xmc.combat.CriticalHit.WEAK_POINT_HEIGHT,
				parsed.combat().damage().weakPointHeight(),
				"unnamed damage keys must stay at their defaults");
		assertEquals(ServerConfig.Combat.Resources.DEFAULTS, parsed.combat().resources(),
				"the damage section must not change resource defaults");
	}

	@Test
	void combatDamageWrongTypesFallBackToDefaults() {
		ServerConfig wrongTypes = ServerConfig.parse("""
				{"combat":{"damage":{"painFraction":"lots","backstabMultiplier":false}}}
				""");
		assertEquals(ServerConfig.Combat.Damage.DEFAULTS.painFraction(),
				wrongTypes.combat().damage().painFraction(),
				"a wrong-typed painFraction must fall back to its default");
		assertEquals(ServerConfig.Combat.Damage.DEFAULTS.backstabMultiplier(),
				wrongTypes.combat().damage().backstabMultiplier(),
				"a wrong-typed backstabMultiplier must fall back to its default");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{"damage":[]}}
				""").combat(), "a non-object damage section must use defaults");
	}

	@Test
	void combatDamageOutOfRangeValuesAreClamped() {
		ServerConfig high = ServerConfig.parse("""
				{"combat":{"damage":{"painFraction":9,"critMultiplier":99,
				"weakPointHeight":9,"backstabArcDegrees":999,"backstabMultiplier":99}}}
				""");
		assertEquals(1.0, high.combat().damage().painFraction(), "painFraction clamps to 1");
		assertEquals(10.0, high.combat().damage().critMultiplier(), "critMultiplier clamps to 10");
		assertEquals(1.0, high.combat().damage().weakPointHeight(), "weakPointHeight clamps to 1");
		assertEquals(360.0, high.combat().damage().backstabArcDegrees(),
				"backstabArcDegrees clamps to 360");
		assertEquals(10.0, high.combat().damage().backstabMultiplier(),
				"backstabMultiplier clamps to 10");

		ServerConfig low = ServerConfig.parse("""
				{"combat":{"damage":{"painFraction":-1,"critMultiplier":0,
				"weakPointHeight":-1,"backstabArcDegrees":-1,"backstabMultiplier":0}}}
				""");
		assertEquals(0.0, low.combat().damage().painFraction(), "painFraction clamps to 0");
		assertEquals(1.0, low.combat().damage().critMultiplier(), "critMultiplier clamps to 1");
		assertEquals(0.0, low.combat().damage().weakPointHeight(), "weakPointHeight clamps to 0");
		assertEquals(0.0, low.combat().damage().backstabArcDegrees(),
				"backstabArcDegrees clamps to 0");
		assertEquals(1.0, low.combat().damage().backstabMultiplier(),
				"backstabMultiplier clamps to 1");
	}

	@Test
	void combatResourcesDefaultsMatchShippedConstants() {
		ServerConfig.Combat.Resources d = ServerConfig.DEFAULTS.combat().resources();
		assertEquals(dev.g2xmc.combat.CombatResources.BASE_STAMINA, d.baseStamina(),
				"baseStamina default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CombatResources.STAMINA_REGEN_PER_SECOND,
				d.staminaRegenPerSecond(), "staminaRegenPerSecond default");
		assertEquals(dev.g2xmc.combat.CombatResources.BASE_STAMINA_DELAY_SECONDS,
				d.baseStaminaDelaySeconds(), "baseStaminaDelaySeconds default");
		assertEquals(dev.g2xmc.combat.CombatResources.ROLL_COST, d.rollCost(), "rollCost default");
		assertEquals(dev.g2xmc.combat.CombatResources.SLIDE_COST, d.slideCost(), "slideCost default");
		assertEquals(dev.g2xmc.combat.CombatResources.SHIELD_REGEN_PER_SECOND,
				d.shieldRegenPerSecond(), "shieldRegenPerSecond default");
		assertEquals(dev.g2xmc.combat.CombatResources.BASE_SHIELD_DELAY_SECONDS,
				d.baseShieldDelaySeconds(), "baseShieldDelaySeconds default");
		assertEquals(dev.g2xmc.combat.CombatResources.SHIELD_ARC_DEGREES,
				d.shieldArcDegrees(), "shieldArcDegrees default");
		assertEquals(dev.g2xmc.combat.CombatResources.PAIN_CAP_FRACTION,
				d.painCapFraction(), "painCapFraction default");
		assertEquals(dev.g2xmc.combat.CombatResources.PAIN_DECAY_PER_SECOND,
				d.painDecayPerSecond(), "painDecayPerSecond default");
		assertEquals(dev.g2xmc.combat.CombatResources.PAIN_STUN_MOVE_PENALTY,
				d.painStunMovePenalty(), "painStunMovePenalty default");
		assertEquals(dev.g2xmc.combat.CombatResources.PAIN_STUN_RELEASE_FRACTION,
				d.painStunReleaseFraction(), "painStunReleaseFraction default");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat": {"resources": {}}}
				""").combat(), "an empty resources section must use defaults");
	}

	@Test
	void partialCombatResourcesConfigOnlyChangesNamedKeys() {
		ServerConfig parsed = ServerConfig.parse("""
				{"combat":{"resources":{"baseStamina":150.0,"rollCost":30.0}}}
				""");
		assertEquals(150.0, parsed.combat().resources().baseStamina(),
				"the named baseStamina key must change");
		assertEquals(30.0, parsed.combat().resources().rollCost(),
				"the named rollCost key must change");
		assertEquals(dev.g2xmc.combat.CombatResources.SLIDE_COST,
				parsed.combat().resources().slideCost(),
				"unnamed resources keys must stay at their defaults");
		assertEquals(ServerConfig.Combat.Resources.DEFAULTS.shieldArcDegrees(),
				parsed.combat().resources().shieldArcDegrees(),
				"the resources section must not change shieldArcDegrees");
		assertEquals(ServerConfig.Hearing.DEFAULTS, parsed.hearing(),
				"the resources section must not change hearing defaults");
	}

	@Test
	void combatResourcesWrongTypesFallBackToDefaults() {
		ServerConfig wrongTypes = ServerConfig.parse("""
				{"combat":{"resources":{"baseStamina":"fast","painStunMovePenalty":false}}}
				""");
		assertEquals(ServerConfig.Combat.Resources.DEFAULTS.baseStamina(),
				wrongTypes.combat().resources().baseStamina(),
				"a wrong-typed baseStamina must fall back to its default");
		assertEquals(ServerConfig.Combat.Resources.DEFAULTS.painStunMovePenalty(),
				wrongTypes.combat().resources().painStunMovePenalty(),
				"a wrong-typed painStunMovePenalty must fall back to its default");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{"resources":[]}}
				""").combat(), "a non-object resources section must use defaults");
	}

	@Test
	void combatResourcesOutOfRangeValuesAreClamped() {
		ServerConfig high = ServerConfig.parse("""
				{"combat":{"resources":{"baseStamina":999999,"shieldArcDegrees":999,
				"painStunMovePenalty":1,"painStunReleaseFraction":2}}}
				""");
		assertEquals(10000.0, high.combat().resources().baseStamina(),
				"baseStamina clamps to 10000");
		assertEquals(360.0, high.combat().resources().shieldArcDegrees(),
				"shieldArcDegrees clamps to 360");
		assertEquals(0.0, high.combat().resources().painStunMovePenalty(),
				"painStunMovePenalty clamps to 0");
		assertEquals(1.0, high.combat().resources().painStunReleaseFraction(),
				"painStunReleaseFraction clamps to 1");

		ServerConfig low = ServerConfig.parse("""
				{"combat":{"resources":{"baseStamina":0,"shieldArcDegrees":-1,
				"painStunMovePenalty":-5,"painStunReleaseFraction":-1}}}
				""");
		assertEquals(1.0, low.combat().resources().baseStamina(), "baseStamina clamps to 1");
		assertEquals(0.0, low.combat().resources().shieldArcDegrees(),
				"shieldArcDegrees clamps to 0");
		assertEquals(-1.0, low.combat().resources().painStunMovePenalty(),
				"painStunMovePenalty clamps to -1");
		assertEquals(0.0, low.combat().resources().painStunReleaseFraction(),
				"painStunReleaseFraction clamps to 0");
	}

	@Test
	void combatEatingBackpackDefaultsMatchShippedConstants() {
		assertEquals(dev.g2xmc.combat.CombatEating.REQUEST_TTL_TICKS,
				ServerConfig.DEFAULTS.combat().eating().requestTtlTicks(),
				"combat.eating.requestTtlTicks default must come from the shipped constant");
		assertEquals(dev.g2xmc.combat.CombatBackpack.SESSION_TICKS,
				ServerConfig.DEFAULTS.combat().backpack().sessionTicks(),
				"combat.backpack.sessionTicks default must come from the shipped constant");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat": {}}
				""").combat(), "missing eating/backpack sections must use defaults");
	}

	@Test
	void partialCombatEatingBackpackConfigOnlyChangesNamedKeys() {
		ServerConfig parsed = ServerConfig.parse("""
				{"combat":{"eating":{"requestTtlTicks":15},"backpack":{"sessionTicks":25}}}
				""");
		assertEquals(15, parsed.combat().eating().requestTtlTicks(),
				"the named requestTtlTicks key must change");
		assertEquals(25, parsed.combat().backpack().sessionTicks(),
				"the named sessionTicks key must change");
		assertEquals(ServerConfig.Combat.Aim.DEFAULTS, parsed.combat().aim(),
				"the eating/backpack sections must not change aim defaults");
		assertEquals(ServerConfig.Combat.Roll.DEFAULTS, parsed.combat().roll(),
				"the eating/backpack sections must not change roll defaults");
		assertEquals(ServerConfig.Hearing.DEFAULTS, parsed.hearing(),
				"the eating/backpack sections must not change hearing defaults");
	}

	@Test
	void combatEatingBackpackWrongTypesFallBackToDefaults() {
		ServerConfig wrongTypes = ServerConfig.parse("""
				{"combat":{"eating":{"requestTtlTicks":"slow"},
				"backpack":{"sessionTicks":2.5}}}
				""");
		assertEquals(ServerConfig.Combat.Eating.DEFAULTS, wrongTypes.combat().eating(),
				"a wrong-typed eating value must fall back to its default");
		assertEquals(ServerConfig.Combat.Backpack.DEFAULTS, wrongTypes.combat().backpack(),
				"a wrong-typed backpack value must fall back to its default");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.parse("""
				{"combat":{"eating":[],"backpack":true}}
				""").combat(), "non-object eating/backpack sections must use defaults");
	}

	@Test
	void combatEatingBackpackOutOfRangeValuesAreClamped() {
		ServerConfig high = ServerConfig.parse("""
				{"combat":{"eating":{"requestTtlTicks":99999},
				"backpack":{"sessionTicks":99999}}}
				""");
		assertEquals(1200, high.combat().eating().requestTtlTicks(),
				"requestTtlTicks clamps to 1200");
		assertEquals(2400, high.combat().backpack().sessionTicks(),
				"sessionTicks clamps to 2400");

		ServerConfig low = ServerConfig.parse("""
				{"combat":{"eating":{"requestTtlTicks":0},
				"backpack":{"sessionTicks":0}}}
				""");
		assertEquals(1, low.combat().eating().requestTtlTicks(), "requestTtlTicks clamps to 1");
		assertEquals(1, low.combat().backpack().sessionTicks(), "sessionTicks clamps to 1");
	}

	@Test
	void applyInstallsTheModelAndResetRestoresDefaults() {
		ServerConfig configured = ServerConfig.parse("""
				{
				  "hearing": {"priority": "VISION_FIRST"},
				  "noise": {"blocksPerLoudness": 4.0},
				  "combat": {
				    "downed": {"timeoutTicks": 5, "reviveHealthFraction": 0.5, "allyRadius": 4.0,
				               "floorHealth": 2.5, "slowAmount": -0.5},
				    "session": {"reentryCooldownTicks": 0, "exitRegenWindowTicks": 10,
				                "minHungerFraction": 0.25, "fullHunger": 10.0},
				    "roll": {"invulnerableTicks": 11, "slideInvulnerableTicks": 12,
				             "speed": 2.0, "slideSpeed": 2.5, "cooldownTicks": 7},
				    "aim": {"raiseTicks": 13, "stillSpeedSqr": 0.25},
				    "swap": {"baseTicks": 9},
				    "eating": {"requestTtlTicks": 15},
				    "backpack": {"sessionTicks": 25},
				    "resources": {"baseStamina": 150.0, "staminaRegenPerSecond": 20.0,
				                  "baseStaminaDelaySeconds": 2.0, "rollCost": 30.0,
				                  "slideCost": 25.0, "shieldRegenPerSecond": 4.0,
				                  "baseShieldDelaySeconds": 1.0, "shieldArcDegrees": 180.0,
				                  "painCapFraction": 0.25, "painDecayPerSecond": 4.0,
				                  "painStunMovePenalty": -0.2,
				                  "painStunReleaseFraction": 0.25},
				    "damage": {"painFraction": 0.5, "critMultiplier": 2.0,
				               "weakPointHeight": 0.25, "backstabArcDegrees": 180.0,
				               "backstabMultiplier": 2.5},
				    "melee": {"reach": 4.5, "minFacing": 0.25, "staminaCost": 20.0},
				    "recoil": {"recoveryPerTick": 0.25},
				    "dangerZone": {"telegraphTicks": 5, "defaultRadius": 2.0, "damage": 7.0}
				  }
				}
				""");
		ServerConfig.apply(configured);
		assertSame(configured, ServerConfig.current(), "apply must make the config current");
		assertEquals(5.6, NoiseBus.resolve(fire(1.0)).radius(), 1e-12,
				"apply must install the configured noise model on the bus (1.0 x 1.4 x 4.0 = 5.6)");
		assertEquals(HearingPriority.VISION_FIRST,
				dev.g2xmc.hearing.HearingController.machine().config().priority(),
				"apply must reconfigure the hearing state machine");
		assertEquals(5, ServerConfig.current().combat().downed().timeoutTicks(),
				"apply must expose the configured combat.downed timeout");
		assertEquals(0.5, ServerConfig.current().combat().downed().reviveHealthFraction(), 0.0,
				"apply must expose the configured combat.downed revive fraction");
		assertEquals(4.0, ServerConfig.current().combat().downed().allyRadius(), 0.0,
				"apply must expose the configured combat.downed ally radius");
		assertEquals(0, ServerConfig.current().combat().session().reentryCooldownTicks(),
				"apply must expose the configured combat.session reentry cooldown");
		assertEquals(10, ServerConfig.current().combat().session().exitRegenWindowTicks(),
				"apply must expose the configured combat.session exit window");
		assertEquals(2.5, ServerConfig.current().combat().downed().floorHealth(),
				"apply must expose the configured combat.downed floorHealth");
		assertEquals(-0.5, ServerConfig.current().combat().downed().slowAmount(),
				"apply must expose the configured combat.downed slowAmount");
		assertEquals(0.25, ServerConfig.current().combat().session().minHungerFraction(),
				"apply must expose the configured combat.session minHungerFraction");
		assertEquals(10.0, ServerConfig.current().combat().session().fullHunger(),
				"apply must expose the configured combat.session fullHunger");
		assertEquals(11, ServerConfig.current().combat().roll().invulnerableTicks(),
				"apply must expose the configured combat.roll roll invulnerability");
		assertEquals(12, ServerConfig.current().combat().roll().slideInvulnerableTicks(),
				"apply must expose the configured combat.roll slide invulnerability");
		assertEquals(2.0, ServerConfig.current().combat().roll().speed(), 0.0,
				"apply must expose the configured combat.roll speed");
		assertEquals(2.5, ServerConfig.current().combat().roll().slideSpeed(), 0.0,
				"apply must expose the configured combat.roll slide speed");
		assertEquals(7, ServerConfig.current().combat().roll().cooldownTicks(),
				"apply must expose the configured combat.roll cooldown");
		assertEquals(13, ServerConfig.current().combat().aim().raiseTicks(),
				"apply must expose the configured combat.aim raiseTicks");
		assertEquals(0.25, ServerConfig.current().combat().aim().stillSpeedSqr(), 0.0,
				"apply must expose the configured combat.aim stillSpeedSqr");
		assertEquals(9, ServerConfig.current().combat().swap().baseTicks(),
				"apply must expose the configured combat.swap baseTicks");
		assertEquals(15, ServerConfig.current().combat().eating().requestTtlTicks(),
				"apply must expose the configured combat.eating requestTtlTicks");
		assertEquals(25, ServerConfig.current().combat().backpack().sessionTicks(),
				"apply must expose the configured combat.backpack sessionTicks");
		assertEquals(150.0, ServerConfig.current().combat().resources().baseStamina(),
				"apply must expose the configured combat.resources baseStamina");
		assertEquals(30.0, ServerConfig.current().combat().resources().rollCost(),
				"apply must expose the configured combat.resources rollCost");
		assertEquals(180.0, ServerConfig.current().combat().resources().shieldArcDegrees(),
				"apply must expose the configured combat.resources shieldArcDegrees");
		assertEquals(-0.2, ServerConfig.current().combat().resources().painStunMovePenalty(),
				"apply must expose the configured combat.resources painStunMovePenalty");
		assertEquals(0.5, ServerConfig.current().combat().damage().painFraction(),
				"apply must expose the configured combat.damage painFraction");
		assertEquals(2.0, ServerConfig.current().combat().damage().critMultiplier(),
				"apply must expose the configured combat.damage critMultiplier");
		assertEquals(0.25, ServerConfig.current().combat().damage().weakPointHeight(),
				"apply must expose the configured combat.damage weakPointHeight");
		assertEquals(180.0, ServerConfig.current().combat().damage().backstabArcDegrees(),
				"apply must expose the configured combat.damage backstabArcDegrees");
		assertEquals(2.5, ServerConfig.current().combat().damage().backstabMultiplier(),
				"apply must expose the configured combat.damage backstabMultiplier");
		assertEquals(4.5, ServerConfig.current().combat().melee().reach(),
				"apply must expose the configured combat.melee reach");
		assertEquals(0.25, ServerConfig.current().combat().melee().minFacing(),
				"apply must expose the configured combat.melee minFacing");
		assertEquals(20.0, ServerConfig.current().combat().melee().staminaCost(),
				"apply must expose the configured combat.melee staminaCost");
		assertEquals(0.25, ServerConfig.current().combat().recoil().recoveryPerTick(),
				"apply must expose the configured combat.recoil recoveryPerTick");
		assertEquals(5, ServerConfig.current().combat().dangerZone().telegraphTicks(),
				"apply must expose the configured combat.dangerZone telegraphTicks");
		assertEquals(2.0, ServerConfig.current().combat().dangerZone().defaultRadius(),
				"apply must expose the configured combat.dangerZone defaultRadius");
		assertEquals(7.0, ServerConfig.current().combat().dangerZone().damage(),
				"apply must expose the configured combat.dangerZone damage");

		ServerConfig.reset();
		assertSame(ServerConfig.DEFAULTS, ServerConfig.current(),
				"reset must restore the default config");
		assertEquals(ServerConfig.Combat.DEFAULTS, ServerConfig.current().combat(),
				"reset must restore the default combat module");
		assertSame(WeightedNoiseModel.DEFAULT, NoiseBus.model(),
				"reset must restore the shipped model instance");
		assertEquals(HearingPriority.HEARING_FIRST,
				dev.g2xmc.hearing.HearingController.machine().config().priority(),
				"reset must restore the default hearing priority");
	}
}
