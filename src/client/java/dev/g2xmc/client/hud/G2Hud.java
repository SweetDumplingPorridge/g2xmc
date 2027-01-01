package dev.g2xmc.client.hud;

import dev.g2xmc.character.Characters;
import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.client.ClientProfile;
import dev.g2xmc.client.SkillKeyBindings;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.hud.FieldHudLayout;
import dev.g2xmc.skill.Skills;
import dev.g2xmc.client.ClientAim;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import dev.g2xmc.net.RadarSweep;
import net.minecraft.client.Minecraft;
import dev.g2xmc.net.ShotHitPayload;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;

/**
 * Ammo counter, combat-mode weapon line and skill cooldowns.
 *
 * <p>Reads only client-visible state: the
 * server-pushed weapon slots and a client mirror of cooldowns.
 */
public final class G2Hud implements HudElement {
	private dev.g2xmc.net.DailyTracker daily;

	public void daily(dev.g2xmc.net.DailyTracker value) { daily = value; }

	private void drawDaily(GuiGraphicsExtractor g, Font font, int width, int height) {
		if (daily == null || daily.lines().isEmpty() || width < 310 || height < 210) return;
		int y = sweep != null ? 90 : Math.max(48, height / 4);
		int rows = Math.min(daily.lines().size(), Math.max(0, (height - 85 - y) / 12 - 1));
		if (rows == 0) return;
		int max = Math.min(160, width / 3);
		String heading = daily.paid() == daily.limit() ? "明日继续" : "每日委托";
		String extra = rows == daily.lines().size() ? "" : "  +" + (daily.lines().size() - rows);
		g.text(font, heading + "  " + daily.paid() + "/" + daily.limit() + extra, 9, y, AMBER, true);
		for (int i = 0; i < rows; i++) {
			y += 12;
			var job = daily.lines().get(i);
			String line = job.text();
			if (job.destination().isPresent()) {
				var dest = job.destination().get();
				var p = net.minecraft.client.Minecraft.getInstance().player;
				if (p != null) {
					String route = FieldCompass.objective(g, width, height, p, dest);
					int available = Math.max(0, max - font.width(route) - 4);
					line = font.plainSubstrByWidth(line, available) + " " + route;
				}
			}
			g.fill(5, y, 6, y + 8, 0xBEFFB454);
			g.text(font, font.plainSubstrByWidth(line, max), 9, y, WHITE, true);
		}
	}

	private RadarSweep sweep;
	private long sweepUntil;
	private String sweepActor;

	public void receiveSweep(Minecraft client, RadarSweep packet) {
		sweep = client.level == null ? null : packet;
		sweepUntil = sweep == null ? 0 : client.level.getGameTime() + 120;
		sweepActor = ClientProfile.active();
	}

	private void drawSweep(GuiGraphicsExtractor g, Minecraft client) {
		final int x = 41, y = 46;
		long remaining = sweepUntil - client.level.getGameTime();
		if (remaining <= 0 || remaining > 120 || !java.util.Objects.equals(sweepActor, ClientProfile.active())) {
			sweep = null;
			return;
		}
		g.fill(x - 33, y - 33, x + 34, y + 34, 0xA0091118);
		g.fill(x - 31, y, x + 32, y + 1, 0x656BA997);
		g.fill(x, y - 31, x + 1, y + 32, 0x656BA997);
		g.fill(x - 33, y + 34, x - 33 + (int) (remaining * 67 / 120), y + 35, 0xFF68D6C8);
		g.text(client.font, "N", x - 2, y - 43, WHITE, true);
		g.text(client.font, "30m", x + 13, y + 23, DIM, true);
		var dots = sweep.cells();
		int side = RadarSweep.WIDTH;
		for (int i = dots.nextSetBit(0); i >= 0; i = dots.nextSetBit(i + 1)) {
			int dx = x + 2 * (i % side - side / 2), dz = y + 2 * (i / side - side / 2);
			g.fill(dx - 1, dz - 1, dx + 2, dz + 2, 0xFFFF634D);
		}
		g.fill(x, y, x + 1, y + 1, AMBER);
	}

