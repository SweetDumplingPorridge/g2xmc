package dev.g2xmc.client.hud;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.waypoints.PartialTickSupplier;
import net.minecraft.world.waypoints.TrackedWaypoint.PitchDirection;
import dev.g2xmc.hud.FieldHudLayout;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;

/** Top-centre bearing scale and client waypoint markers drawn over the combat HUD. */
public final class FieldCompass {
	private static final int TICK = 0xCCD0D6D4;
	private static final int TICK_MAJOR = 0xFFF2EBDD;
	private static final int LINE = 0x6654616D;
	private static final int LABEL = 0xFFF2EBDD;
	private static final String[] CARDINALS = {"北", "东北", "东", "东南", "南", "西南", "西", "西北"};

	private FieldCompass() {
	}

	public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		Minecraft minecraft = Minecraft.getInstance();
		Entity cameraEntity = minecraft.getCameraEntity();
		if (minecraft.player == null || minecraft.level == null || cameraEntity == null) {
			return;
		}
		int width = g.guiWidth();
		int height = g.guiHeight();
		FieldHudLayout.Compass compass = FieldHudLayout.compass(width, height);
		Font font = minecraft.font;
		if (!FieldHudLayout.compassVisible(width, height)) return;
		drawTicks(g, font, compass, minecraft.gameRenderer.mainCamera().yRot());
		PartialTickSupplier time = entity -> deltaTracker.getGameTimeDeltaPartialTick(
				!entity.level().tickRateManager().isEntityFrozen(entity));
		minecraft.player.connection.getWaypointManager().forEachWaypoint(cameraEntity, waypoint -> {
			if (waypoint.id().left().filter(cameraEntity.getUUID()::equals).isPresent()) return;
			double angle = waypoint.yawAngleToCamera(cameraEntity.level(), minecraft.gameRenderer.mainCamera(), time);
			// Follow vanilla locator visibility and the icon style selected by its owner.
			if (angle <= -60 || angle > 60) return;
			int x = FieldHudLayout.compassX(compass.centerX(), compass.halfSpan(), angle);
			int y = compass.tickY() + 1;
			var icon = waypoint.icon();
			var style = minecraft.gui.hud.getWaypointStyles().get(icon.style);
			float distance = (float) Math.sqrt(waypoint.distanceSquared(cameraEntity));
			int color = icon.color.orElseGet(() -> ARGB.setBrightness(ARGB.color(255,
					waypoint.id().map(Object::hashCode, Object::hashCode)), 0.9F));
			g.blitSprite(RenderPipelines.GUI_TEXTURED, style.sprite(distance), x - 4, y - 4, 9, 9, color);
			var pitch = waypoint.pitchDirectionToCamera(cameraEntity.level(), minecraft.gameRenderer, time);
			if (pitch != PitchDirection.NONE) {
				boolean up = pitch == PitchDirection.UP;
				var arrow = Identifier.withDefaultNamespace("hud/locator_bar_arrow_" + (up ? "up" : "down"));
				g.blitSprite(RenderPipelines.GUI_TEXTURED, arrow, x - 3, y + (up ? -9 : 5), 7, 5);
			}
		});
	}

	private static void drawTicks(GuiGraphicsExtractor g, Font font, FieldHudLayout.Compass compass,
			double cameraYaw) {
		int y = compass.tickY();
		g.fill(compass.left(), y, compass.right(), y + 1, LINE);
		for (int i = 0; i < 4; i++) {
			g.fill(compass.centerX() - i, y + 6 + i, compass.centerX() + i + 1, y + 7 + i, 0xFFFFB638);
		}
		for (int bearing = 0; bearing < 360; bearing += 15) {
			double relative = FieldHudLayout.relativeBearing(bearing, cameraYaw);
			if (Math.abs(relative) > 90.0) {
				continue;
			}
			int x = FieldHudLayout.compassX(compass.centerX(), compass.halfSpan(), relative);
			boolean cardinal = bearing % 90 == 0;
			boolean major = bearing % 45 == 0;
			int length = cardinal ? 6 : major ? 4 : 2;
			g.fill(x, y, x + 1, y + length, cardinal ? TICK_MAJOR : TICK);
			if (major && (cardinal || compass.halfSpan() >= 95)) {
				String label = CARDINALS[bearing / 45];
				int labelWidth = font.width(label);
				int labelX = Math.clamp(x - labelWidth / 2, compass.left(), compass.right() - labelWidth);
				g.text(font, label, labelX, compass.top(), Math.abs(relative) < 6 ? 0xFFFFCA54 : LABEL, true);
			} else if (compass.halfSpan() >= 145 && !major) {
				String degrees = Integer.toString(bearing);
				g.text(font, degrees, x - font.width(degrees) / 2, compass.top() + 3, 0xB9F2EBDD, true);
			}
		}
	}

	/** Targets stay private to the accepting player. Distance and bearing follow local movement without new packets. */
	static String objective(GuiGraphicsExtractor g, int w, int h, net.minecraft.client.player.LocalPlayer p,
			net.minecraft.core.GlobalPos destination) {
		if (p.level().dimension() != destination.dimension()) {
			return destination.dimension() == net.minecraft.world.level.Level.OVERWORLD ? "主世界" : destination.dimension().identifier().getPath();
		}
		var there = destination.pos();
		Minecraft mc = Minecraft.getInstance();
		if (CombatHudState.visible(mc, w, h) && FieldHudLayout.compassVisible(w, h)) {
			var scale = FieldHudLayout.compass(w, h);
			double bearing = Math.toDegrees(Math.atan2(there.getX() + .5 - p.getX(), p.getZ() - there.getZ() - .5));
			double angle = FieldHudLayout.relativeBearing(bearing, mc.gameRenderer.mainCamera().yRot());
			int x = FieldHudLayout.compassX(scale.centerX(), scale.halfSpan(), Math.clamp(angle, -60, 60));
			int y = scale.tickY() + 4;
			for (int j = -3; j <= 3; j++) {
				int r = 3 - Math.abs(j);
				g.fill(x - r, y + j, x + r + 1, y + j + 1, 0xFFFFC459);
			}
		}
		return dev.g2xmc.net.DailyTracker.direction(p.blockPosition(), there);
	}
}
