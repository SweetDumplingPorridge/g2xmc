package dev.g2xmc.world;

import dev.g2xmc.G2xmc;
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
 * structure, which loads the same dimension-specific start pool.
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

	private static final String ANCHOR_JIGSAW = "marker/root";

	private MarkerStructures() {
	}

	/**
	 * Builds a Marker at {@code center}, with the active eye one block above that position.
	 *
	 * @return {@code false} when the template, the pool or the anchor jigsaw is missing
	 */
	public static boolean build(ServerLevel level, BlockPos center) {
		String suffix = level.dimension() == net.minecraft.world.level.Level.NETHER ? "_nether"
				: level.dimension() == net.minecraft.world.level.Level.END ? "_end" : "";
		if (level.getServer().getStructureManager().get(G2xmc.id("marker/marker" + suffix)).isEmpty()) {
			G2xmc.LOGGER.error("structure template g2xmc:marker/marker is missing; /g2 marker is inert");
			return false;
		}

		Registry<StructureTemplatePool> pools = level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
		Holder<StructureTemplatePool> startPool = pools.get(G2xmc.id("marker/start" + suffix)).orElse(null);
		if (startPool == null) {
			G2xmc.LOGGER.error("template pool g2xmc:marker/start is missing; /g2 marker is inert");
			return false;
		}

		// The core template's anchor jigsaw sits at local (7, 3, 7), the centre of
		// the platform layer. `StructurePoolElement.getGroundLevelDelta()` is 1 for
		// single pool elements, and `JigsawPlacement` shifts the piece down by that
		// delta, so anchoring on the pillar's bottom block leaves the platform
		// exactly one block below it - the same geometry the old origin arithmetic
		// produced.
		if (!JigsawPlacement.generateJigsaw(level, startPool, G2xmc.id(ANCHOR_JIGSAW), MAX_DEPTH, center, false)) {
			G2xmc.LOGGER.error("jigsaw assembly for g2xmc:marker failed at {}", center);
			return false;
		}
		// MarkerBlockEntity owns the first guard wave for both command and natural sites.
		return true;
	}
}
