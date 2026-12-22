package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import dev.g2xmc.equipment.GearChannels;
import dev.g2xmc.stats.StatChannel;
import org.junit.jupiter.api.Test;

class GearChannelsTest {
	private static final double EPS = 1e-9;
	private static final Set<Integer> MAPPED = Set.of(
			1, 4, 5, 6, 7, 10, 11, 12, 13, 14,
			15, 16, 17, 18, 22, 31, 33, 35, 39, 42, 43, 44, 45, 49);

	private static Map<StatChannel, Double> one(int rawChannel, double rawValue) {
		return GearChannels.mapped(Map.of(rawChannel, rawValue));
	}

	private static void assertSingle(int rawChannel, double rawValue,
			StatChannel expectedChannel, double expectedValue) {
		Map<StatChannel, Double> got = one(rawChannel, rawValue);
		assertEquals(1, got.size(), "raw channel " + rawChannel);
		assertEquals(Set.of(expectedChannel), got.keySet(), "raw channel " + rawChannel);
		assertEquals(expectedValue, got.get(expectedChannel), EPS, "raw channel " + rawChannel);
	}

	@Test
	void percentChannelsUseTheExistingSignAndUnitConvention() {
		assertSingle(1, 0.04, StatChannel.GUN_DAMAGE_PERCENT, 0.04);
		assertSingle(4, -0.04, StatChannel.GUN_SPREAD_PERCENT, -0.04);
		assertSingle(5, 0.04, StatChannel.RELOAD_TIME_PERCENT, -0.04);
		assertSingle(6, 0.20, StatChannel.SWAP_SPEED_PERCENT, 0.20);
		assertSingle(7, -0.04, StatChannel.RECOIL_PERCENT, -0.04);
		assertSingle(10, 0.06, StatChannel.MELEE_DAMAGE_PERCENT, 0.06);
		assertSingle(11, 0.08, StatChannel.ATTACK_SPEED_PERCENT, 0.08);
		assertSingle(12, 0.10, StatChannel.SKILL_DAMAGE_PERCENT, 0.10);
		assertSingle(14, 0.04, StatChannel.CRIT_DAMAGE_PERCENT, 0.04);
		assertSingle(31, 0.04, StatChannel.DODGE_CHANCE_PERCENT, 0.04);
		assertSingle(33, -0.06, StatChannel.NOISE_PERCENT, -0.06);
		assertSingle(39, -0.06, StatChannel.STAMINA_COST_PERCENT, -0.06);
		assertSingle(42, -0.06, StatChannel.PAIN_DECAY_DELAY_PERCENT, -0.06);
		assertSingle(43, 0.03, StatChannel.MOVEMENT_SPEED_PERCENT, 0.03);
		assertSingle(44, -0.06, StatChannel.SKILL_COOLDOWN_PERCENT, -0.06);
		assertSingle(45, -0.06, StatChannel.ULT_COOLDOWN_PERCENT, -0.06);
	}

	@Test
	void shieldChannelsUseDecodedUnits() {
		assertSingle(16, 0.06, StatChannel.SHIELD_CAPACITY_PERCENT, 0.06);
		assertSingle(17, -0.6, StatChannel.SHIELD_RESET_DELAY_SECONDS, -0.6);
		assertSingle(18, 4.0, StatChannel.SHIELD_ANGLE_DEGREES, 8.0);
		assertSingle(18, 1.0, StatChannel.SHIELD_ANGLE_DEGREES, 2.0);
	}

	@Test
	void genericCritRateFeedsBothExistingCritChannels() {
		Map<StatChannel, Double> got = one(13, 0.04);
		assertEquals(Set.of(StatChannel.GUN_CRIT_CHANCE_PERCENT,
				StatChannel.MELEE_CRIT_CHANCE_PERCENT), got.keySet());
		assertEquals(0.04, got.get(StatChannel.GUN_CRIT_CHANCE_PERCENT), EPS);
		assertEquals(0.04, got.get(StatChannel.MELEE_CRIT_CHANCE_PERCENT), EPS);
	}

	@Test
	void flatChannelsUseCurrentScaledUnitsAndSlotsStayCounts() {
		assertSingle(15, 80.0, StatChannel.SHIELD_FLAT, 1600.0 / 423.0);
		assertSingle(22, 80.0, StatChannel.MAX_HEALTH_FLAT, 160.0 / 141.0);
		assertSingle(35, 160.0, StatChannel.STAMINA_MAX_FLAT, 1600.0 / 141.0);
		assertSingle(49, 4.0, StatChannel.BACKPACK_SLOTS_FLAT, 4.0);

		assertSingle(15, 846.0, StatChannel.SHIELD_FLAT, 40.0);
		assertSingle(22, 1410.0, StatChannel.MAX_HEALTH_FLAT, 20.0);
		assertSingle(35, 1410.0, StatChannel.STAMINA_MAX_FLAT, 100.0);
	}

