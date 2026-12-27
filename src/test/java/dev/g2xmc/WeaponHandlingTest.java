package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.combat.AimState;
import dev.g2xmc.combat.Recoil;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.combat.WeaponSwap;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;

/**
 * Guards the B5 handling model: recoil, the two spread cones, slot semantics and
 * the swap timing.
 *
 * <p>Everything here is pure arithmetic over data or over the item-free slot
 * rule, so it runs without a Minecraft bootstrap. The parts that need a world
 * (an actual shot moving the view, a swap blocking a shot) live in
 * {@code SliceGameTest}.
 */
class WeaponHandlingTest {
	private static final String WEAPONS = "/data/g2xmc/gameplay/weapons.json";

	private static JsonObject weaponsRoot() {
		try (InputStream in = WeaponHandlingTest.class.getResourceAsStream(WEAPONS)) {
			if (in == null) {
				throw new AssertionError("missing classpath resource " + WEAPONS);
			}
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new AssertionError("could not read " + WEAPONS, e);
		}
	}

	// ---- data: recoil and the aimed cone ---------------------------------

	@Test
	void recoilFollowsTheDocumentedAnchor() {
		JsonObject conversion = weaponsRoot().getAsJsonObject("conversion");
		var ruleElement = conversion.get("recoil_conversion");
		assertTrue(ruleElement != null && ruleElement.isJsonPrimitive(),
				"weapons.json must document the recoil derivation");
		// The rule is stated in one readable string; the test re-derives from it so a
		// hand-edited row cannot drift away from the anchor.
		String rule = ruleElement.getAsString();
		assertTrue(rule.contains("1.8"), "the anchor vertical kick must be recorded");
		assertTrue(rule.contains("0.6"), "the anchor horizontal kick must be recorded");

		double anchorDamage = 6.0;
		double anchorVertical = 1.8;
		double anchorHorizontal = 0.6;
		for (WeaponDefinition def : GameplayData.weapons().values()) {
			WeaponDefinition.Mc mc = def.mc();
			double ratio = mc.damage() / anchorDamage;
			assertEquals(anchorVertical * ratio, mc.recoilVertical(), 1e-6,
					def.id() + " vertical recoil must scale with per-shot damage");
			assertEquals(anchorHorizontal * ratio, mc.recoilHorizontal(), 1e-6,
					def.id() + " horizontal recoil must scale with per-shot damage");
			assertEquals(3, mc.recoilRecoveryTicks(), def.id() + " recovers within 3 ticks");
		}
	}

	@Test
	void aimedConeIsAProportionalTighteningOfTheHipCone() {
		JsonObject aim = weaponsRoot().getAsJsonObject("conversion").getAsJsonObject("aim");
		double ratio = aim.get("ratio").getAsDouble();
		assertTrue(ratio > 0.0 && ratio < 1.0, "ADS must tighten the cone, not flip or widen it");
		assertEquals(4, aim.get("raise_ticks").getAsInt(), "the raise time is the documented 0.2 s");

		for (WeaponDefinition def : GameplayData.weapons().values()) {
			WeaponDefinition.Mc mc = def.mc();
			assertEquals(mc.spreadDegrees() * ratio, mc.spreadAdsDegrees(), 1e-9,
					def.id() + " aimed spread must be hip spread * ratio");
			assertTrue(mc.spreadAdsDegrees() <= mc.spreadDegrees(), def.id() + " aiming never widens");
		}
		// A perfectly straight weapon (the camera) stays straight.
		assertEquals(0.0, GameplayData.weapon("camera").mc().spreadAdsDegrees(), 1e-12);
		// The marksman rifle is the tightest aimed cone in the table.
		assertTrue(GameplayData.weapon("rf").mc().spreadAdsDegrees()
				< GameplayData.weapon("lmg").mc().spreadAdsDegrees());
	}

	// ---- recoil math ------------------------------------------------------

	@Test
	void recoilKickScalesWithStrengthAndStaysDirectional() {
		// STR at the cap reduces recoil by 29% (stats.json recoil_percent).
		Recoil.Kick full = Recoil.kick(1.0, 0.4, 1.0, 0.0, 1.0);
		Recoil.Kick strong = Recoil.kick(1.0, 0.4, 0.71, 0.0, 1.0);
		assertEquals(0.85, full.pitch(), 1e-9, "the low random draw is 85% of nominal");
		assertEquals(0.4, full.yaw(), 1e-9);
		assertEquals(full.pitch() * 0.71, strong.pitch(), 1e-9, "strength scales the kick");
		assertEquals(full.yaw() * 0.71, strong.yaw(), 1e-9);

		// The horizontal draw is signed: a left roll kicks the other way.
		assertEquals(-0.4, Recoil.kick(1.0, 0.4, 1.0, 0.0, -1.0).yaw(), 1e-9);

		// A pathological strength debuff cannot invert the kick.
		Recoil.Kick inverted = Recoil.kick(1.0, 0.4, -5.0, 0.5, 0.0);
		assertTrue(inverted.pitch() > 0.0, "the kick must never point down");
		assertEquals(0.0, inverted.yaw(), 1e-12);
	}

