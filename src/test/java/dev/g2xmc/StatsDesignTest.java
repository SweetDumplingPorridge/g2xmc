package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.StatDefinition;
import dev.g2xmc.data.StatRules;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import org.junit.jupiter.api.Test;

/**
 * Locks the stat budget and the graduation math.
 *
 * <p>The single-stat ceiling is 282 in the original game:
 * 12 equipment slots x 16 (best single-stat roll on red gear) = 192,
 * plus 42 assignable points (40 from levels + 2 starting),
 * plus 12 slots x 2 upgrades x 2 points = 48.
 */
class StatsDesignTest {

	@Test
	void everyStatIsDefinedWithGainsAndChannelsAreKnown() {
		assertEquals(6, GameplayData.stats().size());
		for (String id : new String[] { "str", "vit", "dex", "agi", "int", "pow" }) {
			StatDefinition def = GameplayData.stat(id);
			assertNotNull(def, id + " must be defined");
			assertFalse(def.gains().isEmpty(), id + " must feed at least one channel");
			assertFalse(def.display().isBlank(), id + " needs a display name");
			for (StatDefinition.Gain gain : def.gains()) {
				assertNotNull(gain.channel(), id + " has a null channel");
				assertTrue(gain.perPoint() != 0.0, id + " has a zero-per-point gain");
			}
		}
	}

	@Test
	void statCapIsTheOriginalCeilingOf282() {
		assertEquals(282, GameplayData.statCaps().perStat());
		StatRules.Budget budget = GameplayData.statRules().budget();
		assertEquals(42, budget.levelPoints(), "40 level rewards + 2 starting points");
		assertEquals(240, budget.equipmentPointsMax(), "12 slots x 16 + 12 x 2 upgrades x 2");
		assertEquals(282, budget.graduationPoints());
		assertEquals(budget.levelPoints() + budget.equipmentPointsMax(), budget.graduationPoints());
	}

	@Test
	void graduationAt282ReachesRoughlyTwiceVanilla() {
		StatRules.GraduationTargets targets = GameplayData.statRules().graduationTargets();
		StatRules.Baseline baseline = GameplayData.statRules().baseline();
		int cap = GameplayData.statCaps().perStat();

		Map<String, Integer> allVit = Map.of("vit", cap);
		double health = baseline.maxHealth() + StatMath.channel(allVit, StatChannel.MAX_HEALTH_FLAT);
		double armor = StatMath.clampArmor(StatMath.channel(allVit, StatChannel.ARMOR_FLAT));
		assertEquals(targets.maxHealth(), health, 1e-3, "VIT at cap must reach the health target");
		assertEquals(targets.armor(), armor, 1e-3, "VIT at cap must reach the armor cap");

		Map<String, Integer> allStr = Map.of("str", cap);
		assertEquals(targets.meleeDamageMultiplier() - 1.0,
				StatMath.channel(allStr, StatChannel.MELEE_DAMAGE_PERCENT), 1e-3,
				"STR at cap must reach the melee target");

		Map<String, Integer> allInt = Map.of("int", cap);
		assertEquals(targets.gunDamageMultiplier() - 1.0,
				StatMath.channel(allInt, StatChannel.GUN_DAMAGE_PERCENT), 1e-3,
				"INT at cap must reach the gun target");

		Map<String, Integer> allPow = Map.of("pow", cap);
		assertEquals(targets.skillDamageMultiplier() - 1.0,
				StatMath.channel(allPow, StatChannel.SKILL_DAMAGE_PERCENT), 1e-3,
				"POW at cap must reach the skill target");
		assertEquals(targets.reloadTimeMultiplier() - 1.0,
				StatMath.channel(Map.of("dex", cap), StatChannel.RELOAD_TIME_PERCENT), 1e-3,
				"DEX at cap must reach the reload target");
		assertEquals(targets.movementSpeedBonus(),
				StatMath.channel(Map.of("agi", cap), StatChannel.MOVEMENT_SPEED_PERCENT), 1e-3,
				"AGI at cap must reach the movement target");
		assertEquals(targets.dodgeChance(),
				StatMath.channel(Map.of("dex", cap), StatChannel.DODGE_CHANCE_PERCENT), 1e-3,
				"DEX at cap must reach the dodge target");
		assertEquals(targets.critChance(),
				StatMath.channel(Map.of("dex", cap), StatChannel.GUN_CRIT_CHANCE_PERCENT), 1e-3,
				"DEX at cap must reach the crit target");
	}

	@Test
	void pointsBeyondTheCapDoNotCount() {
		Map<String, Integer> overCapped = Map.of("str", 10_000);
		assertEquals(282, StatMath.clampStat(10_000));
		double full = StatMath.channel(Map.of("str", 282), StatChannel.MELEE_DAMAGE_PERCENT);
		double over = StatMath.channel(overCapped, StatChannel.MELEE_DAMAGE_PERCENT);
		assertEquals(full, over, 1e-9, "points above the cap must not add anything");
	}

	@Test
	void negativeOrMissingPointsAreTreatedAsZero() {
		assertEquals(0, StatMath.clampStat(-5));
		assertEquals(0.0, StatMath.channel(Map.of("str", -5), StatChannel.MELEE_DAMAGE_PERCENT), 1e-9);
		assertEquals(0.0, StatMath.channel(Map.of(), StatChannel.MELEE_DAMAGE_PERCENT), 1e-9);
	}

	@Test
	void mergingPointsClampsEachEntry() {
		Map<String, Integer> merged = StatMath.add(Map.of("vit", 280), Map.of("vit", 20, "agi", 3));
		assertEquals(282, merged.get("vit"), "merge must clamp to the cap");
		assertEquals(3, merged.get("agi"));
	}

	@Test
	void scalingNeverGoesNegativeAndChancesAreClamped() {
		assertEquals(40.0, StatMath.scale(20.0, 1.0), 1e-9);
		assertEquals(0.0, StatMath.scale(20.0, -2.0), 1e-9);
		assertEquals(1.0, StatMath.clampChance(3.0), 1e-9);
		assertEquals(0.0, StatMath.clampChance(-1.0), 1e-9);
	}
}
