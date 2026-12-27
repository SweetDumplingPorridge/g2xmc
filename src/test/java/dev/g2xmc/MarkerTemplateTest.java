package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

/**
 * Guards the generated Jigsaw templates. 26.2 data packs only accept compressed
 * NBT, so a bad byte or a stale palette index is invisible until worldgen runs;
 * this test reads the shipped files the same way {@code StructureTemplate} does.
 */
class MarkerTemplateTest {
	private static final String DIR = "/data/g2xmc/structure/marker/";
	private static final String CORE = DIR + "marker.nbt";
	private static final String WING_SPAWNER = DIR + "side_spawner.nbt";
	private static final String WING_CACHE = DIR + "side_cache.nbt";
	/** SharedConstants.getCurrentVersion().dataVersion() of 26.2. */
	private static final int DATA_VERSION_26_2 = 4903;

	@Test
	void coreHasExpectedSizeAndBlocks() throws Exception {
		CompoundTag tag = read(CORE);
		assertEquals(DATA_VERSION_26_2, tag.getIntOr("DataVersion", -1),
				"DataVersion must match 26.2, otherwise the data fixer rewrites block ids");
		assertEquals(List.of(15, 19, 15), ints(tag.getListOrEmpty("size")), "core template size");

		Map<String, Integer> counts = countsByBlock(tag);
		assertEquals(507, counts.getOrDefault("minecraft:cobbled_deepslate", 0), "three foundation courses");
		assertEquals(1, counts.getOrDefault("g2xmc:marker_base", 0), "eye plinth");
		assertEquals(1, counts.getOrDefault("g2xmc:marker", 0), "unique core");
		assertEquals(2, counts.getOrDefault("g2xmc:necro_spawner", 0), "spawners");
		assertEquals(1, counts.getOrDefault("minecraft:chest", 0), "supply chest");
		assertEquals(3, counts.getOrDefault("minecraft:jigsaw", 0), "connectors");
		assertEquals(3127, counts.getOrDefault("minecraft:air", 0), "clearing volume");
		assertEquals(15 * 19 * 15, tag.getListOrEmpty("blocks").size(), "total block entries");
	}

	/** A template must name every cell once; duplicates would make the file order dependent. */
	@Test
	void noCellIsWrittenTwice() throws Exception {
		for (String path : List.of(CORE, DIR + "marker_end.nbt", DIR + "marker_nether.nbt", WING_SPAWNER, WING_CACHE)) {
			CompoundTag tag = read(path);
			Map<List<Integer>, String> byPos = byPos(tag);
			assertEquals(tag.getListOrEmpty("blocks").size(), byPos.size(),
					path + " writes at least one cell twice");
		}
	}

	@Test
	void everyBlockUsesAPaletteIndexThatExists() throws Exception {
		for (String path : List.of(CORE, DIR + "marker_end.nbt", DIR + "marker_nether.nbt", WING_SPAWNER, WING_CACHE)) {
			CompoundTag tag = read(path);
			int paletteSize = tag.getListOrEmpty("palette").size();
			ListTag blocks = tag.getListOrEmpty("blocks");
			for (int i = 0; i < blocks.size(); i++) {
				CompoundTag block = blocks.getCompoundOrEmpty(i);
				int state = block.getIntOr("state", -1);
				assertTrue(state >= 0 && state < paletteSize,
						path + " block " + i + " uses palette index " + state + " of " + paletteSize);
				assertEquals(3, block.getListOrEmpty("pos").size(), path + " block " + i + " needs a 3 element pos");
			}
		}
	}

	/**
	 * The air cells are load bearing: without them a Marker grown in a forest keeps
	 * the leaves and tall grass that were inside the footprint.
	 */
	@Test
	void footprintAboveThePlatformIsClearedToAir() throws Exception {
		Map<List<Integer>, String> byPos = byPos(read(CORE));

		for (List<Integer> corner : List.of(List.of(0, 4, 0), List.of(14, 18, 14), List.of(0, 18, 14))) {
			assertEquals("minecraft:air", byPos.get(corner), "platform volume cell " + corner + " must be air");
		}
		assertEquals(3127, byPos.values().stream().filter("minecraft:air"::equals).count(),
				"one air cell per empty position in the 15x15x15 volume above the platform");
		assertEquals("g2xmc:marker", byPos.get(List.of(7, 5, 7)), "the pillar centre must stay a Marker block");
	}

	/**
	 * The core carries three connectors: west and east for wings, plus an anchor
	 * named {@code g2xmc:marker/root} that {@code MarkerStructures.build} uses to
	 * assemble the same pieces as worldgen. The anchor must resolve back to a
	 * platform block, otherwise placing the structure would punch a hole in it.
	 */
	@Test
	void coreCarriesWingConnectorsAndAnAnchor() throws Exception {
		Map<List<Integer>, CompoundTag> jigsaws = jigsaws(read(CORE));

		assertJigsaw(jigsaws.get(List.of(0, 4, 7)), "west_up", "g2xmc:marker/side", "g2xmc:marker/side",
				"minecraft:air");
		assertJigsaw(jigsaws.get(List.of(14, 4, 7)), "east_up", "g2xmc:marker/side", "g2xmc:marker/side",
				"minecraft:air");
		assertJigsaw(jigsaws.get(List.of(7, 3, 7)), "up_north", "g2xmc:marker/root", "minecraft:empty",
				"g2xmc:marker_base");
	}

