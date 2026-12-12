package dev.g2xmc.client.hud;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Two nested pixel arcs at the foot of the first-person field HUD. */
final class FieldSkillDial {
	static final int RADIUS = 28;

	private static final int INNER_SEGMENTS = 13;
	private static final int UNDERLAY = 0xB9111822;
	private static final int OUTER_DORMANT = 0xFF695934;
	private static final int COOLING = 0xFF483D59;
	private static final int SKILL_FILL = 0xFFC68BD8;
	private static final int FRAME = 0xD3AFAFA3;
	private static final int LABEL = 0xFFE8E4D1;

	private static final List<Span> OUTER = ring(RADIUS, 4, 17);
	private static final List<Span> INNER = ring(22, 3, INNER_SEGMENTS);
	private static final List<Span> KEYLINE = ring(17, 1, 1);
	private static final List<Span> SECOND_KEYLINE = ring(15, 1, 1);

	private FieldSkillDial() {
	}

	/**
	 * Draws from baseline - {@link #RADIUS} through baseline, centered on cx.
	 * The violet ring tracks recovery towards readiness; non-finite progress paints no fill.
	 * The muted gold ring reserves the ultimate position visually; it deliberately
	 * has no charge, ticks, or number until ultimate state is available to the client.
	 */
	static void render(GuiGraphicsExtractor g, Font font, int cx, int baseline,
			double skillProgress, String centerLabel) {
		int ready = Double.isFinite(skillProgress)
				? (int) Math.floor(Math.max(0.0, Math.min(1.0, skillProgress)) * INNER_SEGMENTS) : 0;
		for (Span span : OUTER) {
			draw(g, cx, baseline, span, OUTER_DORMANT);
		}
		for (Span span : INNER) {
			draw(g, cx, baseline, span, span.segment() < ready ? SKILL_FILL : COOLING);
		}
		for (Span span : KEYLINE) {
			draw(g, cx, baseline, span, FRAME);
		}
		for (Span span : SECOND_KEYLINE) {
			draw(g, cx, baseline, span, UNDERLAY);
		}
		g.fill(cx - 33, baseline - 1, cx - 17, baseline, FRAME);
		g.fill(cx + 17, baseline - 1, cx + 33, baseline, FRAME);

		int width = font.width(centerLabel);
		if (width > 0 && width <= 26) {
			g.text(font, centerLabel, cx - width / 2, baseline - 9, LABEL, true);
		}
	}

	private static void draw(GuiGraphicsExtractor g, int cx, int baseline, Span span, int color) {
		g.fill(cx + span.x0(), baseline + span.y(), cx + span.x1(), baseline + span.y() + 1, color);
	}

	/** Rasterize at pixel centres, once, into runs. This keeps curves round without one draw per pixel. */
	private static List<Span> ring(int radius, int thickness, int segments) {
		List<Span> spans = new ArrayList<>();
		for (int y = -radius; y < 0; y++) {
			int previous = -1;
			int start = -radius;
			for (int x = -radius; x <= radius; x++) {
				int next = segment(x, y, radius, thickness, segments);
				if (next == previous) {
					continue;
				}
				if (previous >= 0) {
					spans.add(new Span(start, x, y, previous));
				}
				start = x;
				previous = next;
			}
		}
		return List.copyOf(spans);
	}

	private static int segment(int x, int y, int radius, int thickness, int segments) {
		double px = x + 0.5;
		double py = -y - 0.5;
		double squaredDistance = px * px + py * py;
		int innerRadius = radius - thickness;
		if (squaredDistance < innerRadius * innerRadius || squaredDistance >= radius * radius) {
			return -1;
		}
		double arc = Math.atan2(py, -px) * segments / Math.PI;
		int segment = (int) arc;
		double offset = arc - segment;
		if ((segment > 0 && offset < 0.1) || (segment < segments - 1 && offset > 0.9)) {
			return -1;
		}
		return segment;
	}

	private record Span(int x0, int x1, int y, int segment) {
	}
}
