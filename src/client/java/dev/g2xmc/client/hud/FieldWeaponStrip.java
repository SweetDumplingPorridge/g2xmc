package dev.g2xmc.client.hud;

import java.util.Map;

import dev.g2xmc.G2xmc;
import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.combat.WeaponLoadout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Right-edge weapon readout, with a transient peek driven only by confirmed slot changes. */
final class FieldWeaponStrip {
	private static final int HOLD_TICKS = 46;
	private static final int RETRACT_TICKS = 8;
	private static final int WHITE = 0xFFF3F1E9;
	private static final int AMBER = 0xFFFFBB52;
	private static final int EDGE = 0xFF54616D;
	private static final int TAB = 0xB21B2230;
	private static final int PEEK = 0xD24D3217;

	// Original, symbolic weapon-class pixels, not thumbnails of specific weapons.
	private static final int[] MAIN = {
		0b00000011000000,
		0b11111111111110,
		0b11111111111000,
		0b11001110100000,
		0b00000100100000
	};
	private static final int[] SMG = {
		0b00011110000000,
		0b11111111110000,
		0b11111111110000,
		0b10001101000000,
		0b00001100000000
	};
	private static final int[] SHOTGUN = {
		0b00000000000000,
		0b00000001111111,
		0b11111111111111,
		0b11111111100000,
		0b11110000000000
	};
	private static final int[] CAMERA = {
		0b00001111100000,
		0b01111111111100,
		0b11111100111110,
		0b11111100111110,
		0b01111111111100
	};
	private static final int[] SIDEARM = {
		0b11111111110000,
		0b11111111110000,
		0b00011110000000,
		0b00011100000000,
		0b00111000000000
	};
	private static final int[] MELEE = {
		0b00000000000111,
		0b00000000011110,
		0b00000011111100,
		0b00111101110000,
		0b11110010000000
	};
	private static final int[] OTHER = {
		0b00001111100000,
		0b00011000110000,
		0b00110000011000,
		0b00011000110000,
		0b00001111100000
	};

	private static final Map<Identifier, int[]> WEAPON_ICONS = Map.of(
			G2xmc.id("ar"), MAIN, G2xmc.id("rf"), MAIN, G2xmc.id("lmg"), MAIN,
			G2xmc.id("smg"), SMG, G2xmc.id("shotgun"), SHOTGUN, G2xmc.id("camera"), CAMERA,
			G2xmc.id("light_pistol"), SIDEARM, G2xmc.id("pistol_heavy"), SIDEARM,
			G2xmc.id("revolve"), SIDEARM);

	private Object level;
	private Object player;
	private int slot = -1;
	private String name = "";
	private Identifier item;
	private int ticks;

	void clear() {
		level = null;
		player = null;
		slot = -1;
		name = "";
		item = null;
		ticks = 0;
	}

	/**
	 * Called even while F1 hides the HUD. Entering combat, changing level/player,
	 * fully holstering, and changing an item within one slot are not slot swaps.
	 */
	void tick(Object currentLevel, Object currentPlayer, int currentSlot, String currentName, Identifier currentItem) {
		if (currentLevel != level || currentPlayer != player) {
			clear();
			level = currentLevel;
			player = currentPlayer;
		}
		if (currentSlot < 0 || currentName.isEmpty()) {
			slot = -1;
			name = "";
			item = null;
			ticks = 0;
			return;
		}
		if (currentSlot != slot) {
			item = null;
			ticks = slot < 0 ? 0 : HOLD_TICKS + RETRACT_TICKS;
		} else if (!name.equals(currentName) || (item != null && currentItem != null && !item.equals(currentItem))) {
			ticks = 0;
		} else if (ticks > 0) {
			ticks--;
		}
		slot = currentSlot;
		name = currentName;
		if (currentItem != null) item = currentItem;
	}

	int extra(int activeSlot, String activeName, int max) {
		if (activeSlot != slot || !name.equals(activeName)) return 0;
		return max * Math.min(ticks, RETRACT_TICKS) / RETRACT_TICKS;
	}

	/** {@code right} is the right edge, not a left origin; callers pass a margin. */
	void render(GuiGraphicsExtractor g, Font font, int right, int height, int panelY, boolean wide) {
		int rowHeight = wide ? 18 : 13;
		int idleWidth = wide ? 29 : 26;
		int extend = wide ? 27 : right < 310 ? 8 : 16;
		int top = wide ? Math.max(5, Math.min(height * 39 / 100, panelY - WeaponLoadout.SIZE * rowHeight - 4))
				: Math.max(5, height * 31 / 100);
		int activeSlot = ClientCombat.activeSlot();
		for (int i = 0; i < WeaponLoadout.SIZE; i++) {
			String label = ClientCombat.name(i);
			if (label.isEmpty()) continue;
			boolean selected = i == activeSlot;
			int extra = selected ? extra(i, label, extend) : 0;
			boolean peek = extra > 0;
			int left = right - idleWidth - extra;
			int y = top + i * rowHeight;
			// Flush right edge, with a tiny cut-away at the left end.
			g.fill(left + 2, y, right, y + rowHeight - 2, peek ? PEEK : TAB);
			g.fill(left, y + 2, left + 2, y + rowHeight - 3, peek ? PEEK : TAB);
			g.fill(left + 2, y, right, y + 1, peek ? AMBER : EDGE);
			if (selected) g.fill(right - 1, y + 1, right, y + rowHeight - 2, AMBER);
			int iconColour = peek ? AMBER : WHITE;
			int[] icon = icon(i, ClientCombat.weaponVisual(i));
			drawIcon(g, left + 4, y + (rowHeight - 7) / 2, icon, iconColour);
			g.text(font, Integer.toString(i + 1), right - (wide ? 8 : 7),
					y + (rowHeight - 11) / 2, iconColour, true);
		}
	}

	private static int[] icon(int slot, Identifier weapon) {
		if (slot == WeaponLoadout.MELEE) return MELEE;
		if (weapon != null) {
			int[] icon = WEAPON_ICONS.get(weapon);
			if (icon != null) return icon;
		}
		if (ClientCombat.capacity(slot) <= 0) return OTHER;
		return slot == WeaponLoadout.SIDEARM ? SIDEARM : MAIN;
	}

	private static void drawIcon(GuiGraphicsExtractor g, int x, int y, int[] rows, int color) {
		var pixels = new HudQuads(32);
		for (int row = 0; row < rows.length; row++) {
			int bits = rows[row];
			for (int start = 0; start < 14; ) {
				if ((bits & (1 << (13 - start))) == 0) {
					start++;
					continue;
				}
				int end = start + 1;
				while (end < 14 && (bits & (1 << (13 - end))) != 0) end++;
				pixels.fill(x + start, y + row, x + end, y + row + 1, color);
				start = end;
			}
		}
		pixels.submit(g);
	}
}
