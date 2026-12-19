package dev.g2xmc.loot;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import dev.g2xmc.data.FormalQualityWeights;
import dev.g2xmc.equipment.EquipmentQuality;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Prototype quality-tagged seeded loot roll (D141).
 *
 * <p>Combines the fixed-seed item roll (D119) with the decoded six-tier quality
 * weights (D138): the same table, seed and roll count produce the same items,
 * counts and qualities, and each returned stack carries its chosen quality
 * component. A separate deterministic seed stream derived from the same seed
 * chooses the qualities. This is not wired into production drops, pity,
 * small/normal/big cohorts, level gates or item generation.
 */
public final class QualityLootRoll {
	private static final long QUALITY_SEED_SALT = 0x9E3779B97F4A7C15L;

	public record Rolled(ItemStack stack, EquipmentQuality quality) {
		public Rolled {
			Objects.requireNonNull(stack, "stack");
			Objects.requireNonNull(quality, "quality");
			if (stack.isEmpty()) {
				throw new IllegalArgumentException("rolled stack must not be empty");
			}
			stack = stack.copy();
		}
	}

	private QualityLootRoll() {
	}

	public static List<Rolled> roll(SeededLootTable.Table table, long seed, int rolls,
			FormalQualityWeights qualities) {
		Objects.requireNonNull(table, "table");
		Objects.requireNonNull(qualities, "qualities");
		if (rolls < 0) {
			throw new IllegalArgumentException("rolls must be >= 0, was " + rolls);
		}
		List<ItemStack> stacks = SeededLootTable.roll(table, seed, rolls);
		if (stacks.isEmpty()) {
			return List.of();
		}
		RandomSource qualitySeeds = RandomSource.create(seed ^ QUALITY_SEED_SALT);
		List<Rolled> out = new ArrayList<>(stacks.size());
		for (ItemStack stack : stacks) {
			EquipmentQuality quality = qualities.roll(qualitySeeds.nextLong());
			quality.setOn(stack);
			out.add(new Rolled(stack, quality));
		}
		return List.copyOf(out);
	}
}
