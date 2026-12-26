package dev.g2xmc.client.hud;

import dev.g2xmc.character.Characters;
import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.client.ClientProfile;
import dev.g2xmc.client.SkillKeyBindings;
import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.hud.FieldHudLayout;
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
	private static final int AMBER = 0xFFFFB454;
	private static final int HOLO_BACK = 0x890B1016;
	private static final int HOLO_BACK_TOP = 0x610F161E;
	private static final int HOLO_EDGE_FAINT = 0x66FFB454;
	private static final int TACTICAL_BACK = 0xA60C1219;
	private static final int TACTICAL_EDGE = 0x99C9A15A;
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

	private double motionX;
	private double motionY;
	private double motionVx;
	private double motionVy;
	private float lastViewYaw;
	private float lastViewPitch;
	private long lastMotionNanos;
	private boolean motionPrimed;

	/** Uses the same level tick as the skill HUD; visual state never affects combat. */
	public void tickWeaponSelection(Minecraft minecraft) {
		if (minecraft.player == null || minecraft.level == null || !CombatHudState.combatMode(minecraft)) {
			weaponStrip.clear();
			resetMotion();
			return;
		}
		int slot = ClientCombat.activeSlot();
		weaponStrip.tick(minecraft.level, minecraft.player, slot, ClientCombat.name(slot),
				ClientCombat.weaponVisual(slot));
	}

	public void resetWeaponSelection() {
		weaponStrip.clear();
		resetMotion();
	}

	private void resetMotion() {
		motionX = 0.0;
		motionY = 0.0;
		motionVx = 0.0;
		motionVy = 0.0;
		motionPrimed = false;
	}

	private FieldHudLayout.Motion updateMotion(Minecraft minecraft) {
		if (minecraft.player == null) {
			resetMotion();
			return FieldHudLayout.Motion.ZERO;
		}
		long now = System.nanoTime();
		float yaw = minecraft.player.getYRot();
		float pitch = minecraft.player.getXRot();
		if (!motionPrimed || now - lastMotionNanos > 250_000_000L) {
			motionPrimed = true;
			lastViewYaw = yaw;
			lastViewPitch = pitch;
			lastMotionNanos = now;
			motionX = 0.0;
			motionY = 0.0;
			motionVx = 0.0;
			motionVy = 0.0;
			return FieldHudLayout.Motion.ZERO;
		}
		double seconds = (now - lastMotionNanos) / 1_000_000_000.0;
		double deltaYaw = FieldHudLayout.wrapDegrees(yaw - lastViewYaw);
		double deltaPitch = pitch - lastViewPitch;
		lastViewYaw = yaw;
		lastViewPitch = pitch;
		lastMotionNanos = now;
		FieldHudLayout.Motion next = FieldHudLayout.settleMotion(
				new FieldHudLayout.Motion(motionX, motionY, motionVx, motionVy),
				deltaYaw, deltaPitch, seconds);
		motionX = next.x();
		motionY = next.y();
		motionVx = next.velocityX();
		motionVy = next.velocityY();
		return next;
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
			FieldHudLayout.Motion motion = updateMotion(minecraft);
			String id = ClientProfile.active();
			Characters.Def operator = Characters.exists(id) ? Characters.of(id) : null;
			// Scale the panel independently of the game's physical window at high GUI scales.
			float scale = width < 560 && height >= 160 ? Math.max(.44f, width / 600f) : 1f;
			graphics.pose().pushMatrix();
			graphics.pose().scale(scale, scale);
			renderCombat(graphics, font, Math.round(width / scale), Math.round(height / scale), operator,
					inventoryReadout(minecraft.player.getInventory()), worldMinute(minecraft.level),
					minecraft, motion);
			graphics.pose().popMatrix();
		} else {
			resetMotion();
			renderSkills(graphics, font, height);
		}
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
			Characters.Def operator, String backpack, int minuteOfDay, Minecraft minecraft,
			FieldHudLayout.Motion motion) {
		if (!FieldHudLayout.canRender(width, height)) {
			return;
		}
		boolean split = FieldHudLayout.split(width);
		boolean thirdPerson = !dev.g2xmc.client.ShoulderCamera.firstPerson();
		FieldHudLayout.Holo holo = FieldHudLayout.holo(width, height, motion.x(), motion.y());
		boolean floating = holo.floating();
		if (thirdPerson && minecraft.gui.screen() == null) {
			int cx = width / 2, cy = height / 2;
			for (int side : new int[]{-1, 1}) {
				g.fill(cx + side * 6 - 2, cy, cx + side * 6 + 2, cy + 1, INK);
				g.fill(cx, cy + side * 6 - 2, cx + 1, cy + side * 6 + 2, INK);
			}
			g.fill(cx - 1, cy - 1, cx + 2, cy + 2, AMBER);
		}
		boolean wide = FieldHudLayout.wide(width, height) && !floating;
		boolean showDial = FieldHudLayout.showDial(
				dev.g2xmc.client.ShoulderCamera.firstPerson(), width, height);
		int margin = 10;
		int panelWidth = floating ? holo.panelWidth() : FieldHudLayout.panelWidth(width, height);
		int x = floating ? holo.panelX() : FieldHudLayout.panelX(width, height);
		int y = floating ? holo.panelY() : FieldHudLayout.panelY(width, height);
		int dialBaseline = FieldHudLayout.dialBaseline(width, height);
		if (floating && !thirdPerson) {
			// Keep both the sight line and the right-hand weapon silhouette clear.
			x = Math.max(14, width / 12 + (int) Math.round(motion.x()));
			y = Math.clamp(height * 56 / 100 + (int) Math.round(motion.y()), 60, height - 124);
		} else if (floating && dev.g2xmc.client.ShoulderCamera.left()) {
			x = width - x - panelWidth;
		}
		int railX = FieldHudLayout.railX(x, panelWidth);
		int railWidth = floating ? holo.railWidth() : FieldHudLayout.railWidth(x, panelWidth);
		int railY = y + 20;
		boolean shieldEnabled = ClientCombat.shieldEnabled();
		var player = minecraft.player;
		FieldStatusInstrument.Vitals vitals = new FieldStatusInstrument.Vitals(
				player.getHealth(), player.getMaxHealth(), player.getAbsorptionAmount(),
				player.hasEffect(MobEffects.POISON), player.hasEffect(MobEffects.WITHER));
		FieldStatusInstrument.Hunger hunger = new FieldStatusInstrument.Hunger(
				player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel(),
				player.hasEffect(MobEffects.HUNGER));
		FieldHudLayout.Instrument instrument = FieldHudLayout.instrument(railY, wide, shieldEnabled);
		FieldHudLayout.Xp xp = floating
				? FieldHudLayout.xpUnderPanel(x, panelWidth, instrument.bottom())
				: FieldHudLayout.xp(width, height, instrument.bottom());
		if (floating) {
			drawHoloFrame(g, x, y, panelWidth, xp.bottom());
		} else {
			drawTacticalBacking(g, width, height, split, wide, x, y, panelWidth,
					instrument.bottom(), xp.bottom());
		}

		if (wide) {
			renderBridge(g, width, dialBaseline, showDial);
		}
		String name = operator == null ? "—" : operator.display();
		if (split && !floating) {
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
		int accent = !drawn ? EDGE : capacity > 0 && rounds == 0 ? RED : AMBER;
		g.text(font, "战术 / " + mode, x, y, accent == EDGE ? DIM : accent, true);
		String title = drawn ? weapon : equipped ? "武器已收起" : "武器槽为空";
		g.text(font, fit(font, title, panelWidth - 3), x, y + 11, INK, true);

		// Ammunition uses its own three-line instrument, outside the resource face.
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

		FieldStatusInstrument.render(g, font, railX, railY, railWidth, vitals,
				ClientCombat.stamina(), ClientCombat.staminaMax(), shieldEnabled, ClientCombat.shield(),
				hunger, backpack, minuteOfDay, wide);
		renderExperience(g, font, xp, player.experienceProgress, player.experienceLevel);
		// Keep a small right margin; at 624 px the strip was flush with the edge.
		weaponStrip.render(g, font, width - 4, height, y, wide);
		if (showDial) {
			renderSkillDial(g, font, operator, width / 2, dialBaseline);
		}
	}

	private static void drawHoloFrame(GuiGraphicsExtractor g, int x, int y, int width, int xpBottom) {
		int left = x - 4;
		int top = y - 29;
		int right = x + width + 4;
		int bottom = xpBottom + 4;
		g.fill(left + 3, top, right - 3, top + 3, HOLO_BACK);
		g.fill(left + 3, bottom - 3, right - 3, bottom, HOLO_BACK);
		g.fill(left, top + 3, right, bottom - 3, HOLO_BACK);
		g.fill(left + 3, top, right - 3, y - 4, HOLO_BACK_TOP);
		g.fill(left + 3, y - 4, right - 3, y - 3, HOLO_EDGE_FAINT);
		g.fill(left + 4, top, right - 4, top + 1, AMBER);
		g.fill(left, top + 3, left + 1, bottom - 3, HOLO_EDGE_FAINT);
		bracket(g, left + 1, top + 1, 1, 1, 12, AMBER);
		bracket(g, right - 2, top + 1, -1, 1, 12, AMBER);
		bracket(g, left + 1, bottom - 2, 1, -1, 8, HOLO_EDGE_FAINT);
		bracket(g, right - 2, bottom - 2, -1, -1, 8, HOLO_EDGE_FAINT);
		g.fill(right - 1, y + 8, right, y + 17, AMBER);
		g.fill(right - 1, y + 21, right, y + 27, HOLO_EDGE_FAINT);
		g.fill(left - 2, y + 12, left, y + 24, AMBER);
	}

	private static void drawTacticalBacking(GuiGraphicsExtractor g, int width, int height, boolean split,
			boolean wide, int x, int y, int panelWidth, int instrumentBottom, int xpBottom) {
		if (split) {
			int portraitX = wide ? width * 4 / 100 : 10;
			int portraitY = wide ? height * 65 / 100 - 3 : y + 21;
			int left = Math.max(0, portraitX - 3);
			int right = Math.min(portraitX + (wide ? 154 : 122), x - 5);
			if (right - left >= 96) {
				drawTacticalPlate(g, left, portraitY - 3, right, portraitY + (wide ? 88 : 60), true);
			}
		} else {
			drawTacticalPlate(g, Math.max(0, x - 4), Math.max(0, y - 28),
					Math.min(width, x + panelWidth + 4), Math.max(0, y - 4), false);
		}
		int bottom = Math.min(height, Math.max(instrumentBottom, xpBottom) + 4);
		drawTacticalPlate(g, Math.max(0, x - 4), Math.max(0, y - 5),
				Math.min(width, x + panelWidth + 4), bottom, true);
	}

	private static void drawTacticalPlate(GuiGraphicsExtractor g, int left, int top, int right, int bottom,
			boolean accent) {
		if (right - left < 4 || bottom - top < 4) {
			return;
		}
		g.fill(left + 2, top, right - 2, bottom, TACTICAL_BACK);
		g.fill(left, top + 2, right, bottom - 2, TACTICAL_BACK);
		g.fill(left + 4, top, right - 4, top + 1, accent ? TACTICAL_EDGE : HOLO_EDGE_FAINT);
		g.fill(left + 4, bottom - 1, right - 4, bottom, HOLO_EDGE_FAINT);
		if (accent) {
			bracket(g, left + 1, top + 1, 1, 1, 10, AMBER);
			bracket(g, right - 2, bottom - 2, -1, -1, 10, AMBER);
			g.fill(right - 1, top + 8, right, top + 16, AMBER);
		}
	}

	private static void bracket(GuiGraphicsExtractor g, int x, int y, int dx, int dy, int length, int color) {
		int armX = x + dx * length;
		g.fill(Math.min(x, armX), y, Math.max(x, armX), y + 1, color);
		int armY = y + dy * length;
		g.fill(x, Math.min(y, armY), x + 1, Math.max(y, armY), color);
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
		// Keep skill names legible over snow, sky and bright particles.
		g.fill(x - 1, y - 1, x + maxWidth + 2, y + 10, 0x99101924);
		g.fill(x, y + 2, x + 2, y + 7, color);
		g.text(font, fit(font, key + skillLabel(skill), maxWidth - stateWidth - 9), x + 5, y, INK, true);
		g.text(font, state, x + maxWidth - stateWidth, y, color, true);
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
