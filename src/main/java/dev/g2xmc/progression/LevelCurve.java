package dev.g2xmc.progression;

import dev.g2xmc.player.CharacterState;

/**
 * Level curve of the original game (1..100). The exact table values are
 * {@code 400 .. 12018}; this slice reproduces the documented growth ratio
 * (x1.10 per level) so the shape matches while keeping the slice data-light.
 */
public final class LevelCurve {
	public static final int MIN_LEVEL = 1;
	public static final int MAX_LEVEL = 100;
	public static final int ASCENSION_MAX = 1000;

	private LevelCurve() {
	}

	public static double expToNext(int level) {
		if (level >= MAX_LEVEL) {
			return Double.MAX_VALUE;
		}
		return Math.floor(400.0 * Math.pow(1.1, level - 1));
	}

	/** Grants exp and returns how many levels were gained. */
	public static int addExp(CharacterState state, double amount) {
		if (!Double.isFinite(amount) || amount <= 0) {
			return 0;
		}
		state.exp += amount;
		int gained = 0;
		while (state.level < MAX_LEVEL && state.exp >= expToNext(state.level)) {
			state.exp -= expToNext(state.level);
			state.level++;
			state.skillPoints++;
			if (state.level % 5 == 0) {
				state.statePoints += 2;
			}
			gained++;
		}
		return gained;
	}

	public static int statsAt(int level) {
		return 2 + 2 * (Math.clamp(level, MIN_LEVEL, MAX_LEVEL) / 5);
	}

	public static int talentsAt(int level) {
		return 2 + Math.clamp(level, MIN_LEVEL, MAX_LEVEL) - 1;
	}

	/** Continue the existing experience curve beyond level 100 without awarding more points. */
	public static double ascensionCost(int rank) {
		return Math.floor(400.0 * Math.pow(1.1, MAX_LEVEL - 1 + Math.clamp(rank, 0, ASCENSION_MAX)));
	}

	public static int ascend(CharacterState state, int rank) {
		if (state.level != MAX_LEVEL || !Double.isFinite(state.exp)) return 0;
		int gained = 0;
		while (rank + gained < ASCENSION_MAX) {
			double cost = ascensionCost(rank + gained);
			if (state.exp < cost) break;
			state.exp -= cost;
			gained++;
		}
		return gained;
	}
}
