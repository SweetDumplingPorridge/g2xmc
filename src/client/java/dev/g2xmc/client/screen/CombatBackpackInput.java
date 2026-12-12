package dev.g2xmc.client.screen;

import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.combat.CombatBackpackNetwork;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/** Use the player's vanilla inventory binding, only on eligible combat connections. */
public final class CombatBackpackInput {
	private CombatBackpackInput() {
	}

	public static void init() {
		ClientTickEvents.START_CLIENT_TICK.register(CombatBackpackInput::beforeVanillaInventory);
	}

	private static void beforeVanillaInventory(Minecraft client) {
		// Fabric calls this at the head of Minecraft.tick, before vanilla
		// handleKeybinds consumes keyInventory. Leave that queue alone otherwise.
		if (client.player == null || client.level == null || client.player.isSpectator()
				|| client.gui.screen() != null || client.player.containerMenu != client.player.inventoryMenu
				|| !ClientCombat.isActive()
				|| !ClientPlayNetworking.canSend(CombatBackpackNetwork.OpenPayload.TYPE)
				|| !ClientPlayNetworking.canSend(CombatBackpackNetwork.EatPayload.TYPE)) {
			return;
		}
		boolean requested = false;
		while (client.options.keyInventory.consumeClick()) {
			requested = true;
		}
		if (requested) {
			ClientPlayNetworking.send(CombatBackpackNetwork.OpenPayload.INSTANCE);
		}
	}
}
