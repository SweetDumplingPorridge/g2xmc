package dev.g2xmc.loot;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Fixed-seed loot table slice (D119).
 *
 * <p>The table is caller-supplied and explicitly a test/first-slice fixture;
 * no production drop table or pity rule reads it yet. Rolling is a pure
 * function of (table, seed, rolls): there is no mutable global state and no
 * persisted counter, so the same table and seed produce the same result across
 * a server restart. Returned stacks belong to the caller (for example the
 * killing entity/player); the caller is responsible for persisting or dropping
 * them. Pity counters live separately in {@link LootPity} (D126); they do not
 * change rolling and are not wired into a production drop path.
 */
public final class SeededLootTable {
	public record Entry(Item item, int weight, int minCount, int maxCount) {
		public Entry {
			Objects.requireNonNull(item, "item");
			if (weight < 1) {
				throw new IllegalArgumentException("weight must be >= 1, was " + weight);
			}
			if (minCount < 1 || maxCount < minCount) {
				throw new IllegalArgumentException(
						"count range must be 1 <= min <= max, was " + minCount + ".." + maxCount);
			}
		}
	}

	public record Table(String id, List<Entry> entries) {
		public Table {
			Objects.requireNonNull(id, "id");
			if (id.isBlank()) {
				throw new IllegalArgumentException("table id must not be blank");
			}
			if (entries == null || entries.isEmpty()) {
				throw new IllegalArgumentException("a loot table needs at least one entry");
			}
			entries = List.copyOf(entries);
			long total = 0;
			for (Entry entry : entries) {
				total += entry.weight();
			}
			if (total > Integer.MAX_VALUE) {
				throw new IllegalArgumentException("total weight is too large: " + total);
			}
		}
	}

	private SeededLootTable() {
	}

	/**
	 * Rolls the table {@code rolls} times with a fresh random source seeded by
	 * {@code seed}; each roll picks one entry by weight and then a count inside
	 * that entry's inclusive range.
	 */
	public static List<ItemStack> roll(Table table, long seed, int rolls) {
		Objects.requireNonNull(table, "table");
		if (rolls < 0) {
			throw new IllegalArgumentException("rolls must be >= 0, was " + rolls);
		}
		if (rolls == 0) {
			return List.of();
		}
		int totalWeight = 0;
		for (Entry entry : table.entries()) {
			totalWeight += entry.weight();
		}
		RandomSource random = RandomSource.create(seed);
		List<ItemStack> out = new ArrayList<>(rolls);
		for (int i = 0; i < rolls; i++) {
			int ticket = random.nextInt(totalWeight);
			Entry chosen = null;
			for (Entry entry : table.entries()) {
				ticket -= entry.weight();
				if (ticket < 0) {
					chosen = entry;
					break;
				}
			}
			if (chosen == null) {
				throw new IllegalStateException("weighted loot selection fell through");
			}
			int span = chosen.maxCount() - chosen.minCount() + 1;
			int count = chosen.minCount() + (span == 1 ? 0 : random.nextInt(span));
			out.add(new ItemStack(chosen.item(), count));
		}
		return List.copyOf(out);
	}
}
