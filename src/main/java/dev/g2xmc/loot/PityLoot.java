package dev.g2xmc.loot;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

import net.minecraft.world.item.ItemStack;

/**
 * Caller-owned pity orchestration over {@link SeededLootTable} and
 * {@link LootPity} (D132).
 *
 * <p>This is the pure link between the fixed-seed table slice (D119) and the
 * persistent consecutive-miss counters (D126). The caller supplies the table
 * id, the threshold, the guaranteed table and the predicate that decides what
 * counts as a hit; no threshold, guaranteed item, quality rule or production
 * drop table is chosen here. When the stored misses have reached the threshold,
 * the next call rolls the guaranteed table once and clears that table's
 * counter; otherwise it rolls the normal table and records a hit or a miss.
 *
 * <p>D134: this is an unattached prototype and not a formal original rule; the
 * #118 owner ruling confirms the original game has no equipment-drop pity.
 */
public final class PityLoot {
	/** Caller-owned rule: tracked table id, miss threshold and guaranteed table. */
	public record Rule(String tableId, int threshold, SeededLootTable.Table guaranteed) {
		public Rule {
			Objects.requireNonNull(tableId, "tableId");
			if (tableId.isBlank()) {
				throw new IllegalArgumentException("pity table id must not be blank");
			}
			if (threshold < 1) {
				throw new IllegalArgumentException("pity threshold must be >= 1, was " + threshold);
			}
			Objects.requireNonNull(guaranteed, "guaranteed");
		}
	}

	/** One roll outcome; {@code missesAfter} is zero after a hit or guarantee. */
	public record Result(List<ItemStack> stacks, boolean guaranteed, int missesAfter) {
		public Result {
			stacks = List.copyOf(Objects.requireNonNull(stacks, "stacks"));
			if (missesAfter < 0) {
				throw new IllegalArgumentException("missesAfter must be >= 0, was " + missesAfter);
			}
		}
	}

	private PityLoot() {
	}

	/**
	 * Rolls {@code normal} unless the caller's threshold is already due, in which
	 * case the guaranteed table is rolled once instead. {@code hitTest} inspects
	 * only normal-table stacks; a guaranteed roll always resets the counter.
	 */
	public static Result roll(SeededLootTable.Table normal, long seed, int rolls, LootPity pity,
			Rule rule, Predicate<List<ItemStack>> hitTest) {
		Objects.requireNonNull(normal, "normal");
		if (rolls < 0) {
			throw new IllegalArgumentException("rolls must be >= 0, was " + rolls);
		}
		Objects.requireNonNull(pity, "pity");
		Objects.requireNonNull(rule, "rule");
		Objects.requireNonNull(hitTest, "hitTest");
		if (pity.guaranteeDue(rule.tableId(), rule.threshold())) {
			List<ItemStack> stacks = SeededLootTable.roll(rule.guaranteed(), seed, 1);
			pity.recordHit(rule.tableId());
			return new Result(stacks, true, 0);
		}
		List<ItemStack> stacks = SeededLootTable.roll(normal, seed, rolls);
		if (hitTest.test(stacks)) {
			pity.recordHit(rule.tableId());
			return new Result(stacks, false, 0);
		}
		int misses = pity.recordMiss(rule.tableId());
		return new Result(stacks, false, misses);
	}
}
