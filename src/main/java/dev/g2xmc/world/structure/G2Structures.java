package dev.g2xmc.world.structure;

import dev.g2xmc.G2xmc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Worldgen structure types and piece types of the mod. */
public final class G2Structures {
	public static final StructureType<MarkerStructure> MARKER = Registry.register(
			BuiltInRegistries.STRUCTURE_TYPE,
			G2xmc.id("marker"),
			() -> MarkerStructure.CODEC);

	public static final StructurePieceType MARKER_PIECE = Registry.register(
			BuiltInRegistries.STRUCTURE_PIECE,
			G2xmc.id("marker"),
			(StructurePieceType.ContextlessType) MarkerStructure.MarkerPiece::new);

	private G2Structures() {
	}

	public static void init() {
		// Class initialisation performs the registrations above.
	}
}
