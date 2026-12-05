package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

/**
 * Guards the generated Jigsaw template. 26.2 data packs only accept compressed
 * NBT, so a bad byte or a stale palette index is invisible until worldgen runs;
 * this test reads the shipped file the same way {@code StructureTemplate} does.
 */
class MarkerTemplateTest {
	private static final String PATH = "/data/g2xmc/structure/marker/marker.nbt";
	/** SharedConstants.getCurrentVersion().dataVersion() of 26.2. */
	private static final int DATA_VERSION_26_2 = 4903;

	@Test
	void templateHasExpectedSizeAndPalette() throws Exception {
		CompoundTag tag = read();
		assertEquals(DATA_VERSION_26_2, tag.getIntOr("DataVersion", -1),
				"DataVersion must match 26.2, otherwise the data fixer rewrites block ids");

		ListTag size = tag.getListOrEmpty("size");
		assertEquals(List.of(7, 4, 7), ints(size), "template size");

		List<String> palette = palette(tag);
		assertEquals(List.of("minecraft:air", "g2xmc:marker_base", "g2xmc:marker",
				"g2xmc:necro_spawner", "minecraft:chest"), palette);
	}

	@Test
	void everyBlockUsesAPaletteIndexThatExists() throws Exception {
		CompoundTag tag = read();
		int paletteSize = tag.getListOrEmpty("palette").size();
		ListTag blocks = tag.getListOrEmpty("blocks");
		assertEquals(55, blocks.size(), "49 platform + 3 core + 2 spawners + 1 chest");

		for (int i = 0; i < blocks.size(); i++) {
			CompoundTag block = blocks.getCompoundOrEmpty(i);
			int state = block.getIntOr("state", -1);
			assertTrue(state >= 0 && state < paletteSize,
					"block " + i + " uses palette index " + state + " of " + paletteSize);
			ListTag pos = block.getListOrEmpty("pos");
			assertEquals(3, pos.size(), "block " + i + " needs a 3 element pos");
		}
	}

	@Test
	void chestCarriesTheLootTable() throws Exception {
		CompoundTag tag = read();
		ListTag blocks = tag.getListOrEmpty("blocks");
		CompoundTag chest = blocks.compoundStream()
				.filter(block -> block.getIntOr("state", -1) == palette(tag).indexOf("minecraft:chest"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("template has no chest"));
		CompoundTag nbt = chest.getCompound("nbt")
				.orElseThrow(() -> new AssertionError("chest block has no block entity data"));
		assertEquals("minecraft:chest", nbt.getStringOr("id", ""));
		assertEquals("minecraft:chests/simple_dungeon", nbt.getStringOr("LootTable", ""));
	}

	private static CompoundTag read() throws Exception {
		try (InputStream in = MarkerTemplateTest.class.getResourceAsStream(PATH)) {
			assertNotNull(in, "structure template missing from resources: " + PATH);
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

	private static List<Integer> ints(ListTag list) {
		List<Integer> values = new ArrayList<>(list.size());
		for (int i = 0; i < list.size(); i++) {
			values.add(list.getIntOr(i, Integer.MIN_VALUE));
		}
		return values;
	}
}
