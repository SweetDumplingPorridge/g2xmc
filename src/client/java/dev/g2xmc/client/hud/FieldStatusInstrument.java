package dev.g2xmc.client.hud;

import dev.g2xmc.hud.FieldHudLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The resource instrument: health, absorption, hunger, stamina and shield from the server snapshot. */
final class FieldStatusInstrument {
	static final int HEIGHT = 113;
	private static final int WHITE = 0xFFF2EBDD;
	private static final int EDGE = 0xFFD0D6D4;
	private static final int SHIELD_EDGE = 0xFF9AADB9;
	private static final int SHIELD_BG = 0x9A1B3941;
	private static final int HP_BG = 0xB3331219;
	private static final int HP_FILL = 0xC0612A32;
	private static final int HP_CRITICAL = 0xEDAD384C;
	private static final int ARMOR_GUIDE = 0xCFD6B965;
	private static final int STAMINA_EDGE = 0xFF91A184;
	private static final int STAMINA_BG = 0xB13A4737;
	private static final int STAMINA_FILL = 0xC5759C63;
	private static final int HUNGER_EDGE = 0xFFB58A62;
	private static final int HUNGER_BG = 0xB1453527;
	private static final int HUNGER_FILL = 0xC7C28A4E;
	private static final int HUNGER_CRITICAL = 0xEDC46A3B;
	private static final int ABSORB_FILL = 0xD8D6AF57;
	private static final int ABSORB_TEXT = 0xFFFFE08A;
	private static final int POISON = 0xFF7CCF7A;
	private static final int WITHER = 0xFFB68AB8;
	private static final int[][] ICONS = {
		{0b0011100, 0b0010100, 0b0111110, 0b1100011, 0b1101011, 0b1100011, 0b0111110},
		{0b0011100, 0b0100010, 0b1001001, 0b1001101, 0b1000001, 0b0100010, 0b0011100},
		{0b1000001, 0b1000001, 0b0100010, 0b0100010, 0b0010100, 0b0010100, 0b0001000},
		{0b0111110, 0b1000001, 0b1000001, 0b1001001, 0b0101010, 0b0010100, 0b0001000}
	};

	private FieldStatusInstrument() {
	}

	record Vitals(float health, float maxHealth, float absorption, boolean poison, boolean wither) {
	}

	record Hunger(float food, float saturation, boolean hungerEffect) {
	}

