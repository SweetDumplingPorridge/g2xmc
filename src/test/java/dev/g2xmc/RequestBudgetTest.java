package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.g2xmc.net.RequestBudget;

/**
 * The application-level request quota (security audit SEC-03).
 *
 * <p>Cooldowns are not a quota: a refused request still costs a decode, a server
 * thread hop and a response. These tests pin the budget's actual contract — a
 * burst is cut off, a new window restores it, and channels do not starve each
 * other.
 */
class RequestBudgetTest {
	private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-0000000000aa");

	@Test
	void aBurstIsCutOffWithinOneWindow() {
		RequestBudget.clearAll();
		long t = 1000L;
		int allowed = 0;
		for (int i = 0; i < 100; i++) {
			if (RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.DODGE)) {
				allowed++;
			}
		}
		assertEquals(4, allowed, "the dodge channel must allow its per-window quota and no more");
	}

	@Test
	void aNewWindowRestoresTheBudget() {
		RequestBudget.clearAll();
		long t = 1000L;
		assertTrue(RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.SKILL));
		for (int i = 0; i < 10; i++) {
			RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.SKILL);
		}
		assertFalse(RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.SKILL),
				"the budget must be exhausted inside the window");
		// One full window later the bucket refills.
		assertTrue(RequestBudget.tryConsume(PLAYER, t + RequestBudget.WINDOW_TICKS,
						RequestBudget.Channel.SKILL),
				"a new window must restore the quota");
	}

	@Test
	void channelsDoNotStarveEachOther() {
		RequestBudget.clearAll();
		long t = 1000L;
		for (int i = 0; i < 100; i++) {
			RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.SKILL);
		}
		assertFalse(RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.SKILL));
		// Draining SKILL must not touch COMBAT.
		assertTrue(RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.COMBAT),
				"spamming a skill must not lock out combat actions");
	}

	@Test
	void playersHaveSeparateBudgets() {
		RequestBudget.clearAll();
		UUID other = UUID.fromString("00000000-0000-0000-0000-0000000000bb");
		long t = 1000L;
		for (int i = 0; i < 100; i++) {
			RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.TALENT);
		}
		assertFalse(RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.TALENT));
		assertTrue(RequestBudget.tryConsume(other, t, RequestBudget.Channel.TALENT),
				"one player's flood must not affect another's budget");
	}

	@Test
	void combatAllowsMoreThanAClickAction() {
		// Held fire legitimately sends one action per shot; a single click does not.
		RequestBudget.clearAll();
		long t = 1000L;
		int combat = 0;
		int talent = 0;
		for (int i = 0; i < 100; i++) {
			if (RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.COMBAT)) {
				combat++;
			}
			if (RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.TALENT)) {
				talent++;
			}
		}
		assertTrue(combat > talent, "combat must have the larger window (" + combat + " vs " + talent + ")");
		assertEquals(12, combat);
	}

	@Test
	void clearForgetsTheBudget() {
		RequestBudget.clearAll();
		long t = 1000L;
		for (int i = 0; i < 100; i++) {
			RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.DODGE);
		}
		assertFalse(RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.DODGE));
		RequestBudget.clear(PLAYER);
		assertTrue(RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.DODGE),
				"a cleared player must start fresh (disconnect path)");
	}

	@Test
	void aClockThatWentBackwardsDoesNotLockThePlayerOut() {
		// A new world can hand back a smaller game time; the bucket must refill
		// rather than treating the player as permanently over quota.
		RequestBudget.clearAll();
		for (int i = 0; i < 100; i++) {
			RequestBudget.tryConsume(PLAYER, 5000L, RequestBudget.Channel.SKILL);
		}
		assertFalse(RequestBudget.tryConsume(PLAYER, 5000L, RequestBudget.Channel.SKILL));
		assertTrue(RequestBudget.tryConsume(PLAYER, 10L, RequestBudget.Channel.SKILL),
				"a backwards clock jump must reset the window, not lock the player out");
	}
}
