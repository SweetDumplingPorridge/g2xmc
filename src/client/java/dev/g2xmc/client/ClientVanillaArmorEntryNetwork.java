package dev.g2xmc.client;

import dev.g2xmc.equipment.VanillaArmorEntryGate;
import dev.g2xmc.equipment.VanillaArmorEntryNetwork;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class ClientVanillaArmorEntryNetwork {
	private ClientVanillaArmorEntryNetwork() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(VanillaArmorEntryNetwork.TYPE,
				(payload, context) -> context.client().execute(() ->
						VanillaArmorEntryGate.applyClientLock(payload.locked())));

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
				client.execute(VanillaArmorEntryGate::resetClient));
	}
}
