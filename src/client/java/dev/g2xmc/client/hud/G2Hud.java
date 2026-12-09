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
	private static final int PLATE = 0xEC111822;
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
		"   ###   ", "  #####  ", " ####### ", "  # # #  ", "  #####  ",
		"   ###   ", " ## # ## ", "##### ###", "### # ###", " ##   ## "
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
		int margin = 9;
		boolean split = width >= 310;
		int panelWidth = Math.min(148, split ? width / 2 - 18 : width - 2 * margin);
		int x = width - margin - panelWidth;
		int y = Math.max(split ? 6 : 25, height - (width >= 520 ? 86 : 124));
		String name = operator == null ? "—" : operator.display();
		if (split) {
			int leftY = y + 9;
			plate(g, margin, leftY, 124, 57, EDGE);
			g.fill(margin + 5, leftY + 5, margin + 31, leftY + 33, INSET);
			silhouette(g, margin + 9, leftY + 8);
			g.text(font, "FIELD / OPS", margin + 37, leftY + 8, GOLD, false);
			g.text(font, fit(font, name, 80), margin + 37, leftY + 19, INK, false);
			g.fill(margin + 35, leftY + 33, margin + 113, leftY + 34, EDGE);
			skillLine(g, font, operator, 0, margin + 7, leftY + 36, 110);
			skillLine(g, font, operator, 1, margin + 7, leftY + 46, 110);
		} else {
			g.fill(x + 7, y - 25, x + panelWidth - 1, y - 3, PLATE);
			int half = (panelWidth - 13) / 2;
			g.text(font, fit(font, name, panelWidth - 13), x + 10, y - 23, INK, false);
			skillLine(g, font, operator, 0, x + 10, y - 13, half - 3);
			skillLine(g, font, operator, 1, x + 10 + half, y - 13, half - 3);
		}

		int slot = ClientCombat.activeSlot();
		String weapon = ClientCombat.name(slot);
		boolean drawn = slot >= 0 && !weapon.isEmpty();
		boolean equipped = ClientCombat.firstWeapon() >= 0;
		int capacity = drawn ? ClientCombat.capacity(slot) : 0;
		int rounds = drawn ? Math.max(0, ClientCombat.magazines(slot)) : 0;
		String mode = !drawn ? (equipped ? "收起" : "无装备") : ClientCombat.isAiming() ? "瞄准" : "战斗";
		int accent = !drawn ? EDGE : capacity > 0 && rounds == 0 ? RED : GOLD;
		plate(g, x, y, panelWidth, 68, accent);
		g.text(font, "战术 / " + mode, x + 7, y + 6, accent == EDGE ? DIM : accent, false);
		String title = drawn ? weapon : equipped ? "武器已收起" : "武器槽为空";
		g.text(font, fit(font, title, panelWidth - 15), x + 7, y + 17, INK, false);

		int railX = x + 44;
		int railWidth = panelWidth - 51;
		if (capacity > 0) {
			int ammoColour = rounds == 0 ? EMPTY : INK;
			String digits = Integer.toString(rounds);
			if (digits.length() <= 4) {
				pixelNumber(g, digits, x + 8, y + 29, ammoColour);
			} else {
				g.text(font, fit(font, digits, 34), x + 8, y + 30, ammoColour, false);
			}
			g.text(font, fit(font, "/" + capacity, 33), x + 8, y + 41, DIM, false);
			g.text(font, "弹匣", railX, y + 27, DIM, false);
			bar(g, railX + 20, y + 30, railWidth - 20, (double) rounds / capacity, GOLD, true);
		} else {
			g.text(font, drawn ? "近战" : "—", x + 8, y + 31, DIM, false);
		}
		g.text(font, "生命", railX, y + 41, DIM, false);
		if (maxHealth > 0) {
			float fraction = Math.clamp(health / maxHealth, 0f, 1f);
			bar(g, railX + 20, y + 44, railWidth - 20, fraction, fraction <= 0.25f ? RED : MINT, false);
		}
		for (int i = 0; i < WeaponLoadout.SIZE; i++) {
			boolean filled = !ClientCombat.name(i).isEmpty();
			boolean selected = drawn && i == slot;
			int tabX = x + 8 + i * 17;
			g.fill(tabX, y + 52, tabX + 15, y + 63, INSET);
			if (selected) {
				g.fill(tabX, y + 52, tabX + 2, y + 63, GOLD);
				g.fill(tabX, y + 62, tabX + 15, y + 63, GOLD);
			}
			String label = i == WeaponLoadout.SIDEARM ? "副" : i == WeaponLoadout.MELEE ? "近" : String.valueOf(i + 1);
			g.text(font, label, tabX + 3, y + 53, selected ? GOLD : filled ? INK : EDGE, false);
		}
	}

	private static void plate(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent) {
		g.fill(x + 5, y, x + w, y + 5, PLATE);
		g.fill(x, y + 5, x + w, y + h - 5, PLATE);
		g.fill(x, y + h - 5, x + w - 5, y + h, PLATE);
		g.fill(x + 5, y, x + w, y + 1, EDGE);
		g.fill(x + w - 1, y, x + w, y + h - 5, EDGE);
		g.fill(x, y + 5, x + 1, y + h, EDGE);
		g.fill(x, y + h - 1, x + w - 5, y + h, EDGE);
		g.fill(x + 5, y + 1, x + 30, y + 3, accent);
		for (int i = 0; i < 3; i++) {
			g.fill(x + w - 15 + i * 3, y + 3, x + w - 13 + i * 3, y + 5, accent);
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

	private static void pixelNumber(GuiGraphicsExtractor g, String digits, int x, int y, int color) {
		for (int i = 0; i < digits.length(); i++) {
			int glyph = DIGITS[digits.charAt(i) - '0'];
			for (int row = 0; row < 5; row++) {
				for (int col = 0; col < 3; col++) {
					if ((glyph & (1 << (14 - row * 3 - col))) != 0) {
						int px = x + i * 8 + col * 2 + (4 - row) / 2;
						g.fill(px, y + row * 2, px + 2, y + row * 2 + 2, color);
					}
				}
			}
		}
	}

	private static void bar(GuiGraphicsExtractor g, int x, int y, int width, double fraction, int color,
			boolean striped) {
		if (width <= 1) {
			return;
		}
		g.fill(x, y, x + width, y + 5, INSET);
		int length = (int) Math.ceil(width * Math.clamp(fraction, 0.0, 1.0));
		if (length > 0) {
			g.fill(x, y + 1, x + length, y + 4, color);
			if (striped) {
				for (int i = 2; i < length; i += 4) {
					g.fill(x + i, y + 1, x + i + 1, y + 3, PLATE);
				}
			}
		}
		g.fill(x, y + 4, x + width, y + 5, EDGE);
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
