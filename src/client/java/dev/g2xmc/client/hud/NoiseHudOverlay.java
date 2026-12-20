package dev.g2xmc.client.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.g2xmc.net.NoiseHudPayload;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.noise.NoiseHudView;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Read-only debug list for the existing noise HUD snapshot (D112). */
public final class NoiseHudOverlay implements HudElement {
	private static final int PADDING = 4;
	private static final int LINE_HEIGHT = 10;
	private static final int BG = 0x99000000;
	private static final int TITLE = 0xFFF2EBDD;
	private static final int INK = 0xFFD0D6D4;

	private NoiseHudOverlay() {
	}

	public static NoiseHudOverlay create() {
		return new NoiseHudOverlay();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		if (!NoiseHudView.active() || graphics == null) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null) {
			return;
		}
		List<NoiseHudPayload.Entry> entries = NoiseHudView.entriesForDimension(minecraft.level.dimension().identifier());
		List<String> lines = new ArrayList<>();
		lines.add("噪音 " + entries.size());
		for (int i = entries.size() - 1; i >= 0; i--) {
			NoiseHudPayload.Entry entry = entries.get(i);
			lines.add(line(entry));
		}
		Font font = minecraft.font;
		int width = 0;
		for (String line : lines) {
			width = Math.max(width, font.width(line));
		}
		int x = 6;
		int y = 6;
		int boxWidth = width + PADDING * 2;
		int boxHeight = lines.size() * LINE_HEIGHT + PADDING * 2;
		graphics.fill(x - 2, y - 2, x - 2 + boxWidth, y - 2 + boxHeight, BG);
		graphics.text(font, lines.get(0), x, y, TITLE, true);
		for (int i = 1; i < lines.size(); i++) {
			graphics.text(font, lines.get(i), x, y + i * LINE_HEIGHT, INK, true);
		}
	}

	private static String line(NoiseHudPayload.Entry entry) {
		NoiseKind kind = entry.kind();
		return String.format(Locale.ROOT, "%s r=%.1f (%.0f,%.0f,%.0f) #%d",
				kind.name(), entry.radius(), entry.x(), entry.y(), entry.z(), entry.sequence());
	}
}
