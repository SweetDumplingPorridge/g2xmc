package dev.g2xmc.client.screen;

import dev.g2xmc.equipment.PackExtension;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

/** Fixed nine-column view. Capacity changes may leave occupied, withdrawal-only cells. */
final class ExtraGrid {
	private final PackExtension pack;
	private int x, y, pitch, first, rows, total;
	private boolean header;

	ExtraGrid(PackExtension pack) { this.pack = pack; }

	void fit(int center, int top, int width, int height) {
		pitch = Math.clamp((width - 4) / 9, 17, 20);
		header = height >= pitch + 18;
		total = (pack.extent() + 8) / 9;
		rows = Math.min(total, Math.max(1, (height - (header ? 14 : 0) - 2) / pitch));
		first = Math.clamp(first, 0, total - rows);
		x = center - 9 * pitch / 2;
		y = top + (header ? 14 : 0) + 1;
	}

	private boolean over(double mx, double my) {
		return rows > 0 && StationArt.over(mx, my, x - 2, y - 1 - (header ? 14 : 0),
				9 * pitch + 4, rows * pitch + 2 + (header ? 14 : 0));
	}

	boolean scroll(double mx, double my, double dy) {
		if (!over(mx, my)) return false;
		first = Math.clamp(first - (int)Math.signum(dy), 0, total - rows);
		return true;
	}

	boolean click(MouseButtonEvent e, java.util.function.IntConsumer send) {
		if (!over(e.x(), e.y())) return false;
		if (e.button() != 0 || !StationArt.over(e.x(), e.y(), x, y, 9 * pitch, rows * pitch)) return true;
		int index = ((int)(e.y() - y) / pitch + first) * 9 + (int)(e.x() - x) / pitch;
		if (!pack.stack(index).isEmpty()) send.accept(index +
				(e.hasShiftDown() && index < pack.capacity() ? PackExtension.EQUIP : PackExtension.TAKE));
		return true;
	}

	void draw(GuiGraphicsExtractor g, Font f, int mx, int my) {
		if (rows == 0) return;
		int w = 9 * pitch;
		int top = y - 1 - (header ? 14 : 0);
		StationArt.panel(g, x - 2, top, w + 4, y + rows * pitch - top + 1, StationArt.BLACK);
		if (header) {
			StationArt.label(g, f, "扩容  +" + pack.capacity(), x + 3, y - 12, 62, StationArt.GOLD);
			String hint = total > rows ? "滚轮翻页   " + (first + 1) + " / " + total : "点击取回   Shift 换装";
			StationArt.label(g, f, hint, x + w - f.width(hint) - 4, y - 12, w - 57, StationArt.MUTED);
		}
		for (int n = 0; n < 9 * rows; n++) {
			int i = first * 9 + n;
			var item = pack.stack(i);
			boolean locked = i >= pack.capacity();
			int u = x + n % 9 * pitch + (pitch - 16) / 2, v = y + n / 9 * pitch + (pitch - 16) / 2;
			if (locked && item.isEmpty()) continue;
			boolean hover = StationArt.over(mx, my, u, v, 16, 16);
			StationArt.cell(g, u, v, hover ? StationArt.INK : locked ? 0xFFDC7157 : 0xFF699774);
			if (item.isEmpty()) continue;
			g.item(item, u, v);
			g.itemDecorations(f, item, u, v);
			if (hover) g.setTooltipForNextFrame(f, item, mx, my);
		}
		if (rows < total) g.fill(x + w, y + first * rows * pitch / total, x + w + 2,
				y + (first + rows) * rows * pitch / total, StationArt.GOLD);
	}
}
