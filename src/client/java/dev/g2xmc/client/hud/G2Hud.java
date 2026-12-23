package dev.g2xmc.client.hud;

import dev.g2xmc.character.Characters;
import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.client.ClientProfile;
import dev.g2xmc.client.SkillKeyBindings;
import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.combat.GunItem;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.hud.FieldHudLayout;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.skill.Skills;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.world.effect.MobEffects;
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
	private static final int EDGE = 0xFF7C8996;
	private static final int XP_FILL = 0xFF7CCF7A;
	private static final int XP_BG = 0xCC10161C;
	private static final int XP_LEVEL = 0xFF80FF20;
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

	private final FieldWeaponStrip weaponStrip = new FieldWeaponStrip();

	/** Uses the same level tick as the skill HUD; visual state never affects combat. */
	public void tickWeaponSelection(Minecraft minecraft) {
		if (minecraft.player == null || minecraft.level == null || !CombatHudState.combatMode(minecraft)) {
			weaponStrip.clear();
			return;
		}
		int slot = ClientCombat.activeSlot();
		weaponStrip.tick(minecraft.level, minecraft.player, slot, ClientCombat.name(slot),
				ClientCombat.weaponVisual(slot));
	}

	public void resetWeaponSelection() {
		weaponStrip.clear();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null || minecraft.gui.hud.isHidden()) {
			return;
		}
		// The death screen is a full-screen overlay; drawing the combat HUD on top
		// both hides the death UI and keeps a stale health/stamina readout alive.
		// The test group reproduced this on a real client after death.
		if (minecraft.player.isDeadOrDying()
				|| minecraft.player.isSpectator()
				|| minecraft.gui.screen() instanceof DeathScreen) {
			return;
		}
		Font font = minecraft.font;
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();

		if (CombatHudState.combatMode(minecraft)) {
			if (!CombatHudState.visible(minecraft, width, height)) {
				return;
			}
			String id = ClientProfile.active();
			Characters.Def operator = Characters.exists(id) ? Characters.of(id) : null;
			renderCombat(graphics, font, width, height, operator,
					inventoryReadout(minecraft.player.getInventory()), worldMinute(minecraft.level), minecraft);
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
			if (!inventory.getItem(i).isEmpty()) {
				occupied++;
			}
		}
		return occupied + "/" + Inventory.INVENTORY_SIZE;
	}

	/** Local Overworld sky clock. Do not imply a day/night clock exists in other dimensions. */
	private static int worldMinute(Level level) {
		if (!Level.OVERWORLD.equals(level.dimension())) {
			return -1;
		}
		return (int) ((Math.floorMod(level.getDefaultClockTime(), 24000L) + 6000L)
				% 24000L * 60L / 1000L);
	}

	/** Uses combat sync for weapons and vanilla client HP, not an inferred combat-resource pool. */
	private void renderCombat(GuiGraphicsExtractor g, Font font, int width, int height,
			Characters.Def operator, String backpack, int minuteOfDay, Minecraft minecraft) {
		if (!FieldHudLayout.canRender(width, height)) {
			return;
		}
		boolean split = FieldHudLayout.split(width);
		boolean wide = FieldHudLayout.wide(width, height);
		boolean showDial = FieldHudLayout.showDial(
				minecraft.options.getCameraType().isFirstPerson(), width, height);
		int margin = 10;
		int panelWidth = FieldHudLayout.panelWidth(width, height);
		int x = FieldHudLayout.panelX(width, height);
		int y = FieldHudLayout.panelY(width, height);
		int dialBaseline = FieldHudLayout.dialBaseline(width, height);

		if (wide) {
			renderBridge(g, width, dialBaseline, showDial);
		}
		String name = operator == null ? "—" : operator.display();
		if (split) {
			int portraitY = wide ? height * 65 / 100 - 3 : y + 21;
			renderOperator(g, font, operator, name, wide ? width * 4 / 100 : margin, portraitY, wide);
		} else {
			int count = operator == null ? 0 : operator.skills().size();
			int columns = Math.max(1, count);
			int cell = (panelWidth - 8) / columns;
			g.text(font, fit(font, name, panelWidth - 10), x + 5, y - 25, INK, true);
			for (int slot = 0; slot < count; slot++) {
				skillLine(g, font, operator, slot, x + 5 + slot * cell, y - 13, cell - 2);
			}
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

		// Ammunition uses its own three-line instrument, outside the resource face.
		int railX = FieldHudLayout.railX(x, panelWidth);
		int ammoX = x + 1;
		int ammoWidth = railX - ammoX - 4;
		if (capacity > 0) {
			String magazine = Integer.toString(rounds);
			drawAmmoValue(g, font, magazine, ammoX, y + 26, ammoWidth,
					rounds == 0 ? EMPTY : INK, panelWidth >= 128 ? 3 : 2);
			g.fill(ammoX, y + 43, ammoX + ammoWidth, y + 44, INK);
			// Never substitute capacity or the held inventory stack's unrelated reserve.
			int mirroredReserve = ClientCombat.reserve(slot);
			String reserve = mirroredReserve >= 0 ? Integer.toString(mirroredReserve)
					: mirroredReserve == ClientCombat.RESERVE_UNLIMITED ? "∞" : "—";
			drawAmmoValue(g, font, reserve, ammoX, y + 47, ammoWidth, INK, 2);
			centerAmmoText(g, font, ClientCombat.isAutomatic(slot) ? "AUTO" : "SEMI",
					ammoX, y + 63, ammoWidth, DIM);
		} else {
			String status = !drawn ? "—" : slot == WeaponLoadout.MELEE ? "近战" : "—";
			g.text(font, status, ammoX, y + 32, DIM, true);
		}

		int railY = y + 20;
		int railWidth = FieldHudLayout.railWidth(x, panelWidth);
		boolean shieldEnabled = ClientCombat.shieldEnabled();
		var player = minecraft.player;
		FieldStatusInstrument.Vitals vitals = new FieldStatusInstrument.Vitals(
				player.getHealth(), player.getMaxHealth(), player.getAbsorptionAmount(),
				player.hasEffect(MobEffects.POISON), player.hasEffect(MobEffects.WITHER));
		FieldStatusInstrument.Hunger hunger = new FieldStatusInstrument.Hunger(
				player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel(),
				player.hasEffect(MobEffects.HUNGER));
		FieldHudLayout.Instrument instrument = FieldHudLayout.instrument(railY, wide, shieldEnabled);
		FieldStatusInstrument.render(g, font, railX, railY, railWidth, vitals,
				ClientCombat.stamina(), ClientCombat.staminaMax(), shieldEnabled, ClientCombat.shield(),
				hunger, backpack, minuteOfDay, wide);
		FieldHudLayout.Xp xp = FieldHudLayout.xp(width, height, instrument.bottom());
		renderExperience(g, font, xp, player.experienceProgress, player.experienceLevel);
		// Keep a small right margin; at 624 px the strip was flush with the edge.
		weaponStrip.render(g, font, width - 4, height, y, wide);
		if (showDial) {
			renderSkillDial(g, font, operator, width / 2, dialBaseline);
		}
	}

	private static void renderExperience(GuiGraphicsExtractor g, Font font, FieldHudLayout.Xp xp,
			float progress, int level) {
		g.fill(xp.barX(), xp.barY(), xp.barRight(), xp.barY() + 2, XP_BG);
		int fill = (int) Math.round(xp.barWidth() * Math.clamp(progress, 0f, 1f));
		if (fill > 0) {
			g.fill(xp.barX(), xp.barY(), xp.barX() + fill, xp.barY() + 2, XP_FILL);
		}
		if (level > 0) {
			g.text(font, Integer.toString(level), xp.levelX(), xp.levelY(), XP_LEVEL, true);
		}
	}

	private static void renderSkillDial(GuiGraphicsExtractor g, Font font, Characters.Def operator,
			int center, int baseline) {
		List<String> skills = operator == null ? List.of() : operator.skills();
		int best = -1;
		int time = 0;
		for (int i = 0; i < skills.size(); i++) {
			String id = skills.get(i);
			if (!ClientProfile.isUnlocked(id)) {
				continue;
			}
			int seconds = SkillCooldownState.remainingSeconds(id);
			if (best < 0 || seconds > time) {
				best = i;
				time = seconds;
			}
		}
		if (best < 0) {
			FieldSkillDial.render(g, font, center, baseline, Double.NaN, "—");
		} else {
			String id = skills.get(best);
			String key = SkillKeyBindings.label(best);
			FieldSkillDial.render(g, font, center, baseline,
					SkillCooldownState.readyFraction(id),
					time > 0 ? time + "s" : key);
		}
	}

	private static void renderOperator(GuiGraphicsExtractor g, Font font, Characters.Def operator,
			String name, int x, int y, boolean wide) {
		int scale = wide ? 4 : 2;
		int end = wide ? 65 : 36;
		int foot = wide ? 65 : 37;
		if (operator != null && "aya".equals(operator.id())) {
			FieldHudArt.portrait(g, x + 1, y + 3, scale * 13, scale * 14);
		} else {
			silhouette(g, x + 1, y + 3, scale);
		}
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
		List<String> ids = operator == null ? List.of() : operator.skills();
		int visible = ids.size();
		for (int slot = 0; slot < visible; slot++) {
			skillLine(g, font, operator, slot, skills, y + (wide ? 11 + slot * 13 : 6 + slot * 11), wide ? 77 : 73);
		}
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
			while (end < to && y + bridgeDrop(end, span) == sy) {
				end++;
			}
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

	private static void drawAmmoValue(GuiGraphicsExtractor g, Font font, String value,
			int x, int y, int width, int color, int scale) {
		if (!value.equals("∞") && !value.equals("—")) {
			while (scale > 1 && pixelWidth(value, scale) > width) {
				scale--;
			}
			if (pixelWidth(value, scale) <= width) {
				int span = pixelWidth(value, scale);
				pixelNumber(g, value, x + (width - span) / 2, y + (15 - 5 * scale) / 2, color, scale);
				return;
			}
		}
		centerAmmoText(g, font, value, x, y + 1, width, color);
	}

	private static int pixelWidth(String digits, int scale) {
		return digits.length() * (scale * 3 + 2);
	}

	private static void centerAmmoText(GuiGraphicsExtractor g, Font font, String label,
			int x, int y, int width, int color) {
		String visible = fit(font, label, width);
		g.text(font, visible, x + (width - font.width(visible)) / 2, y, color, true);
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

	private static String skillLabel(Skills.Def skill) {
		int level = ClientProfile.level(skill.id());
		if (level == 0 || dev.g2xmc.skill.SkillProgression.maxLevel(skill.id()) == 1) {
			return skill.name();
		}
		return switch (level) {
			case 1 -> "I ";
			case 2 -> "II ";
			case 3 -> "III ";
			default -> "";
		} + skill.name();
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
		String key = SkillKeyBindings.label(slot) + " ";
		g.fill(x, y + 2, x + 2, y + 7, color);
		g.text(font, fit(font, key + skillLabel(skill), maxWidth - stateWidth - 9), x + 5, y, DIM, false);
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
			String key = SkillKeyBindings.label(i);
			String text;
			int color;
			if (!unlocked) {
				text = key + " " + skillLabel(def) + "  (锁定)";
				color = COOLING;
			} else if (remaining > 0) {
				text = key + " " + skillLabel(def) + "  " + remaining + "s";
				color = COOLING;
			} else {
				text = key + " " + skillLabel(def);
				color = READY;
			}
			graphics.text(font, text, 10, y - i * 11, color, true);
		}
	}
}
