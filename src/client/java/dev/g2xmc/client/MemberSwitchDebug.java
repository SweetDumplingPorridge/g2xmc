package dev.g2xmc.client;

import dev.g2xmc.net.MemberSwitchDebugPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Client mirror of the server's per-connection K anywhere-switch debug flag. */
public final class MemberSwitchDebug {
	private static volatile boolean enabled;

	private MemberSwitchDebug() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(MemberSwitchDebugPayload.TYPE,
				(payload, context) -> context.client().execute(() -> enabled = payload.enabled()));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> enabled = false);
	}

	public static boolean enabled() {
		return enabled;
	}
}