	static void render(GuiGraphicsExtractor g, Font font, int x, int y, int width,
			Vitals vitals, float staminaValue, float staminaMax,
			boolean shieldEnabled, float shieldValue, Hunger hunger,
			String backpack, int minuteOfDay, boolean wide) {
		if (width < 52) {
			return;
		}
		int w = width - 3;
		int drop = FieldHudLayout.drop(wide);
		int endOffset = FieldHudLayout.slope(w - 1, w, drop);
		FieldHudLayout.Instrument layout = FieldHudLayout.instrument(y, wide, shieldEnabled);
		renderReadouts(g, font, x, y, w, backpack, minuteOfDay, wide);
		int edgeX = x + w;

		if (shieldEnabled) {
			int shieldY = layout.shieldY();
			shieldTrack(g, x, shieldY, w, drop, wide);
			boolean shieldKnown = Float.isFinite(shieldValue) && shieldValue >= 0.0F;
			String shieldText = !shieldKnown ? "—" : shieldValue <= 0.0F ? "回充" : amount(shieldValue);
			if (wide) {
				rightText(g, font, shieldText, edgeX - 4, shieldY + endOffset - 3, WHITE);
			} else {
				g.text(font, fit(font, "护盾 " + shieldText, w - 4), x + 3, shieldY, WHITE, true);
			}
		}

		int life = layout.lifeY();
		int lifeHeight = layout.lifeHeight();
		float health = vitals.health();
		float maxHealth = vitals.maxHealth();
		boolean known = Float.isFinite(health) && Float.isFinite(maxHealth) && maxHealth > 0;
		float fraction = known ? Math.clamp(health / maxHealth, 0f, 1f) : 0f;
		int filled = (int) Math.ceil((w - 2) * fraction);
		rail(g, x, life, w, lifeHeight, drop, HP_BG, EDGE, filled,
				fraction <= 0.25f ? HP_CRITICAL : HP_FILL, lifeHeight / 2);
		float absorption = Float.isFinite(vitals.absorption()) ? Math.max(0f, vitals.absorption()) : 0f;
		if (absorption > 0f && maxHealth > 0f) {
			int absorbFilled = (int) Math.ceil((w - 2) * Math.clamp(absorption / maxHealth, 0f, 1f));
			railFill(g, x, life, w, lifeHeight, drop, filled + 1,
					Math.min(w - 1, filled + 1 + absorbFilled), lifeHeight / 2, ABSORB_FILL);
		}
		int guideHeight = wide ? 9 : 6;
		armorGuide(g, x + 2, life + 1, w, drop, w * 7 / 10, guideHeight);
		if (!wide) {
			g.text(font, "生命", x + 3, life + 8, WHITE, true);
		}
		renderEffectBars(g, x, life, lifeHeight, wide, vitals);
		renderHealthReadout(g, font, life, w, lifeHeight, drop, edgeX, vitals, known, health, maxHealth, absorption);

		boolean staminaKnown = Float.isFinite(staminaValue) && Float.isFinite(staminaMax) && staminaMax > 0;
		float staminaFraction = staminaKnown ? Math.clamp(staminaValue / staminaMax, 0f, 1f) : 0f;
		int staminaY = layout.staminaY();
		int staminaHeight = layout.staminaHeight();
		int staminaFilled = (int) Math.ceil((w - 2) * staminaFraction);
		rail(g, x, staminaY, w, staminaHeight, drop, STAMINA_BG, STAMINA_EDGE, staminaFilled,
				STAMINA_FILL, staminaHeight / 2);
		String staminaText = staminaKnown ? amount(staminaValue) + "/" + amount(staminaMax) : "—";
		if (wide) {
			g.text(font, "体力 " + staminaText, x + 4, staminaY + 1, WHITE, true);
		} else {
			g.text(font, fit(font, "体力 " + staminaText, w - 4), x + 3, staminaY, WHITE, true);
		}

		int hungerY = layout.hungerY();
		int hungerHeight = layout.hungerHeight();
		float food = Math.clamp(hunger.food(), 0f, 20f);
		float foodFraction = food / 20.0f;
		int foodFilled = (int) Math.ceil((w - 2) * foodFraction);
		rail(g, x, hungerY, w, hungerHeight, drop, HUNGER_BG, HUNGER_EDGE, foodFilled,
				food <= 6 ? HUNGER_CRITICAL : HUNGER_FILL, Math.max(1, hungerHeight / 2 - 1));
		String hungerText = "饥饿 " + amount(food) + "/20";
		if (hunger.hungerEffect()) {
			hungerText += wide ? " 饥饿效果" : " 饥";
		} else if (wide && hunger.saturation() > 0f) {
			hungerText += " 饱和" + amount(hunger.saturation());
		}
		if (wide) {
			rightText(g, font, fit(font, hungerText, w - 8), edgeX - 4,
					hungerY + endOffset + hungerHeight - 10, WHITE);
		} else {
			g.text(font, fit(font, hungerText, w - 4), x + 3, hungerY, WHITE, true);
		}

		int topY = shieldEnabled ? layout.shieldY() + shieldTop(w - 1, w, wide) : life;
		int rightEnd = hungerY + endOffset + hungerHeight;
		g.fill(edgeX, topY, edgeX + 1, rightEnd, EDGE);
		g.fill(edgeX - 5, rightEnd - 1, edgeX + 1, rightEnd, STAMINA_EDGE);
	}

	private static void renderHealthReadout(GuiGraphicsExtractor g, Font font, int life, int w,
			int lifeHeight, int drop, int edgeX, Vitals vitals, boolean known,
			float health, float maxHealth, float absorption) {
		String hp = known ? amount(Math.max(0f, health)) + "/" + amount(maxHealth) : "—";
		String abs = absorption > 0f ? "+" + amount(absorption) : "";
		int yText = life + FieldHudLayout.slope(w - 1, w, drop) + lifeHeight - 11;
		int right = edgeX - 4;
		int hpWidth = font.width(hp);
		int absWidth = abs.isEmpty() ? 0 : font.width(abs);
		int poisonWidth = vitals.poison() ? font.width("毒") : 0;
		int witherWidth = vitals.wither() ? font.width("凋") : 0;
		int total = hpWidth
				+ (absWidth > 0 ? absWidth + 3 : 0)
				+ (poisonWidth > 0 ? poisonWidth + 3 : 0)
				+ (witherWidth > 0 ? witherWidth + (poisonWidth > 0 ? 2 : 3) : 0);
		int limit = Math.max(0, w - 25);
		if (total <= limit) {
			int cursor = right - total;
			g.text(font, hp, cursor, yText, WHITE, true);
			cursor += hpWidth;
			if (absWidth > 0) {
				cursor += 3;
				g.text(font, abs, cursor, yText, ABSORB_TEXT, true);
				cursor += absWidth;
			}
			if (poisonWidth > 0) {
				cursor += 3;
				g.text(font, "毒", cursor, yText, POISON, true);
				cursor += poisonWidth;
			}
			if (witherWidth > 0) {
				cursor += poisonWidth > 0 ? 2 : 3;
				g.text(font, "凋", cursor, yText, WITHER, true);
			}
		} else if (hpWidth <= limit) {
			g.text(font, hp, right - hpWidth, yText, WHITE, true);
			if (absWidth > 0 && hpWidth + absWidth + 3 <= limit) {
				g.text(font, abs, right - hpWidth - 3 - absWidth, yText, ABSORB_TEXT, true);
			}
		} else if (absWidth > 0 && absWidth <= w) {
			g.text(font, abs, right - absWidth, yText, ABSORB_TEXT, true);
		}
	}

