package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.g2xmc.combat.FoodTimers;

/** The food-tick timers used by {@code FoodDataMixin} and their shutdown lifetime. */
class FoodTimersTest {

	@AfterEach
	void cleanUp() {
		FoodTimers.clearAll();
	}

	@Test
	void anUntrackedPlayerReadsVanilla() {
		UUID player = UUID.randomUUID();
		assertFalse(FoodTimers.tracked(player), "a fresh player must not be tracked");
		assertEquals(FoodTimers.MODE_VANILLA, FoodTimers.mode(player));
		assertEquals(0, FoodTimers.regen(player));
		assertEquals(0, FoodTimers.starvation(player));
	}

	@Test
	void startingAModeResetsRegenerationAndSeedsStarvation() {
		UUID player = UUID.randomUUID();
		FoodTimers.start(player, 1, 79);
		assertTrue(FoodTimers.tracked(player));
		assertEquals(1, FoodTimers.mode(player));
		assertEquals(0, FoodTimers.regen(player));
		assertEquals(79, FoodTimers.starvation(player));

		FoodTimers.setRegen(player, 99);
		FoodTimers.setStarvation(player, 80);
		FoodTimers.start(player, 2, 0);
		assertEquals(2, FoodTimers.mode(player));
		assertEquals(0, FoodTimers.regen(player), "a state change must drop the old progress");
		assertEquals(0, FoodTimers.starvation(player));
	}

	@Test
	void forgetDropsOnePlayerAndClearAllDropsTheRest() {
		UUID first = UUID.randomUUID();
		UUID second = UUID.randomUUID();
		FoodTimers.start(first, 1, 10);
		FoodTimers.start(second, 2, 20);

		FoodTimers.forget(first);
		assertFalse(FoodTimers.tracked(first));
		assertTrue(FoodTimers.tracked(second));

		assertEquals(1, FoodTimers.clearAll(), "the shutdown reset must report the second player");
		assertFalse(FoodTimers.tracked(second));
		assertEquals(0, FoodTimers.clearAll(), "a second reset has nothing left to drop");
	}
}
