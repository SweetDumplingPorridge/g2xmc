// src/test/java/dev/g2xmc/block/DailyShopRotationTest.java
package dev.g2xmc.block;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class DailyShopRotationTest {
	private static final UUID PLAYER =
			UUID.fromString("00000000-0000-0000-0000-000000000001");

	@Test
	void dayFlipsAt24000Ticks() {
		assertEquals(0L, DailyShopRotation.day(23999L));
		assertEquals(1L, DailyShopRotation.day(24000L));
		assertEquals(-1L, DailyShopRotation.day(-1L));
	}

	@Test
	void stockSlotsScaleFifteenPerLevelWithLevelFloorOne() {
		assertEquals(15, DailyShopRotation.stockSlots(15, 1));
		assertEquals(15, DailyShopRotation.stockSlots(15, 0));
		assertEquals(105, DailyShopRotation.stockSlots(15, 7));
		assertThrows(IllegalArgumentException.class,
				() -> DailyShopRotation.stockSlots(0, 1));
		assertThrows(IllegalArgumentException.class,
				() -> DailyShopRotation.stockSlots(257, 1));
	}

	@Test
	void layoutKeepsFoodSlotsBeforeTheLastSellSlot() {
		assertEquals(19, DailyShopRotation.slotCount(15, 3));
		assertEquals(15, DailyShopRotation.foodSlot(15, 0));
		assertEquals(16, DailyShopRotation.foodSlot(15, 1));
		assertEquals(17, DailyShopRotation.foodSlot(15, 2));
		assertEquals(18, DailyShopRotation.sellSlot(15, 3));
		assertEquals(2, DailyShopRotation.slotCount(1, 0));
		assertEquals(1, DailyShopRotation.sellSlot(1, 0));
		assertThrows(IllegalArgumentException.class,
				() -> DailyShopRotation.slotCount(-1, 3));
	}

	@Test
	void threeFoodPicksAreDistinctDeterministicAndRefreshAcrossDays() {
		Set<String> observedDays = new HashSet<>();
		for (long day = 0; day < 16; day++) {
			long seed = DailyShopRotation.seed(PLAYER, day);
			int[] first = DailyShopRotation.distinctIndices(seed, 3, 11);
			int[] second = DailyShopRotation.distinctIndices(seed, 3, 11);
			assertArrayEquals(first, second, "same player/day must be stable");
			assertEquals(3, first.length);
			assertEquals(3L, Arrays.stream(first).distinct().count(),
					"three food slots must not duplicate an index");
			for (int index = 0; index < 3; index++) {
				assertEquals(first[index],
						DailyShopRotation.dailyIndex(seed, index, 11));
				assertTrue(first[index] >= 0 && first[index] < 11);
			}
			observedDays.add(Arrays.toString(first));
		}
		assertTrue(observedDays.size() > 1,
				"daily food rotation must change when the day changes");
	}

	@Test
	void distinctFoodSeedIsSeparateFromStockSeed() {
		long seed = DailyShopRotation.seed(PLAYER, 5L);
		assertTrue(DailyShopRotation.foodSeed(seed) != seed,
				"food draw must use its own salted seed");
	}

	@Test
	void dayGuardRejectsStaleClickUntilNewDisplayIsRecorded() {
		DailyShopRotation.DayGuard guard = new DailyShopRotation.DayGuard();
		guard.record(PLAYER, 3L);
		assertTrue(guard.isCurrent(PLAYER, 3L));
		assertFalse(guard.isCurrent(PLAYER, 4L));
		assertFalse(guard.isCurrent(PLAYER, 4L),
				"a retry without a new display must stay rejected");
		guard.record(PLAYER, 4L);
		assertTrue(guard.isCurrent(PLAYER, 4L));
	}

	@Test
	void dayGuardAllowsFirstInteractionWithoutDisplay() {
		DailyShopRotation.DayGuard guard = new DailyShopRotation.DayGuard();
		assertTrue(guard.isCurrent(PLAYER, 9L));
		guard.record(PLAYER, 9L);
		guard.clear(PLAYER);
		assertTrue(guard.isCurrent(PLAYER, 10L));
	}

	@Test
	void invalidPickRequestsAreRejected() {
		assertThrows(IllegalArgumentException.class,
				() -> DailyShopRotation.dailyIndex(0L, 0, 0));
		assertThrows(IllegalArgumentException.class,
				() -> DailyShopRotation.dailyIndex(0L, 3, 3));
		assertThrows(IllegalArgumentException.class,
				() -> DailyShopRotation.distinctIndices(0L, 4, 3));
		assertThrows(IllegalArgumentException.class,
				() -> DailyShopRotation.distinctIndices(0L, -1, 3));
	}
}
