package dev.g2xmc.world.structure;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * Natural Marker site. Registered as a real worldgen structure (instead of the
 * old chunk-load hack), so it obeys structure spacing, biome filters and
 * terrain adaptation.
 *
 * <p>The piece is built procedurally in code rather than from an NBT template:
 * the layout is simple and keeping it in code avoids a binary asset.
 */
public class MarkerStructure extends Structure {
	public static final MapCodec<MarkerStructure> CODEC = simpleCodec(MarkerStructure::new);

	public MarkerStructure(Structure.StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
		ChunkPos chunkPos = context.chunkPos();
		int x = chunkPos.getMiddleBlockX();
		int z = chunkPos.getMiddleBlockZ();
		int y = context.chunkGenerator().getFirstOccupiedHeight(x, z,
				Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
		BlockPos origin = new BlockPos(x, y, z);
		return Optional.of(new Structure.GenerationStub(origin,
				builder -> builder.addPiece(new MarkerPiece(origin))));
	}

	@Override
	public StructureType<?> type() {
		return G2Structures.MARKER;
	}

	/** Builds the platform, the pillar and a supply chest. */
	public static class MarkerPiece extends StructurePiece {
		private final BlockPos origin;

		public MarkerPiece(BlockPos origin) {
			super(G2Structures.MARKER_PIECE, 0, new BoundingBox(
					origin.getX() - 4, origin.getY() - 2, origin.getZ() - 4,
					origin.getX() + 4, origin.getY() + 6, origin.getZ() + 4));
			this.origin = origin;
		}

		public MarkerPiece(CompoundTag tag) {
			super(G2Structures.MARKER_PIECE, tag);
			this.origin = new BlockPos(tag.getIntOr("ox", 0), tag.getIntOr("oy", 0), tag.getIntOr("oz", 0));
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
			tag.putInt("ox", origin.getX());
			tag.putInt("oy", origin.getY());
			tag.putInt("oz", origin.getZ());
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
				RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
			int cx = origin.getX();
			int cy = origin.getY();
			int cz = origin.getZ();

			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					BlockPos base = new BlockPos(cx + dx, cy - 1, cz + dz);
					if (!chunkBB.isInside(base)) {
						continue;
					}
					level.setBlock(base, dev.g2xmc.registry.G2Blocks.MARKER_BASE.defaultBlockState(), 2);
					for (int dy = 0; dy <= 4; dy++) {
						BlockPos air = base.above(dy + 1);
						if (chunkBB.isInside(air) && !level.getBlockState(air).isAir()) {
							level.setBlock(air, Blocks.AIR.defaultBlockState(), 2);
						}
					}
				}
			}

			for (int dy = 0; dy < 3; dy++) {
				BlockPos pillar = new BlockPos(cx, cy + dy, cz);
				if (chunkBB.isInside(pillar)) {
					level.setBlock(pillar, dev.g2xmc.registry.G2Blocks.MARKER.defaultBlockState(), 2);
				}
			}

			for (int side = -1; side <= 1; side += 2) {
				BlockPos spawnerPos = new BlockPos(cx + side * 2, cy, cz + 2);
				if (chunkBB.isInside(spawnerPos) && level.getBlockState(spawnerPos).isAir()) {
					level.setBlock(spawnerPos, dev.g2xmc.registry.G2Blocks.NECRO_SPAWNER.defaultBlockState(), 2);
				}
			}

			BlockPos chestPos = new BlockPos(cx, cy, cz + 3);
			if (chunkBB.isInside(chestPos) && level.getBlockState(chestPos).isAir()) {
				this.createChest(level, chunkBB, random, chestPos.getX(), chestPos.getY(), chestPos.getZ(),
						BuiltInLootTables.SIMPLE_DUNGEON);
			}
		}
	}
}
