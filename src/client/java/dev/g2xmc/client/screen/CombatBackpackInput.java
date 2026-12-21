package dev.g2xmc.client.screen;

import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.combat.CombatBackpackMenu;
import dev.g2xmc.combat.CombatBackpackNetwork;
import dev.g2xmc.combat.CombatContainerPolicy;
import dev.g2xmc.combat.CombatHandPolicy;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * Handles the player's vanilla inventory binding before vanilla consumes it.
 *
 * <p>On eligible combat connections the key opens the server-owned combat
 * backpack, preserving rebinds and mouse bindings. On every other managed
 * combat connection it is swallowed so the vanilla inventory screen cannot
 * open. Outside combat, or for creative/spectator players, the key is left
 * untouched for vanilla.
 */
public final class CombatBackpackInput {
	private CombatBackpackInput() {
	}

	public static void init() {
		ClientTickEvents.START_CLIENT_TICK.register(CombatBackpackInput::beforeVanillaInventory);
	}

	private static void beforeVanillaInventory(Minecraft client) {
		if (client.player == null || client.level == null) {
			return;
		}
		CombatHandPolicy.Stance stance =
				CombatHandPolicy.stance(ClientCombat.isActive(), ClientCombat.activeSlot());
		if (!CombatContainerPolicy.refusesVanillaContainer(
				CombatHandPolicy.isManagedPlayer(client.player), stance)) {
			return;
		}
		// Combat may have begun while a vanilla container screen was already open.
		if (client.gui.screen() instanceof AbstractContainerScreen<?> screen
				&& !(screen.getMenu() instanceof CombatBackpackMenu)) {
			screen.onClose();
		}
		if (client.gui.screen() != null || client.player.containerMenu != client.player.inventoryMenu) {
			return;
		}
		boolean backpackAvailable =
				ClientPlayNetworking.canSend(CombatBackpackNetwork.OpenPayload.TYPE)
						&& ClientPlayNetworking.canSend(CombatBackpackNetwork.EatPayload.TYPE);
		boolean requested = false;
		while (client.options.keyInventory.consumeClick()) {
			requested = true;
		}
		if (requested && backpackAvailable) {
			ClientPlayNetworking.send(CombatBackpackNetwork.OpenPayload.INSTANCE);
		}
	}
}