	private static final int WHITE = 0xFFFFFFFF;
	private static final int EMPTY = 0xFFFF6060;
	private static final int READY = 0xFF7CFC9A;
	private static final int COOLING = 0xFF9A9A9A;
	private static final int INK = 0xFFE8E4D1;
	private static final int DIM = 0xFFB7BCCE;
	private static final int AMBER = 0xFFFFB454;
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
	private final FieldWeaponStrip weaponStrip = new FieldWeaponStrip();

	private double motionX;
	private double motionY;
	private double motionVx;
	private double motionVy;
	private float lastViewYaw;
	private float lastViewPitch;
	private long lastMotionNanos;
	private boolean motionPrimed;
	private int hordeTicks;

	public void warnHorde() {
		hordeTicks = 100;
	}

	/** Uses the same level tick as the skill HUD; visual state never affects combat. */
	public void tickWeaponSelection(Minecraft minecraft) {
		if (hordeTicks > 0) hordeTicks--;
		if (minecraft.player == null || minecraft.level == null || !CombatHudState.combatMode(minecraft)) {
			hitFlags = 0;
			weaponStrip.clear();
			resetMotion();
			return;
		}
		int age = minecraft.player.tickCount - hitTick;
		if (age < 0 || age >= 6) hitFlags = 0;
		int slot = ClientCombat.activeSlot();
		weaponStrip.tick(minecraft.level, minecraft.player, slot, ClientCombat.name(slot),
				ClientCombat.weaponVisual(slot));
	}

	public void resetWeaponSelection() {
		hitFlags = 0;
		hordeTicks = 0;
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

		if (sweep != null && minecraft.gui.screen() == null) drawSweep(graphics, minecraft);
		if (minecraft.gui.screen() == null) drawDaily(graphics, font, width, height);
		var rescue = minecraft.player.getAttached(dev.g2xmc.combat.Downed.WINDOW);
		if (rescue != null && minecraft.gui.screen() == null) {
			rescueBanner(graphics, font, width, height, rescue, minecraft.level.getGameTime(),
					minecraft.player.getAttached(dev.g2xmc.combat.Downed.RESCUE_START));
		} else if (hordeTicks > 0 && minecraft.gui.screen() == null) {
			hordeBanner(graphics, font, width, height, hordeTicks);
		}
		if (CombatHudState.combatMode(minecraft)) {
			if (!CombatHudState.visible(minecraft, width, height)) {
				return;
			}
			FieldHudLayout.Motion motion = updateMotion(minecraft);
			String id = ClientProfile.active();
			Characters.Def operator = Characters.exists(id) ? Characters.of(id) : null;
			// Scale the panel independently of the game's physical window at high GUI scales.
			float scale = Math.clamp(Math.min(width / 740f, height / 405f), .35f, 1.65f);
			graphics.pose().pushMatrix();
			graphics.pose().scale(scale, scale);
			if (minecraft.gui.screen() == null) {
				var camera = minecraft.gameRenderer.mainCamera();
				float w = width / scale, h = height / scale;
				var frame = dev.g2xmc.client.MotionView.frame(minecraft.player.getId(),
						deltaTracker.getGameTimeDeltaPartialTick(false));
				renderReticle(graphics, font, w, h, camera, frame == null ? null : frame.muzzle());
				if (hitFlags != 0 && hitPoint != null) {
					var hit = ClientAim.project(camera, hitPoint, w, h);
					if (!hit.outside()) drawHit(graphics, (int)Math.round(hit.x()), (int)Math.round(hit.y()));
				}
			}
			renderCombat(graphics, font, Math.round(width / scale), Math.round(height / scale), operator,
					inventoryReadout(minecraft.player.getInventory()), worldMinute(minecraft.level),
					minecraft, motion);
			graphics.pose().popMatrix();
		} else {
			resetMotion();
			renderSkills(graphics, font, height);
		}
	}

