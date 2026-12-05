package dev.g2xmc.world;

import dev.g2xmc.G2xmc;
import dev.g2xmc.entity.Variant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Places a Marker site in an already loaded level. Used by {@code /g2 marker},
 * the dev demo and the GameTests; natural generation goes through the jigsaw
 * structure, which loads the same {@code g2xmc:marker/marker} template.
 *
 * <p>This builder deliberately places that shared template instead of keeping a
 * second hand-written layout: the debug output then matches worldgen exactly
 * (same footprint, same necromorph spawner blocks, same chest loot table) and
 * layout edits only ever happen in one place.
 */
public final class MarkerStructures {
	private MarkerStructures() {
	}

	/**
	 * Builds the Marker platform, pillar, spawners and supply chest at {@code center},
	 * which becomes the bottom block of the pillar.
	 *
	 * @return {@code false} when the template could not be loaded
	 */
	public static boolean build(ServerLevel level, BlockPos center, RandomSource random) {
		StructureTemplate template = level.getServer().getStructureManager()
				.get(G2xmc.id("marker/marker"))
				.orElse(null);
		if (template == null) {
			G2xmc.LOGGER.error("structure template g2xmc:marker/marker is missing; /g2 marker is inert");
			return false;
		}

		// The template pillar sits at local (3, 1..3, 3), so the y=0 layer of the
		// platform goes three blocks west/north of, and one block below, the centre.
		BlockPos base = center.below();
		BlockPos origin = base.offset(-3, 0, -3);
		template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), random, 2);

		// Natural Markers only wake their guards when a player comes near; the demo
		// command wants targets immediately.
		NecromorphSpawner.spawn(level, base.offset(-2, 1, -2), Variant.BRUTE, true, false);
		NecromorphSpawner.spawn(level, base.offset(2, 1, -2), Variant.RANGED, true, false);
		return true;
	}
}
