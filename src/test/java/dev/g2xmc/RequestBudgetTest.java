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
 * thread hop and a response. These tests pin the budget's actual contract, and
 * the ones the security review asked for specifically: a held-fire stream must
 * not be throttled, and it must not starve the control actions.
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
		assertTrue(RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.CONTROL),
				"spamming a skill must not lock out combat control actions");
	}

	/**
	 * The review's main concern: an automatic weapon sends one intent per client
	 * tick (20/s), so anything below that silently eats shots.
	 */
	@Test
	void aHeldFireStreamIsNotThrottled() {
		RequestBudget.clearAll();
		long t = 1000L;
		int sent = 40;   // two seconds of held fire at one per tick
		int allowed = 0;
		for (int tick = 0; tick < sent; tick++) {
			if (RequestBudget.tryConsume(PLAYER, t + tick, RequestBudget.Channel.FIRE)) {
				allowed++;
			}
		}
		// One window covers 20 ticks and allows 24, so two windows allow 48: every
		// one of the 40 intents must get through.
		assertEquals(sent, allowed,
				"held fire at 20/s must never be throttled, only " + allowed + " of " + sent
						+ " got through");
	}

	/**
	 * The other half of the review's concern: fire and control share the same
	 * packet, so a long burst must not consume the control budget.
	 */
	@Test
	void aHeldFireStreamDoesNotStarveControl() {
		RequestBudget.clearAll();
		long t = 1000L;
		for (int tick = 0; tick < 200; tick++) {
			RequestBudget.tryConsume(PLAYER, t + tick, RequestBudget.Channel.FIRE);
		}
		// Reload / aim / swap must still answer after a sustained burst.
		assertTrue(RequestBudget.tryConsume(PLAYER, t + 200, RequestBudget.Channel.CONTROL),
				"a sustained fire stream must not consume the control budget");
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
	void fireAllowsMoreThanAClickAction() {
		RequestBudget.clearAll();
		long t = 1000L;
		int fire = 0;
		int talent = 0;
		for (int i = 0; i < 100; i++) {
			if (RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.FIRE)) {
				fire++;
			}
			if (RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.TALENT)) {
				talent++;
			}
		}
		assertTrue(fire > talent, "fire must have the larger window (" + fire + " vs " + talent + ")");
		assertEquals(24, fire);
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
		RequestBudget.clearAll();
		for (int i = 0; i < 100; i++) {
			RequestBudget.tryConsume(PLAYER, 5000L, RequestBudget.Channel.SKILL);
		}
		assertFalse(RequestBudget.tryConsume(PLAYER, 5000L, RequestBudget.Channel.SKILL));
		assertTrue(RequestBudget.tryConsume(PLAYER, 10L, RequestBudget.Channel.SKILL),
				"a backwards clock jump must reset the window, not lock the player out");
	}

	/**
	 * The attachment channel (S4-4b-1): four requests per window, and its own
	 * bucket — fiddling with a gun must not eat the reload/aim budget, and vice
	 * versa. A human mounts a part a few times a minute, so a smaller window than
	 * CONTROL is deliberate.
	 */
	@Test
	void theAttachmentChannelHasItsOwnSmallWindow() {
		RequestBudget.clearAll();
		long t = 1000L;
		int allowed = 0;
		for (int i = 0; i < 100; i++) {
			if (RequestBudget.tryConsume(PLAYER, t, RequestBudget.Channel.ATTACHMENT)) {
				allowed++;
			}
		}
		assertEquals(4, allowed, "the attachment channel must allow 4 requests per window");

		assertTrue(RequestBudget.tryConsume(PLAYER, t + RequestBudget.WINDOW_TICKS,
						RequestBudget.Channel.CONTROL),
				"an exhausted attachment budget must not consume the control budget");
		assertTrue(RequestBudget.tryConsume(PLAYER, t + RequestBudget.WINDOW_TICKS,
						RequestBudget.Channel.ATTACHMENT),
				"a new window must restore the attachment budget");
	}

	@Test void shoulderBlendDoesNotDropAimOrHeldFire() {
		var id = java.util.UUID.randomUUID();
		var shoulder = new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.SHOULDER, 0, 127);
		for (int tick = 0; tick < 60; tick++) {
			assertTrue(RequestBudget.tryConsume(id, tick, shoulder.channel()));
			assertTrue(RequestBudget.tryConsume(id, tick, RequestBudget.Channel.FIRE));
			if (tick % 5 == 4) assertTrue(RequestBudget.tryConsume(id,tick,RequestBudget.Channel.CONTROL));
		}
	}

	@Test void holdingMeleeDoesNotBlockWeaponSwitches() {
		var id = java.util.UUID.randomUUID();
		var melee = new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.MELEE, 0);
		for (int tick = 0; tick < 40; tick++) {
			assertTrue(RequestBudget.tryConsume(id, tick, melee.channel()));
			if (tick % 5 == 4) assertTrue(RequestBudget.tryConsume(id, tick, RequestBudget.Channel.CONTROL));
		}
	}
}
