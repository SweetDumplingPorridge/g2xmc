package dev.g2xmc.client.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/** North-up surface map. One sample per 2x2 blocks, only from chunks already on this client. */
final class FieldMap {
	private static final int SIDE = 33;
	private final int[] pixels = new int[SIDE * SIDE];
	private final int[] heights = new int[SIDE];
	private long last = Long.MIN_VALUE;
	private int cx, cz;
	private net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;

	void draw(GuiGraphicsExtractor g, ClientLevel level, BlockPos origin) {
		long now = level.getGameTime();
		int x = origin.getX() & ~1, z = origin.getZ() & ~1;
		if (level.dimension() != dimension || now < last || now - last >= 40
				|| (now - last >= 5 && (x != cx || z != cz))) {
			cx = x;
			cz = z;
			last = now;
			dimension = level.dimension();
			sample(level);
		}
		g.fill(7, 12, 75, 80, 0xDB10171D);
		for (int row = 0; row < SIDE; row++) {
			for (int i = 0; i < SIDE;) {
				int color = pixels[row * SIDE + i];
				int start = i++;
				while (i < SIDE && pixels[row * SIDE + i] == color) i++;
				if (color != 0) g.fill(8 + start * 2, 13 + row * 2, 8 + i * 2, 15 + row * 2, color);
			}
		}
	}

	private void sample(ClientLevel level) {
		var cursor = new BlockPos.MutableBlockPos();
		for (int row = 0; row < SIDE; row++) {
			int z = cz + row * 2 - 32;
			for (int col = 0; col < SIDE; col++) {
				int x = cx + col * 2 - 32;
				var chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
				int i = row * SIDE + col;
				pixels[i] = 0;
				if (chunk == null) continue;
				int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
				if (y < level.getMinY()) continue;
				cursor.set(x, y, z);
				var color = chunk.getBlockState(cursor).getMapColor(level, cursor);
				var shade = row == 0 || heights[col] == y ? MapColor.Brightness.NORMAL
						: heights[col] > y ? MapColor.Brightness.LOW : MapColor.Brightness.HIGH;
				heights[col] = y;
				int c = color.calculateARGBColor(shade);
				if (c != 0) pixels[i] = 0xD0000000 | ((c & 0x00fefefe) >>> 1) + 0x0d1016;
			}
		}
	}
}
