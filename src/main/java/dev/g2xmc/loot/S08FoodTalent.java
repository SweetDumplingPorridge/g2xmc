package dev.g2xmc.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

/**
 * Player-scoped S08 "basic survival training" food-guarantee state (D145).
 *
 * <p>Original-game v1.0.52 evidence (read-only bytecode inspection, #118):
 * each credited enemy kill increments {@code S8_kill_count_cache}; the
 * threshold is {@code clamp(40 - S8_LV * 10, 10, 30)} (LV1=30, LV2=20,
 * LV3=10). Reaching the threshold arms the next enemy death to add one extra
 * food roll and writes {@code 1} as the saved ready sentinel. On login/load,
 * a saved cache equal to {@code 1} sets the runtime enable flag, and the next
 * kill after an armed drop transitions the cache from {@code 1} to {@code 2}
 * (so the following cycle counts up from 2). This class keeps those two
 * pieces of state and that exact transition, including the static-bytecode
 * ambiguity around cache {@code 1}; it does not decide whether the original
 * runtime actually loads at that moment.
 *
 * <p>The legacy single-integer codec retains the original sentinel rule.
 * The six-slot player attachment stores readiness separately on new writes.
 */
public final class S08FoodTalent {
	/** Original GG_save_D CDO default for every S8_kill_count_* IntProperty. */
	public static final int ORIGINAL_SAVED_DEFAULT = 1;
	/** Saved value that means the next death is armed for a guaranteed food drop. */
	public static final int READY_SENTINEL = 1;
	public static final int MIN_THRESHOLD = 10;
	public static final int MAX_THRESHOLD = 30;
	private static final Codec<Integer> CACHE_CODEC = Codec.INT.comapFlatMap(
			value -> value >= 0 ? DataResult.success(value)
					: DataResult.error(() -> "S08 kill count cache must be >= 0, was " + value),
			value -> value);
	public static final Codec<S08FoodTalent> CODEC = CACHE_CODEC.comapFlatMap(
			S08FoodTalent::fromSavedCache, S08FoodTalent::cache);

	private int cache;
	private boolean readyForDrop;

	public S08FoodTalent() {
	}

	private S08FoodTalent(int cache, boolean readyForDrop) {
		this.cache = cache;
		this.readyForDrop = readyForDrop;
	}

	/** Fresh player attachment state matching the original GG_save_D CDO default 1. */
	public static S08FoodTalent originalDefault() {
		return restored(ORIGINAL_SAVED_DEFAULT);
	}

	static S08FoodTalent restored(int cache) {
		if (cache < 0) {
			throw new IllegalArgumentException("S08 kill count cache must be >= 0, was " + cache);
		}
		// Original CC_S_08_load_kill_count: cache == 1 sets S8_is_enable = true.
		return new S08FoodTalent(cache, cache == READY_SENTINEL);
	}

	static S08FoodTalent fromSlot(int cache, boolean ready) {
		if (cache < 0 || (ready && cache != READY_SENTINEL)) {
			throw new IllegalArgumentException("invalid S08 slot");
		}
		return new S08FoodTalent(cache, ready);
	}

	private static DataResult<S08FoodTalent> fromSavedCache(int cache) {
		if (cache < 0) {
			return DataResult.error(() -> "S08 kill count cache must be >= 0, was " + cache);
		}
		return DataResult.success(restored(cache));
	}

	private int cache() {
		return cache;
	}

	/** Saved kill-count cache value; {@link #READY_SENTINEL} also means armed. */
	public int cacheValue() {
		return cache;
	}

	/** Whether the next enemy death should add the extra food roll. */
	public boolean readyForFoodDrop() {
		return readyForDrop;
	}

	/** Original S8_kill_count_state formula: clamp(40 - level * 10, 10, 30). */
	public static int thresholdForLevel(int level) {
		return Math.clamp(40 - level * 10, MIN_THRESHOLD, MAX_THRESHOLD);
	}

	/**
	 * Applies one credited enemy kill while the talent is active.
	 *
	 * <p>Matches the original CC_S_08_kill_count transition: add one to the
	 * cache, arm when the result reaches the level threshold, then save
	 * {@code 1} when armed or the new count otherwise. Returns the resulting
	 * enable flag. An armed kill clears the flag and leaves the cache at 2,
	 * so the following cycle starts counting from 2.
	 */
	public boolean recordEnemyKill(int level) {
		int next = cache == Integer.MAX_VALUE ? Integer.MAX_VALUE : cache + 1;
		boolean armed = next >= thresholdForLevel(level);
		readyForDrop = armed;
		cache = armed ? READY_SENTINEL : next;
		return armed;
	}
}
