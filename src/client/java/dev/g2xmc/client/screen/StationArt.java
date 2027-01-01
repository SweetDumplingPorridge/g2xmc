package dev.g2xmc.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Shared field-terminal chrome, all coordinates in scaled GUI pixels. */
final class StationArt {
	static final int GOLD = 0xFFFFB64C, INK = 0xFFEDECEA, MUTED = 0xFFA8A8AA;
	static final int BLACK = 0xFF101013, PANEL = 0xFF202024, LINE = 0xFF444447;

	private StationArt() {}

	static void backdrop(GuiGraphicsExtractor g, int w, int h) {
		g.fill(0, 0, w, h, 0xF00D0D10);
		g.pose().pushMatrix();
		g.pose().rotate(-.7853982f);
		for (int y = 0; y <= w + h; y += 5) g.fill(-h, y, w, y + 1, 0x123C3C42);
		g.pose().popMatrix();
		g.fill(0, 4, w, 5, 0x5045454C);
		g.fill(0, h - 5, w, h - 4, 0x5045454C);
	}

	static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		if (w < 1 || h < 1) return;
		int cut = Math.min(4, Math.min(w, h) / 3);
		g.fill(x, y + cut, x + w, y + h - cut, color);
		for (int i = 0; i < cut; i++) {
			g.fill(x + cut - i, y + i, x + w, y + i + 1, color);
			g.fill(x, y + h - i - 1, x + w - cut + i, y + h - i, color);
		}
	}

	static void cell(GuiGraphicsExtractor g, int x, int y, int accent) {
		g.fill(x - 1, y - 1, x + 17, y + 17, accent);
		g.fill(x, y, x + 16, y + 16, 0xFF1A1A1E);
		for (int i = 4; i < 12; i++) {
			g.fill(x + i, y + i, x + i + 1, y + i + 1, 0xFF333337);
			g.fill(x + 15 - i, y + i, x + 16 - i, y + i + 1, 0xFF333337);
		}
	}

	static void label(GuiGraphicsExtractor g, Font f, String s, int x, int y, int max, int ink) {
		if (max < 1) return;
		g.text(f, f.width(s) <= max ? s : f.plainSubstrByWidth(s, Math.max(0, max - f.width("…"))) + "…",
				x, y, ink, false);
	}

	static void title(GuiGraphicsExtractor g, Font f, String code, String name, int x, int y, int max) {
		g.fill(x, y, x + 2, y + 21, GOLD);
		label(g, f, code, x + 7, y, max - 7, MUTED);
		label(g, f, name, x + 7, y + 12, max - 7, INK);
	}

	static void button(GuiGraphicsExtractor g, Font f, String s, int x, int y, int w, int h,
			boolean hover, boolean enabled) {
		int bg = enabled ? (hover ? INK : GOLD) : LINE;
		panel(g, x, y, w, h, bg);
		label(g, f, s, x + Math.max(3, (w - f.width(s)) / 2), y + (h - 8) / 2,
				w - 6, enabled ? BLACK : MUTED);
	}

	static boolean over(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	static void workshopTabs(GuiGraphicsExtractor g, Font f, int x, int y, int w, boolean recycle, int mx, int my) {
		int half = w / 2;
		for (int i = 0; i < 2; i++) {
			int left = x + i * half;
			boolean active = recycle == (i == 1);
			int bg = active ? GOLD : over(mx, my, left, y, half - 1, 20) ? LINE : PANEL;
			String tab = i == 0 ? "补给 [A]" : "回收 [D]";
			panel(g, left, y, half - 1, 20, bg);
			label(g, f, tab, left + (half - f.width(tab)) / 2, y + 6, half - 2, active ? BLACK : INK);
		}
	}
}