	private static void renderEffectBars(GuiGraphicsExtractor g, int x, int life, int lifeHeight,
			boolean wide, Vitals vitals) {
		int y = life + 1;
		int height = wide ? Math.max(3, lifeHeight - 8) : 3;
		int cursor = x + 2;
		if (vitals.poison()) {
			g.fill(cursor, y, cursor + 2, y + height, POISON);
			cursor += 4;
		}
		if (vitals.wither()) {
			g.fill(cursor, y, cursor + 2, y + height, WITHER);
		}
	}

	private static final int[] READOUT_OFFSETS = {0, 64, 124, 184};

	private static void renderReadouts(GuiGraphicsExtractor g, Font font, int x, int y, int width,
			String backpack, int minuteOfDay, boolean wide) {
		String time = FieldHudArt.clockText(minuteOfDay);
		int area = wide ? width * 9 / 10 : width;
		int cell = area / 4;
		for (int i = 0; i < ICONS.length; i++) {
			int start = wide ? x + READOUT_OFFSETS[i] * (area - cell) / READOUT_OFFSETS[3]
					: x + width * (i == 0 ? 0 : i == 1 ? 3 : i == 2 ? 6 : 8) / 10;
			int room = wide ? cell : x + width * (i == 0 ? 3 : i == 1 ? 6 : i == 2 ? 8 : 10) / 10 - start;
			int center = start + room / 2;
			String value = switch (i) {
				case 0 -> backpack;
				case 1 -> time;
				case 2 -> dev.g2xmc.client.ClientCombat.shieldEnabled() ? dev.g2xmc.client.ClientCombat.arc() + "°" : "—";
				default -> dev.g2xmc.client.ClientCombat.shieldEnabled() ? dev.g2xmc.client.ClientCombat.shieldPercent() + "%" : "—";
			};
			if (font.width(value) > room && i == 1 && time.length() == 5) {
				value = time.substring(0, 2) + "h";
			}
			if (font.width(value) > room) {
				value = "—";
			}
			g.text(font, value, center - font.width(value) / 2, y, WHITE, true);
			if (i == 1 && minuteOfDay >= 0) {
				FieldHudArt.clock(g, center, y + 9, minuteOfDay, wide);
			} else {
				stencil(g, center - 3, y + 10, ICONS[i]);
			}
		}
	}

	private static void shieldTrack(GuiGraphicsExtractor g, int x, int y, int w, int drop, boolean wide) {
		var pixels = new HudQuads(160);
		for (int from = 0; from < w; ) {
			int top = y + shieldTop(from, w, wide);
			int bottom = y + slope(from, w, drop) + 8;
			int to = from + 1;
			while (to < w && y + shieldTop(to, w, wide) == top
					&& y + slope(to, w, drop) + 8 == bottom) {
				to++;
			}
			pixels.fill(x + from, top, x + to, bottom, SHIELD_BG);
			int edge = Math.min(to, w * dev.g2xmc.client.ClientCombat.shieldPercent() / 100);
			if (from < edge) pixels.fill(x + from, top + 1, x + edge, bottom - 1, 0x964E9696);
			pixels.fill(x + from, top, x + to, top + 1, SHIELD_EDGE);
			pixels.fill(x + from, bottom - 1, x + to, bottom, EDGE);
			if (from == 0) {
				pixels.fill(x, top, x + 1, bottom, SHIELD_EDGE);
			} else {
				int prevTop = y + shieldTop(from - 1, w, wide);
				int prevBottom = y + slope(from - 1, w, drop) + 8;
				pixels.fill(x + from, Math.min(top, prevTop), x + from + 1, Math.max(top, prevTop) + 1,
						SHIELD_EDGE);
				pixels.fill(x + from, Math.min(bottom, prevBottom) - 1, x + from + 1, bottom, EDGE);
			}
			from = to;
		}
		pixels.submit(g);
	}

	private static int shieldTop(int offset, int w, boolean wide) {
		int bend = w * 2 / 3;
		int cap = w * 9 / 10;
		int dip = wide ? 4 : 2;
		int crest = wide ? -7 : -1;
		if (offset <= bend) {
			return dip * offset / bend;
		}
		if (offset >= cap) {
			return crest;
		}
		return dip + (crest - dip) * (offset - bend) / (cap - bend);
	}

