package dev.g2xmc.loot;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

/**
 * Player-scoped consecutive-miss counters for caller-owned pity rules (D126).
 *
 * <p>This slice implements only the counter storage and persistence. The caller
 * (or a future config/table rule) owns the threshold and decides what counts as
 * a hit. There is no production drop-table wiring, no default threshold and no
 * global counter: each player's counts live in their own persistent attachment
 * and survive restarts. Hitting the tracked table clears that table's counter;
 * misses on another table do not touch it.
 *
 * <p>D134: the #118 owner ruling confirms the original game has no
 * consecutive-miss pity on equipment or enemy drops. This attachment is an
 * unattached prototype, not a formal original rule, and must not be wired into
 * production loot sources without original evidence.
 */
public final class LootPity {
	/** Upper bound on tracked tables per player, keeping the attachment bounded. */
	public static final int MAX_TABLES = 64;
	private static final Codec<Integer> COUNT_CODEC = Codec.INT.comapFlatMap(
			value -> value >= 1 && value <= Integer.MAX_VALUE
					? DataResult.success(value)
					: DataResult.error(() -> "pity counter must be >= 1, was " + value),
			value -> value);
	public static final Codec<LootPity> CODEC = Codec.unboundedMap(Codec.STRING, COUNT_CODEC)
			.comapFlatMap(LootPity::fromMap, LootPity::asMap);

	private final LinkedHashMap<String, Integer> misses = new LinkedHashMap<>();

	public LootPity() {
	}

	private static DataResult<LootPity> fromMap(Map<String, Integer> map) {
		if (map == null) {
			return DataResult.error(() -> "pity map must not be null");
		}
		if (map.size() > MAX_TABLES) {
			return DataResult.error(() -> "pity map has too many tables: " + map.size());
		}
		LootPity pity = new LootPity();
		for (Map.Entry<String, Integer> entry : map.entrySet()) {
			String id = entry.getKey();
			Integer count = entry.getValue();
			if (id == null || id.isBlank()) {
				return DataResult.error(() -> "pity table id must not be blank");
			}
			if (count == null || count < 1) {
				return DataResult.error(() -> "pity counter must be >= 1, was " + count);
			}
			pity.misses.put(id, count);
		}
		return DataResult.success(pity);
	}

	private Map<String, Integer> asMap() {
		return Map.copyOf(misses);
	}

	private static String requireId(String tableId) {
		if (tableId == null || tableId.isBlank()) {
			throw new IllegalArgumentException("pity table id must not be blank");
		}
		return tableId;
	}

	public int misses(String tableId) {
		return misses.getOrDefault(requireId(tableId), 0);
	}

	/** Increments the consecutive-miss count for {@code tableId}, saturating at Integer.MAX_VALUE. */
	public int recordMiss(String tableId) {
		String id = requireId(tableId);
		Integer old = misses.get(id);
		if (old == null && misses.size() >= MAX_TABLES) {
			throw new IllegalStateException("too many tracked pity tables (max " + MAX_TABLES + ")");
		}
		int next = old == null ? 1 : old == Integer.MAX_VALUE ? old : old + 1;
		misses.put(id, next);
		return next;
	}

	/** Marks a hit on {@code tableId}, clearing its counter; returns true if a counter was present. */
	public boolean recordHit(String tableId) {
		return misses.remove(requireId(tableId)) != null;
	}

	/** Clears and returns the previous counter for {@code tableId}, or zero when absent. */
	public int reset(String tableId) {
		Integer old = misses.remove(requireId(tableId));
		return old == null ? 0 : old;
	}

	public boolean guaranteeDue(String tableId, int threshold) {
		return guaranteeDue(misses(tableId), threshold);
	}

	/** Pure threshold check; the caller owns the threshold and guarantee policy. */
	public static boolean guaranteeDue(int misses, int threshold) {
		if (misses < 0) {
			throw new IllegalArgumentException("misses must be >= 0, was " + misses);
		}
		if (threshold < 1) {
			throw new IllegalArgumentException("pity threshold must be >= 1, was " + threshold);
		}
		return misses >= threshold;
	}

	public Set<String> tableIds() {
		return Set.copyOf(misses.keySet());
	}
}
