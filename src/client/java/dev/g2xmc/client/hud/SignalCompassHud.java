package dev.g2xmc.client.hud;

import dev.g2xmc.client.SignalCompassClient;
import dev.g2xmc.world.camp.SignalCompassState;
import dev.g2xmc.world.camp.SignalCompassState.Mode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class SignalCompassHud {
	private final FieldMap map = new FieldMap();

	void draw(GuiGraphicsExtractor g, Minecraft client) {
		var signal = SignalCompassClient.currentFor(client);
		if (signal == null || g.guiWidth() < 310 || g.guiHeight() < 210) return;
		var font = client.font;
		long remaining = Math.clamp(signal.readyAt() - client.level.getGameTime(), 0, SignalCompassState.COOLDOWN);
		int ink = signal.mode() == Mode.MARKER ? 0xffff7566 : signal.mode() == Mode.ACTIVE ? 0xff65f9cd : 0xffffc247;
		map.draw(g, client.level, client.player.blockPosition());
		g.fill(7, 12, 75, 13, 0x90e5eee8);
		g.fill(7, 46, 75, 47, 0x50779597);
		g.fill(41, 13, 42, 79, 0x50779597);
		g.fill(7, 80, 75, 82, 0xc0041119);
		g.fill(7, 80, 75 - (int)(remaining * 68 / SignalCompassState.COOLDOWN), 82, ink);
		g.text(font, "N", 39, 3, 0xffe4eeee, true);
		double yaw = Math.toRadians(client.gameRenderer.mainCamera().yRot());
		for (int i = 0; i <= 5; i++) {
			int dx = (int)Math.round(-Math.sin(yaw) * i), dz = (int)Math.round(Math.cos(yaw) * i);
			int w = i < 2 ? 2 : i < 4 ? 1 : 0;
			g.fill(41 + dx - w, 46 + dz - w, 42 + dx + w, 47 + dz + w, 0xfff6ffff);
		}
		String hint = remaining == 0 ? SignalCompassClient.key() + " " + signal.mode().label
				: ((remaining + 19) / 20) + "s " + (signal.searching() ? "搜索中" : signal.hasTarget()
					? (signal.approximate() ? "约" : "") + signal.bearing().label() : "无信号");
		if (remaining > 0 && signal.hasTarget()
				&& signal.bearing() != dev.g2xmc.world.camp.SignalCompassGeometry.Direction.HERE) {
			double a = signal.bearing().ordinal() * Math.PI / 4;
			for (int i = -4; i <= 4; i++) {
				double angle = a + i * .08;
				int x = 41 + (int)Math.round(Math.sin(angle) * 29);
				int y = 46 - (int)Math.round(Math.cos(angle) * 29);
				g.fill(x - 1, y - 1, x + 2, y + 2, ink);
			}
		}
		g.fill(7, 82, 75, 94, 0xb812161d);
		g.text(font, font.plainSubstrByWidth(hint, 65), 9, 84, ink, true);
	}
}
