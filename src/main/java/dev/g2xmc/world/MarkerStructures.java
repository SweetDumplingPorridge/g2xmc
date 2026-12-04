package dev.g2xmc.world;

import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.registry.G2Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.level.ServerLevel;

/**
 * Builds a marker site directly in the world. Used by {@code /g2 marker} and the
 * dev demo; natural generation now goes through {@link dev.g2xmc.world.structure.MarkerStructure}.
 */
public final class MarkerStructures {
	private MarkerStructures() {
	}

	/** Builds the marker platform, spawners, guards and a supply chest. */
	public static void build(ServerLevel level, BlockPos center, RandomSource random) {
		BlockPos base = center.below();

		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				level.setBlockAndUpdate(base.offset(dx, 0, dz), G2Blocks.MARKER_BASE.defaultBlockState());
				for (int dy = 0; dy <= 4; dy++) {
					BlockPos air = base.offset(dx, dy + 1, dz);
					if (!level.getBlockState(air).isAir()) {
						level.setBlockAndUpdate(air, Blocks.AIR.defaultBlockState());
					}
				}
			}
		}

		for (int dy = 0; dy < 3; dy++) {
			level.setBlockAndUpdate(base.above(dy + 1), G2Blocks.MARKER.defaultBlockState());
		}

		// Two spawners that only produce necromorphs.
		BlockPos[] spawnerPositions = { base.offset(-2, 1, 2), base.offset(2, 1, 2) };
		for (BlockPos pos : spawnerPositions) {
			level.setBlockAndUpdate(pos, Blocks.SPAWNER.defaultBlockState());
			if (level.getBlockEntity(pos) instanceof SpawnerBlockEntity spawner) {
				spawner.setEntityId(G2Entities.NECROMORPH, random);
			}
		}

		// Guards.
		NecromorphSpawner.spawn(level, base.offset(-2, 1, -2), Variant.BRUTE, true, false);
		NecromorphSpawner.spawn(level, base.offset(2, 1, -2), Variant.RANGED, true, false);

		// Supply chest.
		BlockPos chestPos = base.offset(0, 1, 3);
		level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
		if (level.getBlockEntity(chestPos) instanceof Container chest) {
			chest.setItem(0, new ItemStack(dev.g2xmc.registry.G2Items.AMMO_SCRAP, 6 + random.nextInt(10)));
			chest.setItem(1, new ItemStack(dev.g2xmc.registry.G2Items.TECH_DATA, 1));
			chest.setItem(2, new ItemStack(Items.BREAD, 2 + random.nextInt(4)));
		}
	}

	private static long mix(long seed, int x, int z) {
		long h = seed * 0x9E3779B97F4A7C15L;
		h ^= x * 0xBF58476D1CE4E5B9L;
		h ^= z * 0x94D049BB133111EBL;
		h ^= h >>> 31;
		h *= 0xD6E8FEB86659FD93L;
		h ^= h >>> 32;
		return h;
	}
}
