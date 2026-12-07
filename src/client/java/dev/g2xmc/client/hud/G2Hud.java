package dev.g2xmc.client.hud;

import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.Bars;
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
	private static final int COMBAT = 0xFFFFC94A;

	// B7 bars. Geometry is deliberately plain numbers: the HUD only needs to be
	// legible and to not overlap the skill list drawn at the same left margin.
	/** Left edge of the bar block, shared with the skill list. */
	private static final int BAR_LEFT = 10;
	/** Width of the meter track in pixels. */
	private static final int BAR_WIDTH = 80;
	/** Height of the meter track in pixels. */
	private static final int BAR_HEIGHT = 4;
	/** Vertical distance between two meters. */
	private static final int BAR_PITCH = 12;
	/** Distance from the bottom edge to the lowest meter. */
	private static final int BAR_BOTTOM_OFFSET = 90;
	private static final int BAR_TRACK = 0x80000000;
	private static final int STAMINA_COLOR = 0xFF7CE07C;
	private static final int SHIELD_COLOR = 0xFF6CC9FF;
	private static final int ARMOUR_COLOR = 0xFFC9C9C9;
	private static final int PAIN_COLOR = 0xFFD98C3C;

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null) {
			return;
		}
		Font font = minecraft.font;
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();

		if (dev.g2xmc.client.ClientCombat.isActive()) {
			renderCombatLine(graphics, font, width, height);
			renderBars(graphics, font, height);
		} else {
			renderAmmo(graphics, font, minecraft.player.getMainHandItem(), width, height);
		}
		renderSkills(graphics, font, minecraft, height);
	}

	/**
	 * The four combat bars (B7): stamina, shield, G2 armour plate and pain
	 * tolerance, plus the server's fire-rate countdown.
	 *
	 * <p>Drawn on the left above the skill list, as horizontal meters rather than
	 * expanding vanilla bars: the values are fractional and stat-scaled, so a
	 * numbered meter is honest where a retextured vanilla bar would imply a
	 * vanilla scale. Nothing is drawn until the first server snapshot arrives --
	 * an empty bar and "unknown" must not look the same.
	 */
	private void renderBars(GuiGraphicsExtractor graphics, Font font, int height) {
		if (!dev.g2xmc.client.ClientBars.received()) {
			return;
		}
		int x = BAR_LEFT;
		// Stacked upward from BAR_BOTTOM_OFFSET, so the block grows away from the
		// skill list instead of over it.
		int y = height - BAR_BOTTOM_OFFSET;
		drawBar(graphics, font, x, y, "耐力", dev.g2xmc.client.ClientBars.staminaFraction(),
				dev.g2xmc.client.ClientBars.stamina(), dev.g2xmc.client.ClientBars.staminaMax(), STAMINA_COLOR);
		y -= BAR_PITCH;
		drawBar(graphics, font, x, y, "护盾", dev.g2xmc.client.ClientBars.shieldFraction(),
				dev.g2xmc.client.ClientBars.shield(), dev.g2xmc.client.ClientBars.shieldMax(), SHIELD_COLOR);
		y -= BAR_PITCH;
		drawBar(graphics, font, x, y, "护甲", dev.g2xmc.client.ClientBars.armourFraction(),
				dev.g2xmc.client.ClientBars.armour(), dev.g2xmc.client.ClientBars.armourMax(), ARMOUR_COLOR);
		y -= BAR_PITCH;
		drawBar(graphics, font, x, y, "忍痛", dev.g2xmc.client.ClientBars.painFraction(),
				dev.g2xmc.client.ClientBars.pain(), dev.g2xmc.client.ClientBars.painMax(),
				dev.g2xmc.client.ClientBars.painFraction() >= 1.0 ? EMPTY : PAIN_COLOR);
	}

	/**
	 * One labelled meter: background track, filled part, then "value / max".
	 *
	 * <p>All the arithmetic that decides the filled width lives in
	 * {@link Bars#filledWidth} so it can be tested without a graphics context; this
	 * method only turns those numbers into rectangles and text.
	 */
	private void drawBar(GuiGraphicsExtractor graphics, Font font, int x, int y, String label, double fraction,
			double value, double max, int color) {
		int filled = Bars.filledWidth(BAR_WIDTH, fraction);
		graphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, BAR_TRACK);
		if (filled > 0) {
			graphics.fill(x, y, x + filled, y + BAR_HEIGHT, color);
		}
		String text = label + " " + Math.round(value) + "/" + Math.round(max);
		graphics.text(font, text, x + BAR_WIDTH + 4, y - 1, WHITE, true);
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

	/**
	 * Combat mode replaces the "held gun" ammo line with one line per weapon slot,
	 * so the player can see what is equipped even though no gun is held. The active
	 * slot is marked so the swap key (C) has visible feedback.
	 */
	private void renderCombatLine(GuiGraphicsExtractor graphics, Font font, int width, int height) {
		String header = dev.g2xmc.client.ClientCombat.isAiming() ? "战斗模式  开镜  [Y 退出]" : "战斗模式  [Y 退出]";
		graphics.text(font, header, width - 12 - font.width(header), height - 74, COMBAT, true);
		int y = height - 63;
		int activeSlot = dev.g2xmc.client.ClientCombat.activeSlot();
		for (int slot = 0; slot < WeaponLoadout.SIZE; slot++) {
			String name = dev.g2xmc.client.ClientCombat.name(slot);
			if (name.isEmpty()) {
				continue;
			}
			int rounds = dev.g2xmc.client.ClientCombat.magazines(slot);
			int capacity = dev.g2xmc.client.ClientCombat.capacity(slot);
			String label = slot == WeaponLoadout.SIDEARM ? "副"
					: slot == WeaponLoadout.MELEE ? "近" : String.valueOf(slot + 1);
			String text = (slot == activeSlot ? "> " : "  ") + "[" + label + "] " + name
					+ (capacity > 0 ? "  " + rounds + "/" + capacity : "");
			int color = capacity > 0 && rounds == 0 ? EMPTY : slot == activeSlot ? COMBAT : WHITE;
			graphics.text(font, text, width - 12 - font.width(text), y, color, true);
			y -= 11;
		}
		if (y == height - 63) {
			String empty = "（武器槽为空，/g2 combat fill）";
			graphics.text(font, empty, width - 12 - font.width(empty), y, COOLING, true);
		}
	}

	private void renderSkills(GuiGraphicsExtractor graphics, Font font, Minecraft minecraft, int height) {
		Characters.Def character = Characters.of(dev.g2xmc.client.ClientProfile.active());
		int y = height - 52;

		for (int i = 0; i < character.skills().size(); i++) {
			String id = character.skills().get(i);
			Skills.Def def = Skills.of(id);
			if (def == null) {
				continue;
			}
			int remaining = SkillCooldownState.remainingSeconds(id);
			boolean unlocked = dev.g2xmc.client.ClientProfile.isUnlocked(id);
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
