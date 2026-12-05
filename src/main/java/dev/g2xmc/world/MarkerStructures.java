package dev.g2xmc.world;

import dev.g2xmc.G2xmc;
import dev.g2xmc.entity.Variant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

/**
 * Places a Marker site in an already loaded level. Used by {@code /g2 marker},
 * the dev demo and the GameTests; natural generation goes through the jigsaw
 * structure, which loads the same {@code g2xmc:marker/start} pool.
 *
 * <p>This builder does not place the template itself: it calls
 * {@link JigsawPlacement#generateJigsaw}, the entry point {@code /place jigsaw}
 * and {@code JigsawBlockEntity} also use, so the debug output is assembled from
 * the same pool, the same connectors and the same random piece choice as
 * worldgen. Keeping a second hand-written layout (the older approach) let the
 * two drift apart, which made debug output unrepresentative.
 *
 * <p>{@code MAX_DEPTH} must stay in sync with {@code size} in the three
 * {@code worldgen/structure/marker_*.json} files; {@code MarkerStructureJsonTest}
 * guards that.
 */
public final class MarkerStructures {
	/** Core piece (depth 0) plus one level of side wings (depth 1). */
	public static final int MAX_DEPTH = 2;

	private static final String START_POOL = "marker/start";
	private static final String ANCHOR_JIGSAW = "marker/root";

	private MarkerStructures() {
	}

	/**
	 * Builds a Marker at {@code center}, which becomes the bottom block of the pillar.
	 *
	 * @return {@code false} when the template, the pool or the anchor jigsaw is missing
	 */
	public static boolean build(ServerLevel level, BlockPos center) {
		if (level.getServer().getStructureManager().get(G2xmc.id("marker/marker")).isEmpty()) {
			G2xmc.LOGGER.error("structure template g2xmc:marker/marker is missing; /g2 marker is inert");
			return false;
		}

		Registry<StructureTemplatePool> pools = level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
		Holder<StructureTemplatePool> startPool = pools.get(G2xmc.id(START_POOL)).orElse(null);
		if (startPool == null) {
			G2xmc.LOGGER.error("template pool g2xmc:marker/start is missing; /g2 marker is inert");
			return false;
		}

		// The core template's anchor jigsaw sits at local (3, 0, 3), the centre of
		// the platform layer. `StructurePoolElement.getGroundLevelDelta()` is 1 for
		// single pool elements, and `JigsawPlacement` shifts the piece down by that
		// delta, so anchoring on the pillar's bottom block leaves the platform
		// exactly one block below it - the same geometry the old origin arithmetic
		// produced.
		if (!JigsawPlacement.generateJigsaw(level, startPool, G2xmc.id(ANCHOR_JIGSAW), MAX_DEPTH, center, false)) {
			G2xmc.LOGGER.error("jigsaw assembly for g2xmc:marker failed at {}", center);
			return false;
		}

		// Natural Markers only wake their guards when a player comes near; the demo
		// command wants targets immediately.
		BlockPos base = center.below();
		NecromorphSpawner.spawn(level, base.offset(-2, 1, -2), Variant.BRUTE, true, false);
		NecromorphSpawner.spawn(level, base.offset(2, 1, -2), Variant.RANGED, true, false);
		return true;
	}
}