	private static void hordeBanner(GuiGraphicsExtractor g, Font font, int w, int h, int ticks) {
		String text = net.minecraft.network.chat.Component.translatable("message.g2xmc.horde").getString();
		int half = font.width(text) / 2 + 22;
		float scale = Math.min(Math.clamp(h / 320f, .8f, 1.5f), (w - 12f) / (2 * half));
		int mid = Math.round(w / (2 * scale));
		int y = Math.max(34, Math.round(.165f * h / scale));
		int color = ticks > 80 && ticks % 10 < 5 ? 0xffffb063 : 0xffff5742;
		g.pose().pushMatrix();
		g.pose().scale(scale, scale);
		g.fill(mid - half, y, mid + half, y + 19, 0xd51f0c0e);
		for (int sign = -1; sign <= 1; sign += 2) {
			int edge = mid + sign * (half - 3);
			g.fill(edge - 1, y, edge + 1, y + 19, color);
			for (int i = -4; i <= 4; i++) {
				int x = edge - sign * (11 - Math.abs(i));
				g.fill(x - 1, y + 9 + i, x + 1, y + 10 + i, color);
			}
		}
		g.text(font, text, mid - font.width(text) / 2, y + 6, 0xffffe3c9, true);
		int bar = (half - 5) * ticks / 100;
		g.fill(mid - bar, y + 19, mid + bar, y + 20, color);
		g.pose().popMatrix();
	}

	private static void rescueBanner(GuiGraphicsExtractor g, Font font, int w, int h,
			dev.g2xmc.combat.RecallRules.Window window, long now, Long start) {
		int seconds = window.seconds(now);
		boolean held = window.held();
		int accent = held ? 0xff76ebcd : seconds <= 3 ? 0xffff5547 : 0xffffb354;
		String state = held ? "队友在附近 · 等待救援" : seconds == 0 ? "正在寻找安全营地" : "倒地 · 等待救援";
		String time = seconds + " s";
		int bar = 158 * window.remaining(now) / window.total();
		if (start != null) {
			int percent = Math.clamp((now - start + 1) * 100 / dev.g2xmc.entity.FieldCompanion.CONTACT_TICKS, 0, 99);
			state = "随行队员正在救援";
			bar = 158 * percent / 100;
			if (held) time = percent + "%";
		}
		float scale = Math.clamp(Math.min(w / 500f, h / 282f), .65f, 1.6f);
		g.pose().pushMatrix();
		g.pose().scale(scale, scale);
		int span = Math.round(w / scale);
		int x = dev.g2xmc.client.ShoulderCamera.firstPerson() || span < 435 ? span / 2 - 88
				: dev.g2xmc.client.ShoulderCamera.left() ? 18 : span - 194;
		int y = Math.max(33, Math.round(.175f * h / scale));
		g.fill(x, y, x + 176, y + 31, 0xe016161b);
		g.fill(x, y, x + 3, y + 31, accent);
		g.fill(x + 10, y + 11, x + 20, y + 15, accent);
		g.fill(x + 13, y + 8, x + 17, y + 18, accent);
		g.text(font, state, x + 26, y + 8, 0xfffaf9f7, true);
		g.text(font, time, x + 168 - font.width(time), y + 8, accent, true);
		g.fill(x + 10, y + 23, x + 168, y + 26, 0xff484547);
		g.fill(x + 10, y + 23, x + 10 + bar, y + 26, accent);
		if (!held && seconds > 0) {
			String hint = "超时召回营地 · 无可用营地将死亡";
			g.text(font, hint, x + 88 - font.width(hint) / 2, y + 35, 0xffffffff, true);
		}
		g.pose().popMatrix();
	}

	/** Both camera modes must use the same live skill state. */
	public static boolean ultraReady() {
		String id = ClientProfile.active();
		return Characters.exists(id) && FieldSkillDial.ultra(Characters.of(id));
	}

