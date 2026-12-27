package dev.g2xmc.world.camp;

import dev.g2xmc.G2xmc;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** Explore the current world's supply-camp placement grid without synchronously loading any chunks. */
final class CampSearch {
	// Owned by the world's compass data and never saved. Check one fresh start per sync.
	private final LinkedHashMap<ChunkPos, Optional<BlockPos>> checked = new LinkedHashMap<>();
	private CompletableFuture<Optional<BlockPos>> pending;
	private ChunkPos checking;

	BlockPos next(ServerLevel level, BlockPos origin) {
		if (!Level.OVERWORLD.equals(level.dimension()) || !level.structureManager().shouldGenerateStructures()) return null;
		var holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
				.get(G2xmc.id("supply_camp")).orElse(null);
		if (holder == null) return null;
		var source = level.getChunkSource();
		var state = source.getGeneratorState();
		if (pending != null && pending.isDone()) {
			if (checked.size() >= 512) checked.pollFirstEntry();
			checked.put(checking, pending.getNow(Optional.empty()));
			pending = null;
		}
		var here = ChunkPos.containing(origin);
		var candidates = new ArrayList<ChunkPos>();
		for (var placement : state.getPlacementsForStructure(holder)) {
			if (!(placement instanceof RandomSpreadStructurePlacement grid)) continue;
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					var pos = grid.getPotentialStructureChunk(state.getLevelSeed(),
							here.x() + dx * grid.spacing(), here.z() + dz * grid.spacing());
					if (grid.isStructureChunk(state, pos.x(), pos.z())
							&& level.getWorldBorder().isWithinBounds(pos.getMiddleBlockPosition(origin.getY()))) {
						candidates.add(pos);
					}
				}
			}
		}
		candidates.sort(Comparator.comparingDouble(pos -> pos.getMiddleBlockPosition(origin.getY()).distSqr(origin)));
		for (var pos : candidates) {
			var result = checked.get(pos);
			if (result == null) {
				if (pending == null) {
					var generator = source.getGenerator();
					var structure = holder.value();
					// Same inputs as vanilla StructureCheck, but no RegionFile scan, ticket or join.
					var context = new Structure.GenerationContext(level.registryAccess(), generator,
							generator.getBiomeSource(), state.randomState(), level.getStructureManager(),
							state.getLevelSeed(), pos, LevelHeightAccessor.create(level.getMinY(), level.getHeight()),
							structure.biomes()::contains);
					checking = pos;
					pending = CompletableFuture.supplyAsync(() -> structure.findValidGenerationPoint(context)
							.map(Structure.GenerationStub::position), Util.backgroundExecutor())
							.exceptionally(error -> {
								G2xmc.LOGGER.warn("Could not evaluate supply camp at {}", pos, error);
								return Optional.empty();
							});
				}
				continue;
			}
			if (result.isEmpty()) continue;
			BlockPos anchor = result.get();
			// Once close enough, real terminal positions from chunk load take precedence.
			if (level.hasChunkAt(anchor) || known(level, anchor)) {
				checked.put(pos, Optional.empty());
				continue;
			}
			return anchor;
		}
		return null;
	}

	private static boolean known(ServerLevel level, BlockPos anchor) {
		for (var camp : CampPurchases.data(level.getServer()).camps()) {
			if (camp.dimension().equals(level.dimension()) && Math.abs(camp.x() - anchor.getX()) <= 12
					&& Math.abs(camp.z() - anchor.getZ()) <= 12) return true;
		}
		return false;
	}
}
