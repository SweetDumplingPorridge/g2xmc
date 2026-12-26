package dev.g2xmc.client;

import java.util.List;

import dev.g2xmc.attachment.AttachmentGunsPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Client mirror of the equipped-gun attachment snapshot sent by the server. */
public final class ClientAttachments {
	private static boolean initialized;
	private static List<AttachmentGunsPayload.Slot> slots = List.of();

	private ClientAttachments() {
	}

	public static void ensureInit() {
		if (initialized) {
			return;
		}
		initialized = true;
		ClientPlayNetworking.registerGlobalReceiver(AttachmentGunsPayload.TYPE, (payload, context) ->
				context.client().execute(() -> apply(payload)));
	}

	private static void apply(AttachmentGunsPayload payload) {
		slots = payload.slots();
	}

	public static List<AttachmentGunsPayload.Slot> slots() {
		return slots;
	}

	public static AttachmentGunsPayload.Slot slot(int index) {
		return index >= 0 && index < slots.size() ? slots.get(index) : null;
	}

	public static boolean known() {
		return !slots.isEmpty();
	}

	public static void reset() {
		slots = List.of();
	}
}