	/** Carried slots, excluding equipment and offhand. */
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
		int railWidth = 138;
		int railX = width - railWidth - 32 + (int) Math.round(motion.x() * .5);
		boolean wide = true;
		boolean shieldEnabled = ClientCombat.shieldEnabled();
		int railY = height - FieldHudLayout.instrument(0, wide, shieldEnabled).bottom()
				- 29 + (int) Math.round(motion.y() * .5);
		var player = minecraft.player;
		FieldStatusInstrument.Vitals vitals = new FieldStatusInstrument.Vitals(
				player.getHealth(), player.getMaxHealth(), player.getAbsorptionAmount(),
				player.hasEffect(MobEffects.POISON), player.hasEffect(MobEffects.WITHER));
		FieldStatusInstrument.Hunger hunger = new FieldStatusInstrument.Hunger(
				ClientCombat.food(player.getFoodData().getFoodLevel()),
				ClientCombat.saturation(player.getFoodData().getSaturationLevel()),
				player.hasEffect(MobEffects.HUNGER));
		FieldHudLayout.Instrument instrument = FieldHudLayout.instrument(railY, wide, shieldEnabled);
		var xp = FieldHudLayout.xpUnderPanel(railX, railWidth - 4, instrument.bottom());
		int y = instrument.lifeY() - 34;
		int ammoX = railX - 53;
		int ammoWidth = 48;
		int slot = ClientCombat.activeSlot();
		String weapon = ClientCombat.name(slot);
		boolean drawn = slot >= 0 && !weapon.isEmpty();
		boolean equipped = ClientCombat.firstWeapon() >= 0;
		int capacity = drawn ? ClientCombat.capacity(slot) : 0;
		int rounds = drawn ? Math.max(0, ClientCombat.magazines(slot)) : 0;
		String title = drawn ? weapon : equipped ? "武器已收起" : "武器槽为空";
		centerAmmoText(g, font, title, ammoX - 22, y + 11, ammoWidth + 22, INK);
		if (capacity > 0) {
			String magazine = Integer.toString(rounds);
			drawAmmoValue(g, font, magazine, ammoX, y + 26, ammoWidth,
					rounds == 0 ? EMPTY : rounds * 5 <= capacity ? AMBER : WHITE, 4);
			g.fill(ammoX + 4, y + 45, ammoX + ammoWidth - 4, y + 46, INK);
			// Never substitute capacity or the held inventory stack's unrelated reserve.
			int mirroredReserve = ClientCombat.reserve(slot);
			String reserve = mirroredReserve >= 0 ? Integer.toString(mirroredReserve)
					: mirroredReserve == ClientCombat.RESERVE_UNLIMITED ? "∞" : "—";
			drawAmmoValue(g, font, reserve, ammoX, y + 49, ammoWidth, INK, 3);
			centerAmmoText(g, font, ClientCombat.isAutomatic(slot) ? "AUTO" : "SEMI",
					ammoX, y + 67, ammoWidth, DIM);
		} else {
			String status = !drawn ? "—" : slot == WeaponLoadout.MELEE ? "近战" : "—";
			g.text(font, status, ammoX, y + 32, DIM, true);
		}

