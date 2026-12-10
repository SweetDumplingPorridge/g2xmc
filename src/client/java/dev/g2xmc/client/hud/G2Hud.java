package dev.g2xmc.client.hud;

import dev.g2xmc.character.Characters;
import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.client.ClientProfile;
import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.combat.GunItem;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.skill.Skills;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Ammo counter, combat-mode weapon line and skill cooldowns.
 *
 * <p>Reads only client-visible state: the held stack's magazine component, the
 * server-pushed weapon slots and a client mirror of cooldowns.
 */
public final class G2Hud implements HudElement {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int EMPTY = 0xFFFF6060;
	private static final int READY = 0xFF7CFC9A;
	private static final int COOLING = 0xFF9A9A9A;
	private static final int INK = 0xFFE8E4D1;
	private static final int DIM = 0xFFB7BCCE;
	private static final int GOLD = 0xFFD6AF57;
	private static final int MINT = 0xFF76B6B4;
	private static final int RED = 0xFFC86566;
	private static final int PLATE = 0xAC111822;
	private static final int INSET = 0xFF263544;
	private static final int EDGE = 0xFF7C8996;
	// Original 3x5 pixel numerals and field-operator insignia, drawn on the GUI grid.
	private static final int[] DIGITS = {
		0b111_101_101_101_111, 0b010_110_010_010_111, 0b111_001_111_100_111,
		0b111_001_111_001_111, 0b101_101_111_001_001, 0b111_100_111_001_111,
		0b111_100_111_101_111, 0b111_001_010_010_010, 0b111_101_111_101_111,
		0b111_101_111_001_111
	};
	private static final String[] OPERATOR = {
		"       ###   ", "      #####  ", "     ####### ", "    #########",
		"    ##  # ## ", "    ###  ####", "     ######  ", "       ###   ",
		"     ## ###  ", "    #### ####", "  ##### ## ##", " ###### ##  #",
		"######  ##   ", "  ###   #    "
	};

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null) {
			return;
		}
		Font font = minecraft.font;
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();

		if (ClientCombat.isActive() && CombatHandPolicy.isManagedPlayer(minecraft.player)) {
			String id = ClientProfile.active();
			Characters.Def operator = Characters.exists(id) ? Characters.of(id) : null;
			renderCombat(graphics, font, width, height, operator,
					minecraft.player.getHealth(), minecraft.player.getMaxHealth(),
					minecraft.options.getCameraType().isFirstPerson(), inventoryReadout(minecraft.player.getInventory()),
					worldClock(minecraft.level));
		} else {
			renderAmmo(graphics, font, minecraft.player.getMainHandItem(), width, height);
			renderSkills(graphics, font, height);
		}
	}

	private void renderAmmo(GuiGraphicsExtractor graphics, Font font, ItemStack held, int width, int height) {
		if (!(held.getItem() instanceof GunItem gun)) {
			return;
		}
		int rounds = held.getOrDefault(G2Components.MAGAZINE, 0);
		String text = rounds + " / " + gun.magazine();
		int color = rounds == 0 ? EMPTY : WHITE;
		graphics.text(font, text, width - 12 - font.width(text), height - 52, color, true);
	}

	/** Minecraft's 36 carried slots, excluding equipment and offhand; not a camp storage counter. */
	private static String inventoryReadout(Inventory inventory) {
		int occupied = 0;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			if (!inventory.getItem(i).isEmpty()) occupied++;
		}
		return occupied + "/" + Inventory.INVENTORY_SIZE;
	}

	/** Local Overworld sky clock. Do not imply a day/night clock exists in other dimensions. */
	private static String worldClock(Level level) {
		if (!Level.OVERWORLD.equals(level.dimension())) return "—";
		int minuteOfDay = (int) ((Math.floorMod(level.getDefaultClockTime(), 24000L) + 6000L)
				% 24000L * 60L / 1000L);
		return twoDigits(minuteOfDay / 60) + ":" + twoDigits(minuteOfDay % 60);
	}

	private static String twoDigits(int n) {
		return n < 10 ? "0" + n : Integer.toString(n);
	}

	/** Uses combat sync for weapons and vanilla client HP, not an inferred combat-resource pool. */
	private static void renderCombat(GuiGraphicsExtractor g, Font font, int width, int height,
			Characters.Def operator, float health, float maxHealth, boolean firstPerson,
			String backpack, String time) {
		if (width < 142 || height < 145) {
			return;
		}
		boolean split = width >= 310;
		boolean wide = width >= 520 && height >= 240;
		boolean sideSlots = width >= 430;
		boolean showDial = firstPerson && width >= 310 && height >= 160;
		int margin = 10;
		int panelWidth = wide ? Math.clamp(width * 31 / 100, 181, 274)
				: Math.min(202, split ? width / 2 - 20 : width - 2 * margin);
		int x = width - (wide ? width / 20 : margin) - panelWidth;
		// The original range shot places the cluster inside the right viewport edge
		// and above the central arc. Keep the compact arrangement in short windows.
		int y = wide ? Math.min(height * 54 / 100, height - 103)
				: Math.max(split ? 7 : 26, height - 137);
		int dialBaseline = wide ? height * 83 / 100 : height - 53;

		if (wide) {
			renderBridge(g, width, dialBaseline, showDial);
		}
		String name = operator == null ? "—" : operator.display();
		if (split) {
			int portraitY = wide ? height * 65 / 100 - 3 : y + 21;
			renderOperator(g, font, operator, name, wide ? width * 4 / 100 : margin, portraitY, wide);
		} else {
			int half = (panelWidth - 12) / 2;
			g.text(font, fit(font, name, panelWidth - 10), x + 5, y - 25, INK, true);
			skillLine(g, font, operator, 0, x + 5, y - 13, half - 2);
			skillLine(g, font, operator, 1, x + 5 + half, y - 13, half - 2);
		}

		int slot = ClientCombat.activeSlot();
		String weapon = ClientCombat.name(slot);
		boolean drawn = slot >= 0 && !weapon.isEmpty();
		boolean equipped = ClientCombat.firstWeapon() >= 0;
		int capacity = drawn ? ClientCombat.capacity(slot) : 0;
		int rounds = drawn ? Math.max(0, ClientCombat.magazines(slot)) : 0;
		String mode = !drawn ? (equipped ? "收起" : "无装备") : ClientCombat.isAiming() ? "瞄准" : "战斗";
		int accent = !drawn ? EDGE : capacity > 0 && rounds == 0 ? RED : GOLD;
		g.text(font, "战术 / " + mode, x, y, accent == EDGE ? DIM : accent, true);
		String title = drawn ? weapon : equipped ? "武器已收起" : "武器槽为空";
		g.text(font, fit(font, title, panelWidth - 3), x, y + 11, INK, true);

		// Ammunition stays outside the resource frame, like a separate instrument dial.
		int ammoX = x + 1;
		if (capacity > 0) {
			int ammoColour = rounds == 0 ? EMPTY : INK;
			String digits = Integer.toString(rounds);
			if (digits.length() <= 3 && panelWidth >= 128) {
				pixelNumber(g, digits, ammoX + 1, y + 26, ammoColour, 3);
			} else if (digits.length() <= 4) {
				pixelNumber(g, digits, ammoX + 1, y + 29, ammoColour, 2);
			} else {
				g.text(font, fit(font, digits, 34), ammoX, y + 28, ammoColour, true);
			}
			g.fill(ammoX, y + 43, ammoX + 32, y + 44, EDGE);
			g.text(font, fit(font, "上限 " + capacity, 36), ammoX, y + 47, DIM, true);
			g.text(font, ClientCombat.isAutomatic(slot) ? "AUTO" : "SEMI", ammoX, y + 58, DIM, true);
		} else {
			String status = !drawn ? "—" : slot == WeaponLoadout.MELEE ? "近战" : "—";
			g.text(font, status, ammoX, y + 32, DIM, true);
		}

		int railX = x + (panelWidth >= 128 ? 42 : 34);
		int railWidth = panelWidth - (railX - x) - 1 - (sideSlots ? 17 : 0);
		int railY = y + 20;
		int right = railX + railWidth;
		FieldStatusInstrument.render(g, font, railX, railY, railWidth, health, maxHealth, backpack, time, wide);

		for (int i = 0; i < WeaponLoadout.SIZE; i++) {
			boolean filled = !ClientCombat.name(i).isEmpty();
			boolean selected = drawn && i == slot;
			int tabX = sideSlots ? right + 3 : x + i * 17;
			int tabY = sideSlots ? railY + 25 + i * 11 : railY + FieldStatusInstrument.HEIGHT + 1;
			g.fill(tabX, tabY + 1, tabX + 13, tabY + 10, selected ? GOLD : PLATE);
			g.fill(tabX + 2, tabY, tabX + 13, tabY + 1, selected ? GOLD : INSET);
			String label = i == WeaponLoadout.SIDEARM ? "副" : i == WeaponLoadout.MELEE ? "近" : Integer.toString(i + 1);
			g.text(font, label, tabX + 2, tabY + 1, selected ? 0xFF111822 : filled ? INK : EDGE, false);
		}
		if (showDial) {
			renderSkillDial(g, font, operator, width / 2, dialBaseline);
		}
	}

	private static void renderSkillDial(GuiGraphicsExtractor g, Font font, Characters.Def operator,
			int center, int baseline) {
		int best = -1;
		int time = 0;
		if (operator != null) {
			for (int i = 0; i < Math.min(2, operator.skills().size()); i++) {
				String id = operator.skills().get(i);
				if (!ClientProfile.isUnlocked(id)) continue;
				int seconds = SkillCooldownState.remainingSeconds(id);
				if (best < 0 || seconds > time) {
					best = i;
					time = seconds;
				}
			}
		}
		if (best < 0) {
			FieldSkillDial.render(g, font, center, baseline, Double.NaN, "—");
		} else {
			String key = best == 0 ? "R" : "V";
			FieldSkillDial.render(g, font, center, baseline,
					SkillCooldownState.readyFraction(operator.skills().get(best)),
					time > 0 ? time + "s" : key);
		}
	}

	private static void renderOperator(GuiGraphicsExtractor g, Font font, Characters.Def operator,
			String name, int x, int y, boolean wide) {
		int scale = wide ? 4 : 2;
		int end = wide ? 65 : 36;
		int foot = wide ? 65 : 37;
		silhouette(g, x + 1, y + 3, scale);
		// The elbow beside the portrait is separated from its rising name guide.
		for (int col = 0; col < end; col++) {
			int edgeY = y + foot - col * col * (wide ? 35 : 16) / (end * end);
			g.fill(x + col, edgeY, x + col + 1, edgeY + 1, EDGE);
		}
		g.fill(x + end, y + 3, x + end + 1, y + foot - (wide ? 41 : 13), EDGE);
		g.fill(x + end + 1, y + 3, x + end + (wide ? 7 : 4), y + 4, EDGE);
		g.text(font, fit(font, name, 107), x + 3, y + foot + 8, INK, true);
		for (int col = 0; col < end + 9; col++) {
			int line = y + foot + 5 - col * (wide ? 14 : 4) / (end + 9);
			g.fill(x + 1 + col, line, x + 2 + col, line + 1, EDGE);
		}
		int skills = x + end + 9;
		skillLine(g, font, operator, 0, skills, y + 11, 77);
		skillLine(g, font, operator, 1, skills, y + 24, 77);
	}

	/** Faint curved sight line only, without any resource semantics. */
	private static void renderBridge(GuiGraphicsExtractor g, int width, int y, boolean leaveDialGap) {
		int center = width / 2;
		int span = width / 3;
		int gap = FieldSkillDial.RADIUS + 5;
		if (leaveDialGap) {
			renderBridgeSegment(g, center, y, span, -span, -gap);
			renderBridgeSegment(g, center, y, span, gap, span);
		} else {
			renderBridgeSegment(g, center, y, span, -span, span);
		}
	}

	private static void renderBridgeSegment(GuiGraphicsExtractor g, int cx, int y, int span, int from, int to) {
		for (int dx = from; dx < to; ) {
			int sy = y + bridgeDrop(dx, span);
			int end = dx + 1;
			while (end < to && y + bridgeDrop(end, span) == sy) end++;
			g.fill(cx + dx, sy, cx + end, sy + 1, 0x7794A5AF);
			dx = end;
		}
	}

	private static int bridgeDrop(int dx, int span) {
		double t = (double) dx / span;
		return (int) (t * t * 22);
	}

	private static void silhouette(GuiGraphicsExtractor g, int x, int y, int scale) {
		for (int row = 0; row < OPERATOR.length; row++) {
			for (int col = 0; col < OPERATOR[row].length(); col++) {
				if (OPERATOR[row].charAt(col) == '#') {
					g.fill(x + scale * col, y + scale * row, x + scale * (col + 1),
							y + scale * (row + 1), INK);
				}
			}
		}
	}

	private static void pixelNumber(GuiGraphicsExtractor g, String digits, int x, int y, int color, int scale) {
		for (int i = 0; i < digits.length(); i++) {
			int glyph = DIGITS[digits.charAt(i) - '0'];
			for (int row = 0; row < 5; row++) {
				for (int col = 0; col < 3; col++) {
					if ((glyph & (1 << (14 - row * 3 - col))) != 0) {
						int px = x + i * (scale * 3 + 2) + col * scale + (4 - row) / 2;
						g.fill(px, y + row * scale, px + scale, y + row * scale + scale, color);
					}
				}
			}
		}
	}

	private static void skillLine(GuiGraphicsExtractor g, Font font, Characters.Def character, int slot,
			int x, int y, int maxWidth) {
		if (character == null || slot >= character.skills().size()) {
			return;
		}
		String id = character.skills().get(slot);
		Skills.Def skill = Skills.of(id);
		if (skill == null) {
			return;
		}
		boolean unlocked = ClientProfile.isUnlocked(id);
		int seconds = SkillCooldownState.remainingSeconds(id);
		String state = !unlocked ? "锁" : seconds > 0 ? seconds + "s" : "就绪";
		int color = !unlocked ? DIM : seconds > 0 ? GOLD : MINT;
		int stateWidth = font.width(state);
		String key = slot == 0 ? "R " : "V ";
		g.fill(x, y + 2, x + 2, y + 7, color);
		g.text(font, fit(font, key + skill.name(), maxWidth - stateWidth - 9), x + 5, y, DIM, false);
		g.text(font, state, x + maxWidth - stateWidth, y, color, false);
	}

	private static String fit(Font font, String label, int width) {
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

	private void renderSkills(GuiGraphicsExtractor graphics, Font font, int height) {
		Characters.Def character = Characters.of(ClientProfile.active());
		int y = height - 52;

		for (int i = 0; i < character.skills().size(); i++) {
			String id = character.skills().get(i);
			Skills.Def def = Skills.of(id);
			if (def == null) {
				continue;
			}
			int remaining = SkillCooldownState.remainingSeconds(id);
			boolean unlocked = ClientProfile.isUnlocked(id);
			String key = i == 0 ? "R" : "V";
			String text;
			int color;
			if (!unlocked) {
				text = key + " " + def.name() + "  (锁定)";
				color = COOLING;
			} else if (remaining > 0) {
				text = key + " " + def.name() + "  " + remaining + "s";
				color = COOLING;
			} else {
				text = key + " " + def.name();
				color = READY;
			}
			graphics.text(font, text, 10, y - i * 11, color, true);
		}
	}
}
