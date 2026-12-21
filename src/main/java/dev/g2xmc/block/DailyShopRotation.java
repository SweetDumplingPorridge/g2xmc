// src/main/java/dev/g2xmc/block/DailyShopRotation.java
package dev.g2xmc.block;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Deterministic daily shop rotation, slot layout and day-bound purchase guard.
 *
 * <p>Pure Java so unit tests can verify the calendar, refresh, distinct food
 * picks and stale-day rejection without a Minecraft world. The original tables
 * define the 3 daily food slots and 15x-level stock size; using the Overworld
 * clock day as the refresh boundary is the owner-authorized MC adaptation.
 */
public final class DailyShopRotation {
	public static final long TICKS_PER_DAY = 24000L;
	public static final int SLOTS_PER_LEVEL = 15;
	public static final int FOOD_SLOTS = 3;
	private static final long GOLDEN = 0x9E3779B97F4A7C15L;
	private static final long FOOD_SALT = 0xD1B54A32D192ED03L;
	private static final int MAX_LEVEL_FOR_MULTIPLY = 1_000_000;

	private DailyShopRotation() {
	}

	/** Overworld clock day; negative clock times floor like the vanilla clock. */
	public static long day(long gameTime) {
		return Math.floorDiv(gameTime, TICKS_PER_DAY);
	}

	/** Stock slots = per-level slots times level, with level floored at 1. */
	public static int stockSlots(int perLevel, int level) {
		if (perLevel < 1 || perLevel > 256) {
			throw new IllegalArgumentException("slots per level must be in [1, 256]");
		}
		int safeLevel = Math.max(1, Math.min(level, MAX_LEVEL_FOR_MULTIPLY));
		long slots = (long) perLevel * safeLevel;
		return (int) Math.min(slots, Integer.MAX_VALUE - 32L);
	}

	/** Total menu entries: stock + daily food + one sell slot at the end. */
	public static int slotCount(int stockSlots, int foodSlots) {
		if (stockSlots < 0 || foodSlots < 0) {
			throw new IllegalArgumentException("slot counts must be >= 0");
		}
		long total = (long) stockSlots + foodSlots + 1L;
		if (total > Integer.MAX_VALUE) {
			throw new IllegalArgumentException("shop slot count overflow");
		}
		return (int) total;
	}

	public static int foodSlot(int stockSlots, int ordinal) {
		if (stockSlots < 1 || ordinal < 0) {
			throw new IllegalArgumentException("invalid food slot request");
		}
		return stockSlots + ordinal;
	}

	public static int sellSlot(int stockSlots, int foodSlots) {
		if (stockSlots < 1 || foodSlots < 0) {
			throw new IllegalArgumentException("invalid sell slot request");
		}
		return stockSlots + foodSlots;
	}

	/** Per-player, per-day seed; the same player sees one stable offer set per day. */
	public static long seed(UUID player, long day) {
		Objects.requireNonNull(player, "player");
		return mix64(day) ^ mix64(player.getMostSignificantBits())
				^ Long.rotateLeft(mix64(player.getLeastSignificantBits()), 32);
	}

	/** Separate salt so daily food is not correlated with the ordinary stock draw. */
	public static long foodSeed(long stockSeed) {
		return mix64(stockSeed ^ FOOD_SALT);
	}

	/** Stable slot index without replacement across earlier slots. */
	public static int dailyIndex(long seed, int slot, int poolSize) {
		if (poolSize < 1) {
			throw new IllegalArgumentException("poolSize must be >= 1");
		}
		if (slot < 0 || slot >= poolSize) {
			throw new IllegalArgumentException("slot must be in [0, poolSize)");
		}
		int[] used = new int[slot + 1];
		for (int position = 0; position <= slot; position++) {
			long mixed = mix64(seed + GOLDEN * (position + 1L));
			int candidate = Math.floorMod(mixed, poolSize);
			while (alreadyUsed(used, position, candidate)) {
				candidate = (candidate + 1) % poolSize;
			}
			used[position] = candidate;
		}
		return used[slot];
	}

	public static int[] distinctIndices(long seed, int count, int poolSize) {
		if (count < 0 || poolSize < 1 || count > poolSize) {
			throw new IllegalArgumentException("count must be in [0, poolSize]");
		}
		int[] result = new int[count];
		for (int index = 0; index < count; index++) {
			result[index] = dailyIndex(seed, index, poolSize);
		}
		return result;
	}

	private static boolean alreadyUsed(int[] used, int length, int candidate) {
		for (int index = 0; index < length; index++) {
			if (used[index] == candidate) {
				return true;
			}
		}
		return false;
	}

	public static long mix64(long value) {
		long z = value + GOLDEN;
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	/**
	 * Remembers the day whose offers were actually displayed. A purchase is only
	 * accepted while the current day matches that displayed day; a stale click
	 * stays rejected until a new label/render records the new day.
	 */
	public static final class DayGuard {
		private final Map<UUID, Long> shownDays = new HashMap<>();

		public synchronized void record(UUID player, long day) {
			shownDays.put(Objects.requireNonNull(player, "player"), day);
		}

		public synchronized boolean isCurrent(UUID player, long day) {
			Objects.requireNonNull(player, "player");
			Long shown = shownDays.get(player);
			if (shown == null) {
				return true;
			}
			return shown.longValue() == day;
		}

		public synchronized void clear(UUID player) {
			shownDays.remove(Objects.requireNonNull(player, "player"));
		}

		public synchronized void clearAll() {
			shownDays.clear();
		}

		public synchronized int trackedPlayers() {
			return shownDays.size();
		}
	}
}
