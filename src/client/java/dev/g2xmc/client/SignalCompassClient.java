package dev.g2xmc.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.g2xmc.net.SignalCompassPayload;
import dev.g2xmc.world.camp.FieldScan;
import dev.g2xmc.world.camp.SignalCompassState.Mode;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class SignalCompassClient {
	private static SignalCompassPayload current;
	private static KeyMapping scan;

	private SignalCompassClient() {}

	public static void init() {
		scan = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.g2xmc.scan",
				InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, KeyMapping.Category.GAMEPLAY));
		ClientPlayNetworking.registerGlobalReceiver(SignalCompassPayload.TYPE, (payload, ctx) -> current = payload);
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> current = null);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (scan.consumeClick()) {
				if (client.gui.screen() != null || client.player == null || client.level == null
						|| !client.isWindowActive() || client.player.isSpectator()) continue;
				var signal = currentFor(client);
				if (signal == null || client.level.getGameTime() >= signal.readyAt()) request(false);
			}
		});
	}

	public static String key() { return scan.getTranslatedKeyMessage().getString(); }
	public static String target() {
		return (current == null ? Mode.UNEXPLORED : current.mode()).label;
	}
	public static void request(boolean cycle) {
		if (ClientPlayNetworking.canSend(FieldScan.Request.TYPE)) ClientPlayNetworking.send(new FieldScan.Request(cycle));
	}

	public static SignalCompassPayload currentFor(Minecraft mc) {
		return current != null && mc != null && mc.level != null
				&& current.dimension().equals(mc.level.dimension().identifier()) ? current : null;
	}
}
