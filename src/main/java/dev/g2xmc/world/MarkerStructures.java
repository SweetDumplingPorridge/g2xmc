package dev.g2xmc.world;

import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.registry.G2Blocks;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
 * Places marker structures deterministically on chunk load.
 *
 * <p>Event-driven placement avoids worldgen JSON/NBT templates in the slice and
 * works in all three dimensions; a data-driven jigsaw structure can replace this
 * later without touching the marker block itself.
 */
public final class MarkerStructures {
	private static final int RARITY = 128;
	private static final int MAX_PENDING = 64;

	/** Guards against setBlockAndUpdate loading another chunk and re-entering. */
	private static final ThreadLocal<Boolean> PLACING = ThreadLocal.withInitial(() -> false);
	private static final Queue<Runnable> PENDING = new ConcurrentLinkedQueue<>();

	private MarkerStructures() {
	}

	public static void init() {
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, sync) -> {
			if (PLACING.get() || PENDING.size() >= MAX_PENDING) {
				return;
			}
			ChunkPos chunkPos = chunk.getPos();
			long hash = mix(level.dimension().identifier().hashCode(),
					chunkPos.getMinBlockX() >> 4, chunkPos.getMinBlockZ() >> 4);
			if (Math.floorMod(hash, RARITY) != 0) {
				return;
			}
			int x = chunkPos.getMinBlockX() + 8;
			int z = chunkPos.getMinBlockZ() + 8;
			PENDING.add(() -> placeDeferred(level, x, z));
		});

		// Placement runs on the server thread, one per tick: writing blocks can
		// never recurse into chunk loading and never blocks world generation.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Runnable task = PENDING.poll();
			if (task != null) {
				task.run();
			}
		});
	}

	private static void placeDeferred(ServerLevel level, int x, int z) {
		if (PLACING.get()) {
			return;
		}
		PLACING.set(true);
		try {
			int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
			if (level.dimension() == Level.NETHER) {
				y = Math.max(y, 34);
			}
			BlockPos center = new BlockPos(x, y, z);
			if (level.getBlockState(center).is(G2Blocks.MARKER)) {
				return;
			}
			build(level, center, level.getRandom());
		} finally {
			PLACING.set(false);
		}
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
