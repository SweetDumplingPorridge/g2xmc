package dev.g2xmc.client.hud;

import dev.g2xmc.character.Characters;
import dev.g2xmc.client.ClientProfile;
import dev.g2xmc.client.ShoulderCamera;
import dev.g2xmc.client.MotionView;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Two presentations of the same skill clocks. Geometry is rasterized once into horizontal spans. */
final class FieldSkillDial {
	private static final List<Span> ARC = layout(true);
	private static final List<Span> RING = layout(false);
	private static final int GOLD = 0xFFF4BF56;
	private static final int VIOLET = 0xFFDD95EB;

	private FieldSkillDial() {}

	static boolean ultra(Characters.Def operator) {
		if (operator == null || operator.skills().size() < 2) return false;
		String id = operator.skills().get(1);
		return ClientProfile.isUnlocked(id) && SkillCooldownState.remainingSeconds(id) == 0;
	}

	private static double fraction(Characters.Def operator, int slot) {
		if (operator == null || operator.skills().size() <= slot) return 0;
		String id = operator.skills().get(slot);
		return ClientProfile.isUnlocked(id) ? SkillCooldownState.readyFraction(id) : 0;
	}

	static void render(GuiGraphicsExtractor g, Font font, Minecraft mc, int width, int height, Characters.Def operator) {
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		var frame = MotionView.frame(mc.player.getId(), partial);
		if (frame != null && (frame.boosted() || frame.suit())) {
			duration(g, font, width, height, frame);
			return;
		}
		boolean first = ShoulderCamera.firstPerson() || !mc.gameRenderer.mainCamera().isDetached();
		int x = width / 2, y = height * 82 / 100;
		var pixels = new HudQuads((first ? ARC : RING).size() + width / 6);
		if (first) {
			int span = width / 4;
			for (int side = -1; side <= 1; side += 2) {
				for (int i = 22; i < span; i += 3) {
					int d = (i * i * 12) / (span * span);
					int a = x + side * i;
					pixels.fill(a - 1, y + d, a + 2, y + d + 1, 0x8AE2E3DF);
				}
			}
		} else {
			var back = mc.player.getPosition(partial).add(0, mc.player.isCrouching() ? 1 : 1.24, 0);
			var projected = mc.gameRenderer.projectPointToScreen(back);
			int side = ShoulderCamera.left() ? 1 : -1;
			x = Math.clamp((int) Math.round((1 + projected.x) * width / 2) + side * 18, 25, width - 25);
			y = Math.clamp((int) Math.round((1 - projected.y) * height / 2), 48, height - 40);
			if (Math.abs(x - width / 2) < 44 && Math.abs(y - height / 2) < 35) x = width / 2 + side * 48;
		}
		double skill = fraction(operator, 0), ultimate = fraction(operator, 1);
		for (var span : first ? ARC : RING) {
			int color = switch (span.band) {
				case 2 -> span.fraction <= ultimate ? GOLD : 0x764B3820;
				case 1 -> span.fraction <= skill ? VIOLET : 0x84583D62;
				case 0 -> 0xB5C1C3BA;
				default -> 0x72101921;
			};
			pixels.fill(x + span.from, y + span.y, x + span.to, y + span.y + 1, color);
		}
		pixels.submit(g);
		if (ultra(operator)) {
			g.pose().pushMatrix();
			g.pose().translate((float) x, (float) y);
			float scale = first ? 1 : .9f;
			g.pose().scale(scale, scale);
			g.text(font, "ULTRA", -font.width("ULTRA") / 2, -4, 0xFFFFF3D8, true);
			g.pose().popMatrix();
		}
	}

	// This clock measures the active effect. Its duration comes from the server after stat scaling.
	private static void duration(GuiGraphicsExtractor g, Font font, int width, int height, MotionView.Frame frame) {
		float ticks = Math.max(0, frame.sceneTicks() - frame.age());
		double remaining = ticks / Math.max(1, frame.sceneTicks());
		int x = width / 2 + 48;
		int y = height / 2 + 18;
		var pixels = new HudQuads(RING.size() + 48);
		if (frame.boosted()) {
			for (int i = 0; i < 12; i++) {
				int color = (42 - 3 * i) << 24 | 0xff6220;
				pixels.fill(i, i, width - i, i + 1, color);
				pixels.fill(i, height - i - 1, width - i, height - i, color);
				pixels.fill(i, i + 1, i + 1, height - i - 1, color);
				pixels.fill(width - i - 1, i + 1, width - i, height - i - 1, color);
			}
		}
		for (var s : RING) {
			if (s.band == 1) continue;
			int color = s.band == 2 ? (s.fraction <= remaining ? 0xfffdfbea : 0x66474747) : 0x7519242b;
			pixels.fill(x + s.from, y + s.y, x + s.to, y + s.y + 1, color);
		}
		pixels.submit(g);
		int tenths = (int) Math.ceil(ticks / 2);
		String value = tenths < 1000 ? tenths / 10 + "." + tenths % 10 : Integer.toString(tenths / 10);
		g.text(font, value, x - font.width(value) / 2, y - 4, 0xffffffff, true);
	}

	private record Span(int y, int from, int to, int band, double fraction) {}

	private static List<Span> layout(boolean first) {
		int radius = first ? 40 : 20;
		List<Span> spans = new ArrayList<>();
		for (int y = -radius; y < (first ? 0 : radius); y++) {
			int last = -1, start = 0;
			for (int x = -radius; x <= radius; x++) {
				double dx = x + .5, dy = (y + .5) * (first ? 1.8 : 1);
				double r = Math.hypot(dx, dy) / radius;
				int band = r > 1 ? -1 : r > .86 ? 2 : r > .81 ? -1 : r > .69 ? 1
						: r > .60 ? -1 : r > .54 ? 0 : 3;
				int key = band * 100;
				if (band == 1 || band == 2) {
					double angle = first ? Math.atan2(-dy, -dx) / Math.PI
							: (Math.atan2(dx, -dy) / (Math.PI * 2) + 1) % 1;
					double segment = angle * (band == 1 ? 12 : 20);
					if (segment % 1 < .08) key = -1;
					else key += (int) segment;
				}
				if (last == key) continue;
				if (last >= 0) spans.add(new Span(y, start, x, last / 100, (last % 100 + .5) / (last / 100 == 1 ? 12 : 20)));
				last = key;
				start = x;
			}
		}
		return List.copyOf(spans);
	}
}