	@Test
	void signedWindowsAreNotNegatedASecondTime() {
		assertSingle(1, -0.04, StatChannel.GUN_DAMAGE_PERCENT, -0.04);
		assertSingle(4, -0.04, StatChannel.GUN_SPREAD_PERCENT, -0.04);
		assertSingle(4, 0.02, StatChannel.GUN_SPREAD_PERCENT, 0.02);
		assertSingle(7, -0.04, StatChannel.RECOIL_PERCENT, -0.04);
		assertSingle(33, -0.06, StatChannel.NOISE_PERCENT, -0.06);
		assertSingle(39, -0.06, StatChannel.STAMINA_COST_PERCENT, -0.06);
		assertSingle(42, -0.06, StatChannel.PAIN_DECAY_DELAY_PERCENT, -0.06);
		assertSingle(44, -0.06, StatChannel.SKILL_COOLDOWN_PERCENT, -0.06);
		assertSingle(45, -0.06, StatChannel.ULT_COOLDOWN_PERCENT, -0.06);

		assertSingle(5, 0.04, StatChannel.RELOAD_TIME_PERCENT, -0.04);
		assertSingle(5, -0.04, StatChannel.RELOAD_TIME_PERCENT, 0.04);
	}

	@Test
	void all55DecodedChannelsAreAcceptedAndOnlyMappedOnesProduceOutput() {
		for (int channel = 1; channel <= 55; channel++) {
			Map<StatChannel, Double> got = one(channel, 0.25);
			if (MAPPED.contains(channel)) {
				assertFalse(got.isEmpty(), "channel " + channel + " must map");
			} else {
				assertTrue(got.isEmpty(), "channel " + channel + " must stay unmapped");
			}
		}
	}

	@Test
	void unmappedRawChannelsRemainInTheInputAndAreNotInTheResult() {
		Map<Integer, Double> unmapped = new HashMap<>();
		for (int channel = 1; channel <= 55; channel++) {
			if (!MAPPED.contains(channel)) {
				unmapped.put(channel, 0.25);
			}
		}
		assertEquals(31, unmapped.size());
		assertTrue(GearChannels.mapped(unmapped).isEmpty());
	}

	@Test
	void inputIsNotMutatedAndResultIsUnmodifiable() {
		Map<Integer, Double> raw = new LinkedHashMap<>();
		raw.put(1, 0.04);
		raw.put(2, 0.08);
		raw.put(4, -0.04);
		Map<Integer, Double> before = Map.copyOf(raw);

		Map<StatChannel, Double> result = GearChannels.mapped(raw);

		assertEquals(before, raw);
		assertEquals(0.04, result.get(StatChannel.GUN_DAMAGE_PERCENT), EPS);
		assertEquals(-0.04, result.get(StatChannel.GUN_SPREAD_PERCENT), EPS);
		assertFalse(result.containsKey(StatChannel.ATTACK_SPEED_PERCENT));
		assertThrows(UnsupportedOperationException.class,
				() -> result.put(StatChannel.MOVEMENT_SPEED_PERCENT, 0.0));
	}

	@Test
	void emptyAndZeroInputsAreHandled() {
		assertTrue(GearChannels.mapped(Map.of()).isEmpty());
		assertEquals(Map.of(StatChannel.GUN_DAMAGE_PERCENT, 0.0), one(1, 0.0));
	}

	@Test
	void invalidChannelsAndNonFiniteValuesAreRejected() {
		assertThrows(NullPointerException.class, () -> GearChannels.mapped(null));
		assertThrows(IllegalArgumentException.class, () -> one(0, 0.1));
		assertThrows(IllegalArgumentException.class, () -> one(56, 0.1));

		Map<Integer, Double> nullKey = new HashMap<>();
		nullKey.put(null, 0.1);
		assertThrows(IllegalArgumentException.class, () -> GearChannels.mapped(nullKey));

		Map<Integer, Double> nullValue = new HashMap<>();
		nullValue.put(1, null);
		assertThrows(IllegalArgumentException.class, () -> GearChannels.mapped(nullValue));

		assertThrows(IllegalArgumentException.class, () -> one(1, Double.NaN));
		assertThrows(IllegalArgumentException.class, () -> one(2, Double.POSITIVE_INFINITY));
		assertThrows(IllegalArgumentException.class, () -> one(2, Double.NEGATIVE_INFINITY));
	}
}
