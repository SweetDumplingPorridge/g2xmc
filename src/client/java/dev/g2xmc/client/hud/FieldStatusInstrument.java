package dev.g2xmc.client.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The resource instrument: health, stamina and shield from the server snapshot. */
final class FieldStatusInstrument {
	static final int HEIGHT = 84;
	private static final int WHITE = 0xFFF2EBDD;
	private static final int EDGE = 0xFFD0D6D4;
	private static final int SHIELD_EDGE = 0xFF9AADB9;
	private static final int SHIELD_BG = 0x88445261;
	private static final int HP_BG = 0xC04D282D;
	private static final int HP_FILL = 0xD7864447;
	private static final int HP_CRITICAL = 0xEDAD384C;
	private static final int ARMOR_GUIDE = 0xCFD6B965;
	private static final int STAMINA_EDGE = 0xFF91A184;
	private static final int STAMINA_BG = 0xB13A4737;
	private static final int STAMINA_FILL = 0xC5759C63;
	private static final int[][] ICONS = {
		{0b0011100, 0b0010100, 0b0111110, 0b1100011, 0b1101011, 0b1100011, 0b0111110},
		{0b0011100, 0b0100010, 0b1001001, 0b1001101, 0b1000001, 0b0100010, 0b0011100},
		{0b1000001, 0b1000001, 0b0100010, 0b0100010, 0b0010100, 0b0010100, 0b0001000},
		{0b0111110, 0b1000001, 0b1000001, 0b1001001, 0b0101010, 0b0010100, 0b0001000}
	};

	private FieldStatusInstrument() {
	}

	static void render(GuiGraphicsExtractor g, Font font, int x, int y, int width,
			float health, float maxHealth, float staminaValue, float staminaMax, float shieldValue,
			String backpack, int minuteOfDay, boolean wide) {
		if (width < 52) return;
		int w = width - 3;
		renderReadouts(g, font, x, y, w, backpack, minuteOfDay, wide);
		int edgeX = x + w;
		int drop = wide ? 16 : 5;
		int endOffset = slope(w - 1, w, drop);
		// The clock icon is 11/13 px tall and starts at y+9; the shield's raised
		// crest rises 7 px above its baseline. Start the shield below the icon so the
		// 001/002/007/008 artwork cannot be covered by the shield track.
		int shieldY = y + (wide ? 29 : 22);
		int life = shieldY + (wide ? 14 : 17);
		int lifeHeight = wide ? 25 : 17;
		int staminaY = life + lifeHeight + (wide ? 1 : 4);
		int staminaHeight = wide ? 9 : 8;

		shieldTrack(g, x, shieldY, w, drop, wide);
		boolean shieldKnown = Float.isFinite(shieldValue) && shieldValue >= 0.0F;
		String shieldText = shieldKnown ? amount(shieldValue) : "—";
		if (wide) {
			rightText(g, font, shieldText, edgeX - 4, shieldY + endOffset - 3, WHITE);
		} else {
			g.text(font, "护盾 " + shieldText, x + 3, shieldY, WHITE, true);
		}

		boolean known = Float.isFinite(health) && Float.isFinite(maxHealth) && maxHealth > 0;
		float fraction = known ? Math.clamp(health / maxHealth, 0f, 1f) : 0f;
		int filled = (int) Math.ceil((w - 2) * fraction);
		rail(g, x, life, w, lifeHeight, drop, HP_BG, EDGE, filled,
				fraction <= 0.25f ? HP_CRITICAL : HP_FILL, lifeHeight / 2);
		// Static hatch locates the upper half of the health bar, not a live armor value.
		int guideHeight = wide ? 9 : 6;
		armorGuide(g, x + 2, life + 1, w, drop, w * 7 / 10, guideHeight);
		if (!wide) g.text(font, "生命", x + 3, life + 8, WHITE, true);
		String hp = known ? amount(Math.max(0, health)) + "/" + amount(maxHealth) : "—";
		if (font.width(hp) <= w - 25) {
			rightText(g, font, hp, edgeX - 4, life + endOffset + lifeHeight - 11, WHITE);
		}

		boolean staminaKnown = Float.isFinite(staminaValue) && Float.isFinite(staminaMax) && staminaMax > 0;
		float staminaFraction = staminaKnown ? Math.clamp(staminaValue / staminaMax, 0f, 1f) : 0f;
		int staminaFilled = (int) Math.ceil((w - 2) * staminaFraction);
		rail(g, x, staminaY, w, staminaHeight, drop, STAMINA_BG, STAMINA_EDGE, staminaFilled,
				STAMINA_FILL, staminaHeight / 2);
		String staminaText = staminaKnown ? amount(staminaValue) + "/" + amount(staminaMax) : "—";
		if (wide) {
			// Under the rail: the wide layout has room below the instrument face.
			rightText(g, font, staminaText, edgeX - 4, staminaY + staminaHeight + 2, WHITE);
		} else {
			g.text(font, "体力 " + staminaText, x + 3, staminaY, WHITE, true);
		}
		int rightTop = shieldY + shieldTop(w - 1, w, wide);
		int rightEnd = staminaY + endOffset + staminaHeight;
		g.fill(edgeX, rightTop, edgeX + 1, rightEnd, EDGE);
		g.fill(edgeX - 5, rightEnd - 1, edgeX + 1, rightEnd, STAMINA_EDGE);
	}