	/**
	 * A wing's own connector must point at {@code minecraft:empty}: {@code
	 * JigsawBlock.canAttach} only compares {@code source.target} with {@code
	 * target.name}, so a wing that targeted {@code g2xmc:marker/side} would let a
	 * depth-2 structure chain a second wing onto the first.
	 */
	@Test
	void wingsCannotGrowFurtherWings() throws Exception {
		for (String path : List.of(WING_SPAWNER, WING_CACHE)) {
			CompoundTag tag = read(path);
			assertEquals(List.of(6, 10, 9), ints(tag.getListOrEmpty("size")), path + " size");
			Map<List<Integer>, CompoundTag> jigsaws = jigsaws(tag);
			assertEquals(1, jigsaws.size(), path + " needs exactly one connector");
			CompoundTag connector = jigsaws.values().iterator().next();
			assertEquals("g2xmc:marker/side", connector.getStringOr("name", ""));
			assertEquals("minecraft:empty", connector.getStringOr("target", ""),
					path + " must not be able to attach another wing");
		}
	}

	@Test
	void wingsDifferInTheirContent() throws Exception {
		Map<String, Integer> spawner = countsByBlock(read(WING_SPAWNER));
		assertEquals(1, spawner.getOrDefault("g2xmc:necro_spawner", 0), "spawner wing content");
		assertEquals(0, spawner.getOrDefault("minecraft:chest", 0), "spawner wing must not hold a chest");
		assertEquals(11, spawner.getOrDefault("g2xmc:marker_base", 0), "wing parapet");

		Map<String, Integer> cache = countsByBlock(read(WING_CACHE));
		assertEquals(1, cache.getOrDefault("minecraft:chest", 0), "cache wing content");
		assertEquals(0, cache.getOrDefault("g2xmc:necro_spawner", 0), "cache wing must not hold a spawner");
	}

	@Test
	void chestsCarryTheLootTable() throws Exception {
		assertChestLoot(read(CORE), "minecraft:chests/simple_dungeon");
		assertChestLoot(read(WING_CACHE), "minecraft:chests/stronghold_corridor");
	}

	private static void assertChestLoot(CompoundTag tag, String expected) {
		List<String> palette = palette(tag);
		ListTag blocks = tag.getListOrEmpty("blocks");
		CompoundTag chest = blocks.compoundStream()
				.filter(block -> block.getIntOr("state", -1) == palette.indexOf("minecraft:chest"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("template has no chest"));
		CompoundTag nbt = chest.getCompound("nbt")
				.orElseThrow(() -> new AssertionError("chest block has no block entity data"));
		assertEquals("minecraft:chest", nbt.getStringOr("id", ""));
		assertEquals(expected, nbt.getStringOr("LootTable", ""));
	}

	private static void assertJigsaw(CompoundTag jigsaw, String orientation, String name, String target,
			String finalState) {
		assertNotNull(jigsaw, "missing jigsaw connector");
		assertEquals("minecraft:jigsaw", jigsaw.getStringOr("id", ""));
		assertEquals(orientation, jigsaw.getStringOr("orientation", ""), "orientation property");
		assertEquals(name, jigsaw.getStringOr("name", ""));
		assertEquals(target, jigsaw.getStringOr("target", ""));
		assertEquals(finalState, jigsaw.getStringOr("final_state", ""), "final_state");
	}

	private static CompoundTag read(String path) throws Exception {
		try (InputStream in = MarkerTemplateTest.class.getResourceAsStream(path)) {
			assertNotNull(in, "structure template missing from resources: " + path);
			return NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
		}
	}

	private static List<String> palette(CompoundTag tag) {
		ListTag palette = tag.getListOrEmpty("palette");
		List<String> names = new ArrayList<>(palette.size());
		for (int i = 0; i < palette.size(); i++) {
			names.add(palette.getCompoundOrEmpty(i).getStringOr("Name", ""));
		}
		return names;
	}

	private static Map<List<Integer>, String> byPos(CompoundTag tag) {
		List<String> palette = palette(tag);
		ListTag blocks = tag.getListOrEmpty("blocks");
		Map<List<Integer>, String> byPos = new LinkedHashMap<>();
		for (int i = 0; i < blocks.size(); i++) {
			CompoundTag block = blocks.getCompoundOrEmpty(i);
			ListTag pos = block.getListOrEmpty("pos");
			byPos.put(List.of(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0)),
					palette.get(block.getIntOr("state", -1)));
		}
		return byPos;
	}

	/** Jigsaw block entity data keyed by position, with the palette's orientation folded in. */
	private static Map<List<Integer>, CompoundTag> jigsaws(CompoundTag tag) {
		ListTag paletteTag = tag.getListOrEmpty("palette");
		ListTag blocks = tag.getListOrEmpty("blocks");
		Map<List<Integer>, CompoundTag> found = new LinkedHashMap<>();
		for (int i = 0; i < blocks.size(); i++) {
			CompoundTag block = blocks.getCompoundOrEmpty(i);
			CompoundTag entry = paletteTag.getCompoundOrEmpty(block.getIntOr("state", -1));
			if (!"minecraft:jigsaw".equals(entry.getStringOr("Name", ""))) {
				continue;
			}
			CompoundTag nbt = block.getCompound("nbt").orElse(new CompoundTag()).copy();
			nbt.putString("orientation",
					entry.getCompound("Properties").orElse(new CompoundTag()).getStringOr("orientation", ""));
			ListTag pos = block.getListOrEmpty("pos");
			found.put(List.of(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0)), nbt);
		}
		return found;
	}

	private static Map<String, Integer> countsByBlock(CompoundTag tag) {
		Map<String, Integer> counts = new LinkedHashMap<>();
		byPos(tag).values().forEach(name -> counts.merge(name, 1, Integer::sum));
		return counts;
	}

	private static List<Integer> ints(ListTag list) {
		List<Integer> values = new ArrayList<>(list.size());
		for (int i = 0; i < list.size(); i++) {
			values.add(list.getIntOr(i, Integer.MIN_VALUE));
		}
		return values;
	}
}
