package dev.g2xmc.client.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The resource instrument. Only HP has a live feed; reserved fields are marked, not zeroed. */
final class FieldStatusInstrument {
	static final int HEIGHT = 71;
	private static final int WHITE = 0xFFF2EBDD;
	private static final int EDGE = 0xFFD0D6D4;
	private static final int SHIELD_EDGE = 0xFF9AADB9;
	private static final int SHIELD_BG = 0xAA243443;
	private static final int HP_BG = 0xC42A1922;
	private static final int HP_FILL = 0xDE823F4C;
	private static final int HP_CRITICAL = 0xEDAD384C;
	private static final int ARMOR_GUIDE = 0xC4D6AF57;
	private static final int STAMINA_EDGE = 0xFF91A184;
	private static final int STAMINA_BG = 0xAA243628;
	private static final int[][] ICONS = {
		{0b0011100, 0b0010100, 0b0111110, 0b1100011, 0b1101011, 0b1100011, 0b0111110},
		{0b0011100, 0b0100010, 0b1001001, 0b1001101, 0b1000001, 0b0100010, 0b0011100},
		{0b1000001, 0b1000001, 0b0100010, 0b0100010, 0b0010100, 0b0010100, 0b0001000},
		{0b0111110, 0b1000001, 0b1000001, 0b1001001, 0b0101010, 0b0010100, 0b0001000}
	};

	private FieldStatusInstrument() {
	}

	static void render(GuiGraphicsExtractor g, Font font, int x, int y, int width,
			float health, float maxHealth, String backpack, String time) {
		if (width < 52) {
			return;
		}
		renderReadouts(g, font, x, y, width, backpack, time);
		int w = width - 3;
		int edgeX = x + w;
		int endOffset = slope(w - 1, w);
		int shield = y + 21;
		int life = y + 38;
		int stamina = y + 59;

		rail(g, x, shield, w, 9, SHIELD_BG, SHIELD_EDGE, 0, 0, 0);
		// The last section bends into a taller numeric compartment. Leave it physically
		// the same size when networking is eventually connected.
		int bayX = edgeX - Math.min(30, w / 2);
		int bayY = shield + endOffset;
		g.fill(bayX + 3, bayY - 3, edgeX, bayY + 13, SHIELD_BG);
		g.fill(bayX + 3, bayY - 3, edgeX, bayY - 2, EDGE);
		g.fill(bayX + 1, bayY - 2, bayX + 3, bayY - 1, EDGE);
		g.fill(bayX, bayY - 1, bayX + 1, bayY + 2, EDGE);
		g.fill(bayX + 3, bayY + 12, edgeX, bayY + 13, EDGE);
		rightText(g, font, "—", edgeX - 4, bayY, WHITE);
		g.text(font, "护盾", x + 3, shield, WHITE, true);

		boolean known = Float.isFinite(health) && Float.isFinite(maxHealth) && maxHealth > 0;
		float fraction = known ? Math.clamp(health / maxHealth, 0f, 1f) : 0f;
		int filled = (int) Math.ceil((w - 2) * fraction);
		rail(g, x, life, w, 17, HP_BG, EDGE, filled, fraction <= 0.25f ? HP_CRITICAL : HP_FILL, 7);
		// Only the upper half of HP has the yellow armor hatch. Static, dim and
		// explicitly uncalibrated while coverage remains unavailable.
		armorGuide(g, x + 2, life + 1, w, Math.max(12, w * 3 / 4));
		g.text(font, "生命", x + 3, life + 8, WHITE, true);
		String hp = known ? amount(Math.max(0, health)) + "/" + amount(maxHealth) : "—";
		if (font.width(hp) <= w - 25) rightText(g, font, hp, edgeX - 4, life + endOffset + 6, WHITE);

		rail(g, x, stamina, w, 8, STAMINA_BG, STAMINA_EDGE, 0, 0, 0);
		g.text(font, "体力 —", x + 3, stamina, WHITE, true);
		g.fill(edgeX, bayY - 4, edgeX + 1, stamina + endOffset + 8, EDGE);
		g.fill(edgeX - 5, stamina + endOffset + 7, edgeX + 1, stamina + endOffset + 8, STAMINA_EDGE);
	}

