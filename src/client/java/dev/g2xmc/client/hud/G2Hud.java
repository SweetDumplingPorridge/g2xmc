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
import net.minecraft.world.item.ItemStack;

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
	private static final int HEALTH = 0xFFAC5058;
	private static final int SHIELD_EDGE = 0xFF708591;
	private static final int STAMINA_EDGE = 0xFF7D886F;
	private static final int ARC_GOLD = 0x9AB59658;
	private static final int ARC_VIOLET = 0x9A9872B2;
	private static final int[] ARCH = { 11, 7, 4, 2, 1, 1, 2, 4, 7, 11 };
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
					minecraft.player.getHealth(), minecraft.player.getMaxHealth());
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

	/** Uses combat sync for weapons and vanilla client HP, not an inferred combat-resource pool. */
	private static void renderCombat(GuiGraphicsExtractor g, Font font, int width, int height,
			Characters.Def operator, float health, float maxHealth) {
		if (width < 108 || height < 130) {
			return;
		}
		boolean split = width >= 310;
		boolean wide = width >= 520 && height >= 240;
		boolean sideSlots = width >= 430;
		int margin = 10;
		int panelWidth = Math.min(188, split ? width / 2 - 22 : width - 2 * margin);
		int x = width - margin - panelWidth;
		int y = Math.max(split ? 7 : 29, height - (wide ? 107 : 128));

		if (wide) {
			renderBridge(g, width, height - 69);
		}
		String name = operator == null ? "—" : operator.display();
		if (split) {
			renderOperator(g, font, operator, name, margin, y + 11);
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
			if (digits.length() <= 3) {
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

		int railX = x + 43;
		int railWidth = panelWidth - 45 - (sideSlots ? 16 : 0);
		int railY = y + 24;
		int right = railX + railWidth;
		// Layout reserves both resources now; no zero, percentage, or filled pixels without a real value.
		resourceRail(g, font, railX, railY, railWidth, "护盾 —", SHIELD_EDGE, 0);
		int healthWidth = maxHealth > 0 ? (int) Math.ceil((railWidth - 2)
				* Math.clamp(health / maxHealth, 0f, 1f)) : 0;
		resourceRail(g, font, railX, railY + 14, railWidth, "生命", HEALTH, healthWidth);
		resourceRail(g, font, railX, railY + 28, railWidth, "体力 —", STAMINA_EDGE, 0);
		int runout = (railWidth - 1) / 16;
		g.fill(right, railY + runout - 1, right + 1, railY + 40 + runout, EDGE);
		g.fill(right - 6, railY + runout - 1, right + 1, railY + runout, EDGE);
		g.fill(right - 6, railY + 39 + runout, right + 1, railY + 40 + runout, EDGE);

		for (int i = 0; i < WeaponLoadout.SIZE; i++) {
			boolean filled = !ClientCombat.name(i).isEmpty();
			boolean selected = drawn && i == slot;
			int tabX = sideSlots ? right + 3 : x + i * 17;
			int tabY = sideSlots ? railY + i * 11 : railY + 43 + runout;
			g.fill(tabX, tabY + 1, tabX + 13, tabY + 10, selected ? GOLD : PLATE);
			g.fill(tabX + 2, tabY, tabX + 13, tabY + 1, selected ? GOLD : INSET);
			String label = i == WeaponLoadout.SIDEARM ? "副" : i == WeaponLoadout.MELEE ? "近" : Integer.toString(i + 1);
			g.text(font, label, tabX + 2, tabY + 1, selected ? 0xFF111822 : filled ? INK : EDGE, false);
		}
	}

	private static void renderOperator(GuiGraphicsExtractor g, Font font, Characters.Def operator,
			String name, int x, int y) {
		silhouette(g, x + 1, y + 3);
		// The signature sits against a rising stepped outline rather than inside a card.
		for (int col = 0; col < 9; col++) {
			int edgeY = y + 37 - col * col / 4;
			g.fill(x + col * 4, edgeY, x + col * 4 + 4, edgeY + 1, EDGE);
		}
		g.fill(x + 36, y + 5, x + 37, y + 24, EDGE);
		g.text(font, fit(font, name, 107), x + 3, y + 45, INK, true);
		g.fill(x + 1, y + 42, x + 45, y + 43, EDGE);
		skillLine(g, font, operator, 0, x + 44, y + 11, 77);
		skillLine(g, font, operator, 1, x + 44, y + 24, 77);
	}

	private static void resourceRail(GuiGraphicsExtractor g, Font font, int x, int y, int width,
			String label, int ink, int filled) {
		int end = Math.min(width, filled + 1);
		for (int dx = 0; dx < width; dx += 16) {
			int sy = y + dx / 16;
			int right = Math.min(dx + 16, width);
			g.fill(x + dx, sy, x + right, sy + 10, PLATE);
			g.fill(x + dx, sy, x + right, sy + 1, ink);
			g.fill(x + dx, sy + 9, x + right, sy + 10, ink);
			int from = Math.max(dx, 1);
			int to = Math.min(right, end);
			if (filled > 0 && from < to) {
				g.fill(x + from, sy + 2, x + to, sy + 8, HEALTH);
			}
		}
		g.text(font, fit(font, label, width - 3), x + 2, y + 1, INK, true);
	}

	/** Decorative baseline only: neither arch is a meter or an ULTRA indicator. */
	private static void renderBridge(GuiGraphicsExtractor g, int width, int y) {
		int center = width / 2;
		int span = width / 4;
		for (int dx = -span; dx < span; dx += 12) {
			int sy = y + Math.abs(dx) / 30;
			g.fill(center + dx, sy, center + Math.min(dx + 12, span), sy + 1, 0x7794A5AF);
		}
		for (int i = 0; i < ARCH.length; i++) {
			int sx = center - 25 + i * 5;
			g.fill(sx, y - 17 + ARCH[i], sx + 4, y - 15 + ARCH[i], ARC_GOLD);
			g.fill(sx + 1, y - 13 + ARCH[i], sx + 4, y - 11 + ARCH[i], ARC_VIOLET);
		}
	}

	private static void silhouette(GuiGraphicsExtractor g, int x, int y) {
		for (int row = 0; row < OPERATOR.length; row++) {
			for (int col = 0; col < OPERATOR[row].length(); col++) {
				if (OPERATOR[row].charAt(col) == '#') {
					g.fill(x + 2 * col, y + 2 * row, x + 2 * col + 2, y + 2 * row + 2, INK);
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