		if ("mmj".equals(ClientProfile.active())) {
			int pct = ClientCombat.painPercent();
			int color = pct >= 85 ? 0xFFFF694D : ClientCombat.guarding() ? 0xFFFFCA52 : 0xFFD7C799;
			int py = railY - 16;
			g.fill(railX, py, railX + railWidth, py + 14, 0xAF171418);
			g.fill(railX, py + 11, railX + railWidth * pct / 100, py + 14, color);
			for (int i = 1; i < 10; i++) {
				int x = railX + railWidth * i / 10;
				g.fill(x, py + 11, x + 1, py + 14, 0xBD201A17);
			}
			g.text(font, (ClientCombat.guarding() && railWidth > 84 ? "举盾 · " : "") + "忍痛 " + pct + "%", railX + 1, py + 1, color, true);
		}
		FieldStatusInstrument.render(g, font, railX, railY, railWidth, vitals,
				ClientCombat.stamina(), ClientCombat.staminaMax(), shieldEnabled, ClientCombat.shield(),
				hunger, backpack, minuteOfDay, wide);
		renderExperience(g, font, xp, player.experienceProgress, player.experienceLevel);
		// Keep a small right margin; at 624 px the strip was flush with the edge.
		weaponStrip.render(g, font, width - 4, height, y, wide);
		int aidX = railX + railWidth + 1, aidY = instrument.bottom() - 10;
		int aid = ClientCombat.aid(), tint = aid == 0 ? EMPTY : WHITE;
		g.fill(aidX, aidY + 2, aidX + 10, aidY + 9, 0xC8292624);
		g.fill(aidX + 4, aidY + 3, aidX + 6, aidY + 8, tint);
		g.fill(aidX + 2, aidY + 5, aidX + 8, aidY + 6, tint);
		g.text(font, Integer.toString(aid), aidX + 11, aidY, tint, true);
		renderOperator(g, font, operator, 26 + (int) Math.round(motion.x() * .4), height - 50);
		if (!player.hasAttached(dev.g2xmc.combat.Downed.WINDOW)) {
			FieldSkillDial.render(g, font, minecraft, width, height, operator);
		}
	}

	private int hitFlags;
	private int hitTick;
	private net.minecraft.world.phys.Vec3 hitPoint;

	public void confirmHit(Minecraft client, ShotHitPayload packet) {
		if (client.player == null || !CombatHudState.combatMode(client)) return;
		int tick = client.player.tickCount;
		hitFlags = (tick == hitTick ? hitFlags : 0) | packet.flags();
		hitTick = tick;
		hitPoint = packet.point();
	}

	private void drawHit(GuiGraphicsExtractor g, int x, int y) {
		boolean weak = (hitFlags & ShotHitPayload.WEAK) != 0;
		boolean crit = (hitFlags & ShotHitPayload.CRIT) != 0;
		int color = weak ? 0xffff6351 : crit ? 0xffffcf55 : WHITE;
		for (int s = -1; s <= 1; s += 2) {
			for (int d = -1; d <= 1; d += 2) {
				for (int i = 4; i < (crit ? 10 : 8); i++) {
					int px = x + i*s, py = y + i*d;
					g.fill(px-1, py-1, px+2, py+2, 0x73000000);
					g.fill(px, py, px+1, py+1, color);
				}
				if (crit) g.fill(x+10*s-1, y+10*d-1, x+10*s+2, y+10*d+2, color);
			}
			for (int i = 0; i <= 4; i++) {
				int px = x + s*i;
				if (weak) g.fill(px, y-13+i, px+1, y-11+i, color);
				if ((hitFlags & ShotHitPayload.REAR) != 0) g.fill(px, y+12-i, px+1, y+14-i, 0xff6bf2ed);
			}
		}
	}

	private void renderReticle(GuiGraphicsExtractor g, Font font, float width, float height,
			net.minecraft.client.Camera view, ClientAim.Frame aim) {
		int cx = Math.round(width / 2), cy = Math.round(height / 2);
		var visual = ClientCombat.weaponVisual(ClientCombat.activeSlot());
		if (aim == null || aim.hit() == null || visual == null || dev.g2xmc.client.MotionView.skillCamera()) {
			for (int i = 0; i < 4; i++) {
				g.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, WHITE);
				g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, WHITE);
			}
			return;
		}
		g.fill(cx-1, cy-1, cx+2, cy+2, 0x60000000);
		g.fill(cx, cy, cx+1, cy+1, 0xbfffffff);
		var hit = aim.hit();
		var screen = ClientAim.project(view, hit.point(), width, height);
		int x = (int)Math.round(screen.x()), y = (int)Math.round(screen.y());
		if (screen.outside()) {
			int dx = Integer.signum(cx-x), dy = Integer.signum(cy-y);
			boolean horizontal = Math.abs(x-cx)*height >= Math.abs(y-cy)*width;
			for (int i=0; i<6; i++) {
				if (horizontal) g.fill(x+dx*i,y-i,x+dx*i+1,y+i+1,AMBER);
				else g.fill(x-i,y+dy*i,x+i+1,y+dy*i+1,AMBER);
			}
			return;
		}
		boolean camera = "camera".equals(visual.getPath());
		double f = height * .5 / Math.tan(Math.toRadians(Math.clamp(view.getFov(), 1, 175)) * .5);
		double half = camera ? Math.acos(dev.g2xmc.skill.AyaKit.cameraMinCos()) : Math.toRadians(ClientCombat.spread());
		int r = Math.clamp((int)Math.round(f * Math.tan(half)), camera ? 16 : 4, Math.max(16,(int)(height*.36)));
		// Keep a readable circular aim point even inside the wider viewfinder.
		int ring = camera ? Math.clamp(r/5, 8, 19) : r;
		var pixels = new HudQuads(16 * (2 * ring + 1));
		for (int i = -ring; i <= ring; i++) {
			int j = (int)Math.round(Math.sqrt(ring*ring - i*i));
			for (int sign = -1; sign <= 1; sign += 2) {
				int a = x+sign*j, b = y+sign*j;
				pixels.fill(x+i, b+sign, x+i+1, b+sign+1, 0x89000000);
				pixels.fill(a+sign, y+i, a+sign+1, y+i+1, 0x89000000);
				pixels.fill(x+i, b, x+i+1, b+1, WHITE);
				pixels.fill(a, y+i, a+1, y+i+1, WHITE);
			}
		}
		pixels.submit(g);
		if (camera) {
			for (int a : new int[]{-1,1}) for (int b : new int[]{-1,1}) {
				mark(g, x+a*r-(a>0?12:0), y+b*r, 13, 1);
				mark(g, x+a*r, y+b*r-(b>0?12:0), 1, 13);
			}
		}
		if (hit.blocked()) g.fill(x-6, y-1, x+7, y+2, 0xffff7047);
		float range = ClientCombat.effectiveRange();
		if (range > 0) {
			double distance = hit.hit() ? (camera ? aim.next().tip() : aim.next().eye()).distanceTo(hit.point()) : -1;
			String label = (distance < 0 ? "—" : Math.round(distance)+"m") + "/" + Math.round(range)+"m";
			int px = Math.clamp(x + Math.clamp(r+6,24,70), 0, Math.max(0,(int)width-font.width(label)-4));
			g.text(font, label, px, Math.max(3, y-27), distance > range || hit.blocked() ? AMBER : WHITE, true);
		}
	}

	private static void mark(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0x99171A20);
		g.fill(x, y, x + w, y + h, WHITE);
	}

	private static void renderOperator(GuiGraphicsExtractor g, Font font, Characters.Def operator, int x, int y) {
		if (operator == null) return;
		int rank = ClientCombat.ascension();
		String level = "LV." + ClientCombat.level() + (rank == 0 ? "" : "  +" + rank);
		String name = switch (operator.id()) {
			case "mmj" -> "MOMIJI";
			case "ten" -> "TENSHI";
			case "yuk" -> "YUUKA";
			case "res" -> "REISEN";
			default -> operator.id().toUpperCase(java.util.Locale.ROOT);
		};
		int red = 0xFFFF6761;
		int pct = ClientCombat.experiencePercent();
		g.fill(x, y - 7, x + 64, y - 4, 0x8025191B);
		g.fill(x, y - 7, x + 64 * pct / 100, y - 4, red);
		g.fill(x, y - 4, x + 64, y - 3, 0xCFEBD6C8);
		g.fill(x + 63, y - 46, x + 64, y - 3, 0xCFEBD6C8);
		String percent = pct + "%";
		g.text(font, percent, x + 61 - font.width(percent), y - 31, WHITE, true);
		g.text(font, name, x, y, red, true);
		g.text(font, level, x + font.width(name) + 5, y, red, true);
		String title = switch (operator.id()) {
			case "ten" -> "比那名居天子";
			case "nue" -> "封兽鵺";
			case "yuk" -> "风见幽香";
			case "res" -> "铃仙";
			default -> operator.display();
		};
		g.text(font, title, x, y - 18, WHITE, true);
		// Slashed field insignia. Its six bars remain readable with a pixel font.
		var pixels = new HudQuads(64);
		for (int i = 0; i < 6; i++) {
			int h = 15 - Math.abs(i - 2) * 3;
			for (int j = 0; j < h; j++) {
				int a = x + i * 5 - j / 2, b = y - 43 + i + j;
				pixels.fill(a, b, a + (j + 3 < h ? 4 : 2), b + 1, 0xDFCC4139);
			}
		}
		pixels.submit(g);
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
		var pixels = new HudQuads(digits.length() * 15);
		for (int i = 0; i < digits.length(); i++) {
			int glyph = DIGITS[digits.charAt(i) - '0'];
			for (int row = 0; row < 5; row++) {
				for (int col = 0; col < 3; col++) {
					if ((glyph & (1 << (14 - row * 3 - col))) != 0) {
						int px = x + i * (scale * 3 + 2) + col * scale + (4 - row) / 2;
						pixels.fill(px, y + row * scale, px + scale, y + row * scale + scale, color);
					}
				}
			}
		}
		pixels.submit(g);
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
