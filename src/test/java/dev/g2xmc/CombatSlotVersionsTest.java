package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.g2xmc.combat.CombatSlotVersions;

/**
 * The monotonic slot counter behind D91.
 *
 * <p>These are the properties {@link dev.g2xmc.combat.CombatEating} relies on: a bump is
 * never undone by writing the old contents back, slots are independent, an untracked
 * player costs nothing, and a version never moves backwards while a window is open.
 * The in-game behaviour (a same-tick write-and-revert cancelling the eat) is covered by
 * {@code SliceGameTest}; this class only pins the arithmetic.
 */
class CombatSlotVersionsTest {
	private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
	private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-0000000000d2");

	@AfterEach
	void reset() {
		CombatSlotVersions.clearAll();
	}

	@Test
	void trackingReturnsTheCurrentVersionAndOpensTheWindow() {
		assertFalse(CombatSlotVersions.tracked(PLAYER), "a player must start untracked");
		assertEquals(0, CombatSlotVersions.track(PLAYER, 4), "a fresh window starts at zero");
		assertTrue(CombatSlotVersions.tracked(PLAYER), "track must open the window");
		assertEquals(0, CombatSlotVersions.version(PLAYER, 4), "track does not bump anything by itself");
	}

	@Test
	void aBumpIsNotUndoneByWritingTheOldContentsBack() {
		// This is the whole point of D91: reverting the item must not revert the history.
		int baseline = CombatSlotVersions.track(PLAYER, 4);
		CombatSlotVersions.bumped(PLAYER, 4);
		CombatSlotVersions.bumped(PLAYER, 4);
		assertEquals(baseline + 2, CombatSlotVersions.version(PLAYER, 4),
				"writing the slot twice must leave two marks, not zero");
	}

	@Test
	void versionsOnlyIncreaseAndNeverReset() {
		CombatSlotVersions.track(PLAYER, 0);
		int previous = CombatSlotVersions.version(PLAYER, 0);
		for (int i = 0; i < 64; i++) {
			CombatSlotVersions.bumped(PLAYER, 0);
			int now = CombatSlotVersions.version(PLAYER, 0);
			assertTrue(now > previous, "version must increase on every bump: " + previous + " -> " + now);
			previous = now;
		}
	}

	@Test
	void aLaterWindowKeepsCountingInsteadOfRestartingAtZero() {
		CombatSlotVersions.track(PLAYER, 2);
		CombatSlotVersions.bumped(PLAYER, 2);
		CombatSlotVersions.bumped(PLAYER, 2);
		// Re-opening a session for the same player must not hand back a lower number,
		// or a session that started before the reopen would look untouched.
		assertEquals(2, CombatSlotVersions.track(PLAYER, 2),
				"track must reuse the live counter, not reset it");
	}

	@Test
	void slotsAreIndependent() {
		CombatSlotVersions.track(PLAYER, 0);
		CombatSlotVersions.bumped(PLAYER, 3);
		assertEquals(0, CombatSlotVersions.version(PLAYER, 0),
				"another slot must not cancel an untouched session");
		assertEquals(1, CombatSlotVersions.version(PLAYER, 3), "the written slot must move");
	}

	@Test
	void playersAreIndependent() {
		CombatSlotVersions.track(PLAYER, 0);
		CombatSlotVersions.bumped(OTHER, 0);
		assertEquals(0, CombatSlotVersions.version(PLAYER, 0),
				"an untracked player's write must not touch a tracked one");
	}

	@Test
	void aWholesaleWriteMarksEverySlot() {
		CombatSlotVersions.track(PLAYER, 7);
		CombatSlotVersions.bumpedAll(PLAYER);
		for (int slot = 0; slot < CombatSlotVersions.SLOTS; slot++) {
			assertEquals(1, CombatSlotVersions.version(PLAYER, slot),
					"drop-all/clear must mark slot " + slot);
		}
	}

	@Test
	void anUntrackedPlayerIsNeverCounted() {
		CombatSlotVersions.bumped(PLAYER, 0);
		CombatSlotVersions.bumpedAll(PLAYER);
		assertEquals(-1, CombatSlotVersions.version(PLAYER, 0),
				"a player without a window must read -1 and stay free of allocation");
		assertFalse(CombatSlotVersions.tracked(PLAYER), "a bump must not open a window");
	}

	@Test
	void outOfRangeSlotsAreIgnored() {
		CombatSlotVersions.track(PLAYER, 0);
		CombatSlotVersions.bumped(PLAYER, -1);
		CombatSlotVersions.bumped(PLAYER, CombatSlotVersions.SLOTS);
		assertEquals(-1, CombatSlotVersions.version(PLAYER, -1), "negative slot must read -1");
		assertEquals(-1, CombatSlotVersions.version(PLAYER, CombatSlotVersions.SLOTS),
				"slot at/over the size must read -1");
	}

	@Test
	void forgetDropsTheWindowSoNothingCountsForADepartedPlayer() {
		CombatSlotVersions.track(PLAYER, 0);
		CombatSlotVersions.bumped(PLAYER, 0);
		CombatSlotVersions.forget(PLAYER);
		assertFalse(CombatSlotVersions.tracked(PLAYER), "forget must close the window");
		assertEquals(-1, CombatSlotVersions.version(PLAYER, 0), "a forgotten player reads -1");
	}

	@Test
	void theTrackedRangeMatchesTheEatRange() {
		assertEquals(dev.g2xmc.combat.CombatEating.MAX_SLOT + 1, CombatSlotVersions.SLOTS,
				"the counter must cover exactly the slots an eat may read");
	}
}