	private static void renderReadouts(GuiGraphicsExtractor g, Font font, int x, int y, int width,
			String backpack, String time) {
		// More width for readings with a real value. All four white icons keep their order.
		for (int i = 0; i < ICONS.length; i++) {
			int left = x + (i == 0 ? 0 : i == 1 ? width * 3 / 10 : i == 2 ? width * 6 / 10 : width * 8 / 10);
			int right = x + (i == 0 ? width * 3 / 10 : i == 1 ? width * 6 / 10 : i == 2 ? width * 8 / 10 : width);
			String value = i == 0 ? backpack : i == 1 ? time : "—";
			if (font.width(value) > right - left - 1 && i == 1 && time.length() == 5) {
				value = time.substring(0, 2) + "h";
			}
			if (font.width(value) > right - left - 1) value = "—";
			g.text(font, value, left + (right - left - font.width(value)) / 2, y, WHITE, true);
			stencil(g, left + (right - left - 7) / 2, y + 10, ICONS[i]);
		}
	}

	private static void rail(GuiGraphicsExtractor g, int x, int y, int w, int height, int bg, int edge,
			int filled, int fillColor, int fillInset) {
		for (int offset = 0; offset < w; ) {
			int dy = slope(offset, w);
			int end = offset + 1;
			while (end < w && slope(end, w) == dy) end++;
			g.fill(x + offset, y + dy, x + end, y + dy + height, bg);
			int from = Math.max(1, offset);
			int to = Math.min(end, filled + 1);
			if (from < to) g.fill(x + from, y + dy + fillInset, x + to, y + dy + height - 1, fillColor);
			g.fill(x + offset, y + dy, x + end, y + dy + 1, edge);
			g.fill(x + offset, y + dy + height - 1, x + end, y + dy + height, edge);
			if (offset > 0) {
				g.fill(x + offset, y + dy - 1, x + offset + 1, y + dy + 1, edge);
				g.fill(x + offset, y + dy + height - 2, x + offset + 1, y + dy + height, edge);
			}
			offset = end;
		}
		g.fill(x, y, x + 1, y + height, edge);
	}

	private static void armorGuide(GuiGraphicsExtractor g, int x, int y, int w, int length) {
		for (int dx = 0; dx < length; dx++) {
			int dy = slope(dx + 2, w);
			g.fill(x + dx, y + dy, x + dx + 1, y + dy + 1, ARMOR_GUIDE);
			g.fill(x + dx, y + dy + 5, x + dx + 1, y + dy + 6, ARMOR_GUIDE);
		}
		for (int dx = 0; dx + 3 < length; dx += 6) {
			for (int row = 0; row < 4; row++) {
				int col = dx + row;
				int sy = y + slope(col + 2, w) + row + 1;
				g.fill(x + col, sy, x + col + 1, sy + 1, ARMOR_GUIDE);
			}
		}
	}

	private static int slope(int x, int w) {
		return x * 5 / w;
	}

	private static void stencil(GuiGraphicsExtractor g, int x, int y, int[] rows) {
		for (int row = 0; row < rows.length; row++) {
			for (int col = 0; col < 7; col++) {
				if ((rows[row] & (1 << (6 - col))) != 0) {
					g.fill(x + col, y + row, x + col + 1, y + row + 1, WHITE);
				}
			}
		}
	}

	private static void rightText(GuiGraphicsExtractor g, Font font, String text, int right, int y, int ink) {
		g.text(font, text, right - font.width(text), y, ink, true);
	}

	private static String amount(float value) {
		long tenths = Math.round(value * 10.0);
		if (tenths == 0 && value > 0) return "<0.1";
		return tenths % 10 == 0 ? Long.toString(tenths / 10) : tenths / 10 + "." + tenths % 10;
	}
}