	private static final int[] READOUT_OFFSETS = {0, 64, 124, 184};

	private static void renderReadouts(GuiGraphicsExtractor g, Font font, int x, int y, int width,
			String backpack, int minuteOfDay, boolean wide) {
		// Preserve the observed relative spacing, leaving the final segment for the shield cap.
		String time = FieldHudArt.clockText(minuteOfDay);
		int area = wide ? width * 9 / 10 : width;
		int cell = area / 4;
		for (int i = 0; i < ICONS.length; i++) {
			int start = wide ? x + READOUT_OFFSETS[i] * (area - cell) / READOUT_OFFSETS[3]
					: x + width * (i == 0 ? 0 : i == 1 ? 3 : i == 2 ? 6 : 8) / 10;
			int room = wide ? cell : x + width * (i == 0 ? 3 : i == 1 ? 6 : i == 2 ? 8 : 10) / 10 - start;
			int center = start + room / 2;
			String value = i == 0 ? backpack : i == 1 ? time : "—";
			if (font.width(value) > room && i == 1 && time.length() == 5) {
				value = time.substring(0, 2) + "h";
			}
			if (font.width(value) > room) value = "—";
			g.text(font, value, center - font.width(value) / 2, y, WHITE, true);
			if (i == 1 && minuteOfDay >= 0) {
				FieldHudArt.clock(g, center, y + 9, minuteOfDay, wide);
			} else {
				stencil(g, center - 3, y + 10, ICONS[i]);
			}
		}
	}

	private static void shieldTrack(GuiGraphicsExtractor g, int x, int y, int w, int drop, boolean wide) {
		for (int from = 0; from < w; ) {
			int top = y + shieldTop(from, w, wide);
			int bottom = y + slope(from, w, drop) + 8;
			int to = from + 1;
			while (to < w && y + shieldTop(to, w, wide) == top
					&& y + slope(to, w, drop) + 8 == bottom) to++;
			g.fill(x + from, top, x + to, bottom, SHIELD_BG);
			g.fill(x + from, top, x + to, top + 1, SHIELD_EDGE);
			g.fill(x + from, bottom - 1, x + to, bottom, EDGE);
			if (from == 0) {
				g.fill(x, top, x + 1, bottom, SHIELD_EDGE);
			} else {
				int prevTop = y + shieldTop(from - 1, w, wide);
				int prevBottom = y + slope(from - 1, w, drop) + 8;
				g.fill(x + from, Math.min(top, prevTop), x + from + 1, Math.max(top, prevTop) + 1,
						SHIELD_EDGE);
				g.fill(x + from, Math.min(bottom, prevBottom) - 1, x + from + 1, bottom, EDGE);
			}
			from = to;
		}
	}

	private static int shieldTop(int offset, int w, boolean wide) {
		// A shallow dip through the thin rail, then a raised, flat cap at the outside edge.
		int bend = w * 2 / 3;
		int cap = w * 9 / 10;
		int dip = wide ? 4 : 2;
		int crest = wide ? -7 : -1;
		if (offset <= bend) return dip * offset / bend;
		if (offset >= cap) return crest;
		return dip + (crest - dip) * (offset - bend) / (cap - bend);
	}

	private static void rail(GuiGraphicsExtractor g, int x, int y, int w, int height, int drop, int bg, int edge,
			int filled, int fillColor, int fillInset) {
		for (int offset = 0; offset < w; ) {
			int dy = slope(offset, w, drop);
			int end = offset + 1;
			while (end < w && slope(end, w, drop) == dy) end++;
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

	private static void armorGuide(GuiGraphicsExtractor g, int x, int y, int w, int drop, int length, int height) {
		for (int dx = 0; dx < length; ) {
			int dy = slope(dx + 2, w, drop);
			int end = dx + 1;
			while (end < length && slope(end + 2, w, drop) == dy) end++;
			g.fill(x + dx, y + dy, x + end, y + dy + 1, ARMOR_GUIDE);
			g.fill(x + dx, y + dy + height - 1, x + end, y + dy + height, ARMOR_GUIDE);
			dx = end;
		}
		for (int row = 1; row < height - 1; row++) {
			for (int dx = row % 5; dx < length; dx += 5) {
				int hatch = y + slope(dx + 2, w, drop) + row;
				g.fill(x + dx, hatch, x + dx + 1, hatch + 1, ARMOR_GUIDE);
			}
		}
		int leftEnd = y + slope(2, w, drop);
		int rightEnd = y + slope(length + 1, w, drop);
		g.fill(x, leftEnd, x + 1, leftEnd + height, ARMOR_GUIDE);
		g.fill(x + length - 1, rightEnd, x + length, rightEnd + height, ARMOR_GUIDE);
	}

	private static int slope(int x, int w, int drop) {
		return x * drop / w;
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
