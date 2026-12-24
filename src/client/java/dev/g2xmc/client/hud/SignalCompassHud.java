package dev.g2xmc.client.hud;

import dev.g2xmc.client.SignalCompassClient;
import dev.g2xmc.net.SignalCompassPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class SignalCompassHud implements HudElement {
	private static final int PADDING_X = 4;
	private static final int PADDING_Y = 3;
	private static final int Y = 28;
	private static final int BG = 0x99000000;
	private static final int TEXT = 0xFFE8E4D1;

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		if (graphics == null) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null) {
			return;
		}
		if (!SignalCompassClient.holdingCompass(minecraft.player)) {
			return;
		}
		SignalCompassPayload payload = SignalCompassClient.currentFor(minecraft);
		if (payload == null) {
			return;
		}
		String line = SignalCompassClient.hudLine(minecraft.player, payload);
		Font font = minecraft.font;
		int textWidth = font.width(line);
		int x = (graphics.guiWidth() - textWidth) / 2;
		graphics.fill(x - PADDING_X, Y - PADDING_Y, x + textWidth + PADDING_X,
				Y + 9 + PADDING_Y, BG);
		graphics.text(font, line, x, Y, TEXT, true);
	}
}