	private static void rail(GuiGraphicsExtractor g, int x, int y, int w, int height, int drop, int bg, int edge,
			int filled, int fillColor, int fillInset) {
		var pixels = new HudQuads(96);
		for (int offset = 0; offset < w; ) {
			int dy = slope(offset, w, drop);
			int end = offset + 1;
			while (end < w && slope(end, w, drop) == dy) {
				end++;
			}
			pixels.fill(x + offset, y + dy, x + end, y + dy + height, bg);
			int from = Math.max(1, offset);
			int to = Math.min(end, filled + 1);
			if (from < to) {
				pixels.fill(x + from, y + dy + fillInset, x + to, y + dy + height - 1, fillColor);
			}
			pixels.fill(x + offset, y + dy, x + end, y + dy + 1, edge);
			pixels.fill(x + offset, y + dy + height - 1, x + end, y + dy + height, edge);
			if (offset > 0) {
				pixels.fill(x + offset, y + dy - 1, x + offset + 1, y + dy + 1, edge);
				pixels.fill(x + offset, y + dy + height - 2, x + offset + 1, y + dy + height, edge);
			}
			offset = end;
		}
		pixels.fill(x, y, x + 1, y + height, edge);
		pixels.submit(g);
	}

	private static void railFill(GuiGraphicsExtractor g, int x, int y, int w, int height, int drop,
			int fromOffset, int toOffset, int fillInset, int fillColor) {
		var pixels = new HudQuads(20);
		int start = Math.max(1, fromOffset);
		int limit = Math.min(w, toOffset);
		for (int offset = start; offset < limit; ) {
			int dy = slope(offset, w, drop);
			int end = offset + 1;
			while (end < limit && slope(end, w, drop) == dy) {
				end++;
			}
			pixels.fill(x + offset, y + dy + fillInset, x + end, y + dy + height - 1, fillColor);
			offset = end;
		}
		pixels.submit(g);
	}

	private static void armorGuide(GuiGraphicsExtractor g, int x, int y, int w, int drop, int length, int height) {
		var pixels = new HudQuads(420);
		for (int dx = 0; dx < length; ) {
			int dy = slope(dx + 2, w, drop);
			int end = dx + 1;
			while (end < length && slope(end + 2, w, drop) == dy) {
				end++;
			}
			pixels.fill(x + dx, y + dy, x + end, y + dy + 1, ARMOR_GUIDE);
			pixels.fill(x + dx, y + dy + height - 1, x + end, y + dy + height, ARMOR_GUIDE);
			dx = end;
		}
		for (int row = 1; row < height - 1; row++) {
			for (int dx = row % 5; dx < length; dx += 5) {
				int hatch = y + slope(dx + 2, w, drop) + row;
				pixels.fill(x + dx, hatch, x + dx + 1, hatch + 1, ARMOR_GUIDE);
			}
		}
		int leftEnd = y + slope(2, w, drop);
		int rightEnd = y + slope(length + 1, w, drop);
		pixels.fill(x, leftEnd, x + 1, leftEnd + height, ARMOR_GUIDE);
		pixels.fill(x + length - 1, rightEnd, x + length, rightEnd + height, ARMOR_GUIDE);
		pixels.submit(g);
	}

	private static int slope(int x, int w, int drop) {
		return FieldHudLayout.slope(x, w, drop);
	}

	private static void stencil(GuiGraphicsExtractor g, int x, int y, int[] rows) {
		var pixels = new HudQuads(28);
		for (int row = 0; row < rows.length; row++) {
			for (int col = 0; col < 7; col++) {
				if ((rows[row] & (1 << (6 - col))) != 0) {
					pixels.fill(x + col, y + row, x + col + 1, y + row + 1, WHITE);
				}
			}
		}
		pixels.submit(g);
	}

	private static void rightText(GuiGraphicsExtractor g, Font font, String text, int right, int y, int ink) {
		g.text(font, text, right - font.width(text), y, ink, true);
	}

	private static String fit(Font font, String label, int width) {
		if (width <= 0) {
			return "";
		}
		if (font.width(label) <= width) {
			return label;
		}
		String ellipsis = "…";
		if (width < font.width(ellipsis)) {
			return "";
		}
		int cut = label.length();
		do {
			cut = label.offsetByCodePoints(cut, -1);
		} while (cut > 0 && font.width(label.substring(0, cut) + ellipsis) > width);
		return label.substring(0, cut) + ellipsis;
	}

	private static String amount(float value) {
		long tenths = Math.round(value * 10.0);
		if (tenths == 0 && value > 0) {
			return "<0.1";
		}
		return tenths % 10 == 0 ? Long.toString(tenths / 10) : tenths / 10 + "." + tenths % 10;
	}
}
