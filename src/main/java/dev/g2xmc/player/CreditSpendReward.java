package dev.g2xmc.player;

import dev.g2xmc.data.EconomyRules;
import net.minecraft.server.level.ServerPlayer;

/**
 * §7.4: cumulative CREDITS spending reaches 2000, grant 500 TECH once.
 *
 * <p>Call {@link #record(ServerPlayer, long)} only after the debit is final and
 * cannot be refunded. The persistent value is the unclaimed spend progress, or
 * {@link #CLAIMED} after the one-time reward has been issued.
 */
public final class CreditSpendReward {
	public static final long THRESHOLD = 2000L;
	public static final long REWARD_TECH = 500L;
	private static final long CLAIMED = -1L;
	private static final long PENDING = -2L;

	private CreditSpendReward() {
	}

	public static long record(ServerPlayer player, long credits) {
		if (player == null) {
			return 0L;
		}
		if (credits <= 0L || current(player) == PENDING) {
			return tryPending(player);
		}
		long state = current(player);
		Step next = step(state, credits);
		if (next.state() == state) {
			return state;
		}
		player.setAttached(Profiles.CREDIT_SPEND_REWARD, next.grant() ? PENDING : next.state());
		return tryPending(player);
	}

	/** Keep an unpaid reward when the entire grant would not fit. */
	public static long tryPending(ServerPlayer player) {
		long state = current(player);
		if (state != PENDING || Profiles.get(player).tech > Long.MAX_VALUE - REWARD_TECH) {
			return state;
		}
		player.setAttached(Profiles.CREDIT_SPEND_REWARD, CLAIMED);
		Economy.add(Profiles.get(player), EconomyRules.Currency.TECH, REWARD_TECH);
		return CLAIMED;
	}

	public static long current(ServerPlayer player) {
		return player.getAttachedOrCreate(Profiles.CREDIT_SPEND_REWARD);
	}

	public static boolean claimed(ServerPlayer player) {
		return current(player) == CLAIMED;
	}

	static Step step(long state, long credits) {
		// Any already-claimed or impossible saved state must never pay again.
		if (state < 0L || state >= THRESHOLD) {
			return new Step(CLAIMED, false);
		}
		if (credits <= 0L) {
			return new Step(state, false);
		}
		if (credits >= THRESHOLD - state) {
			return new Step(CLAIMED, true);
		}
		return new Step(state + credits, false);
	}

	record Step(long state, boolean grant) {
	}
}