	@Test
	void recoilRecoversMostOfTheKickWithinThreeTicks() {
		var saved = dev.g2xmc.config.ServerConfig.current();
		try {
			dev.g2xmc.config.ServerConfig.apply(dev.g2xmc.config.ServerConfig.parse("""
					{"combat":{"recoil":{"recoveryPerTick":0.65}}}
					"""));
			double pending = 3.0;
			double afterOne = Recoil.recover(pending);
			double afterTwo = Recoil.recover(afterOne);
			double afterThree = Recoil.recover(afterTwo);
			assertTrue(afterThree < pending * 0.1,
					"3 ticks must return more than 90% (left " + afterThree + " of " + pending + ")");
			assertEquals(0.0, Recoil.recover(0.0), 1e-12);
		} finally {
			dev.g2xmc.config.ServerConfig.apply(saved);
		}
	}

	@Test
	void defaultRecoveryKeepsTheShotVisible() {
		double afterThree = Recoil.recover(Recoil.recover(Recoil.recover(1)));
		assertEquals(0.636056, afterThree, 1e-6);
	}

	// ---- ADS spread -------------------------------------------------------

	@Test
	void fullAimAndStandingStillCollapsesTheConeToZero() {
		assertEquals(0.0, AimState.spread(3.0, 1.05, 1.0, true), 1e-12);
		// Aimed but moving: the aimed cone still applies.
		assertEquals(1.05, AimState.spread(3.0, 1.05, 1.0, false), 1e-12);
		// Half-raised: halfway between the two cones, never zero.
		assertEquals(2.025, AimState.spread(3.0, 1.05, 0.5, true), 1e-9);
		assertEquals(3.0, AimState.spread(3.0, 1.05, 0.0, true), 1e-12, "sights down is pure hip fire");
	}

	@Test
	void aimedSpreadNeverExceedsTheHipConeEvenWithBadData() {
		// Defensive: a hand-edited row with ads > hip must not make aiming worse.
		assertEquals(3.0, AimState.spread(3.0, 9.0, 1.0, false), 1e-12);
		// A raise value above 1 is clamped instead of overshooting past the aimed cone.
		assertEquals(1.0, AimState.spread(3.0, 1.0, 2.0, false), 1e-12);
	}

	// ---- swap timing -----------------------------------------------------

	@Test
	void gunSwapUsesTheSixTickBaseAndAgiSpeedsItUp() {
		assertEquals(6, WeaponSwap.swapTicks(0.0, 5.0, false), "base draw is 6 ticks");
		// AGI at the cap is +29% swap speed: 6 / 1.29 = 4.65 -> 5 ticks.
		assertEquals(5, WeaponSwap.swapTicks(0.29, 5.0, false));
		// A negative channel cannot make the draw instant.
		assertEquals(20, WeaponSwap.swapTicks(-0.95, 5.0, false), "the draw is capped at 20 ticks");
		assertEquals(1, WeaponSwap.swapTicks(50.0, 5.0, false), "never faster than a tick");
	}

	@Test
	void meleeSwapReusesHalfTheVanillaAttackInterval() {
		// Default attack speed 4.0 -> 5 tick interval -> 2.5 -> 3 ticks.
		assertEquals(3, WeaponSwap.swapTicks(0.0, 5.0, true));
		assertEquals(3, WeaponSwap.swapTicks(0.0, 6.0, true));
		assertEquals(10, WeaponSwap.swapTicks(0.0, 20.0, true));
		// The AGI swap channel is ignored for a melee draw: vanilla attack speed is.
		assertEquals(3, WeaponSwap.swapTicks(-0.9, 5.0, true));
	}

	// ---- slot semantics --------------------------------------------------

	@Test
	void eachSlotHasItsOwnAdmissionRule() {
		List<String> ayaSidearms = List.of("camera");
		assertNull(WeaponSlots.refusalReason(0, true, "ar", ayaSidearms), "a main slot takes any gun");
		assertNull(WeaponSlots.refusalReason(1, true, "light_pistol", ayaSidearms));
		assertTrue(WeaponSlots.refusalReason(1, true, "camera", ayaSidearms) != null);
		assertEquals("主武器槽只能放枪械", WeaponSlots.refusalReason(0, false, "", ayaSidearms));
		assertNull(WeaponSlots.refusalReason(WeaponLoadout.SIDEARM, true, "camera", ayaSidearms),
				"the declared sidearm is allowed");
		assertTrue(WeaponSlots.refusalReason(WeaponLoadout.SIDEARM, true, "ar", ayaSidearms) != null,
				"a rifle is not aya's sidearm");
		assertEquals("副武器槽只能放枪械",
				WeaponSlots.refusalReason(WeaponLoadout.SIDEARM, false, "", ayaSidearms));
		assertNull(WeaponSlots.refusalReason(WeaponLoadout.MELEE, false, "", ayaSidearms),
				"the melee slot takes a non-gun");
		assertEquals("近战槽只能放近战武器",
				WeaponSlots.refusalReason(WeaponLoadout.MELEE, true, "camera", ayaSidearms));
		assertEquals("没有这个武器槽", WeaponSlots.refusalReason(9, true, "ar", ayaSidearms));
	}

	@Test
	void loadoutIsTwoMainSlotsPlusSidearmAndMelee() {
		assertEquals(4, WeaponLoadout.SIZE);
		assertTrue(WeaponLoadout.isMain(0));
		assertTrue(WeaponLoadout.isMain(1));
		assertFalse(WeaponLoadout.isMain(2), "the sidearm is not a main weapon");
		assertFalse(WeaponLoadout.isMain(3));
		assertEquals(WeaponLoadout.SIDEARM, 2);
		assertEquals(WeaponLoadout.MELEE, 3);
	}
}
