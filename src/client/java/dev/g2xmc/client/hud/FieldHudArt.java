package dev.g2xmc.client.hud;

import dev.g2xmc.G2xmc;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The original HUD textures used with permission, independent of the live HUD readouts. */
final class FieldHudArt {
	private static final Identifier AYA = hudTexture("portrait_aya");
	private static final Identifier[] CLOCKS = new Identifier[12];
	private static final int MINUTES_PER_DAY = 24 * 60;
	static {
		for (int i = 0; i < CLOCKS.length; i++) {
			int ordinal = i + 1;
			CLOCKS[i] = hudTexture("time_" + (ordinal < 10 ? "00" : "0") + ordinal);
		}
	}

	private FieldHudArt() {
	}

	private static Identifier hudTexture(String stem) {
		return G2xmc.id("textures/gui/hud/" + stem + ".png");
	}

	static void portrait(GuiGraphicsExtractor g, int x, int y, int width, int height) {
		// Crop only the unused padding of the authorised source. Centre the original aspect
		// ratio within the same wide/compact envelope as the fallback silhouette.
		int sourceWidth = 181;
		int sourceHeight = 230;
		int drawnWidth = Math.min(width, Math.round((float) height * sourceWidth / sourceHeight));
		int drawnHeight = Math.min(height, Math.round((float) drawnWidth * sourceHeight / sourceWidth));
		g.blit(RenderPipelines.GUI_TEXTURED, AYA, x + (width - drawnWidth) / 2,
				y + (height - drawnHeight) / 2, 31, 22, drawnWidth, drawnHeight,
				sourceWidth, sourceHeight, 256, 256);
	}

	static void clock(GuiGraphicsExtractor g, int center, int y, int minuteOfDay, boolean wide) {
		// Own civil double-hours, not the original title's runtime clock logic.
		int slot = ((minuteOfDay + 60) % MINUTES_PER_DAY) / 120;
		// All twelve source alpha bounds fit inside this common padded crop.
		// The old 11/13 px rendering was technically present but read as missing on
		// the real client; scale it up so the hour art is legible at 1280/1920/624.
		int shownHeight = wide ? 20 : 16;
		int shownWidth = Math.round(shownHeight * 44f / 63);
		g.blit(RenderPipelines.GUI_TEXTURED, CLOCKS[slot], center - shownWidth / 2, y,
				18, 1, shownWidth, shownHeight, 44, 63, 64, 64);
	}

	static String clockText(int minuteOfDay) {
		if (minuteOfDay < 0) return "—";
		return twoDigits(minuteOfDay / 60) + ":" + twoDigits(minuteOfDay % 60);
	}

	private static String twoDigits(int n) {
		return n < 10 ? "0" + n : Integer.toString(n);
	}
}
