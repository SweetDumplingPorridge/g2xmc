package dev.g2xmc.client;

import dev.g2xmc.client.screen.InventoryEmergencySlotPanel;
import dev.g2xmc.net.InventoryEmergencySlotPayload;
import dev.g2xmc.net.InventoryEmergencySlotStatePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import dev.g2xmc.net.GearOpenPayload;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;

/** 当前连接的应急格只读镜像；服务端快照到达前按钮不可用。 */
public final class InventoryEmergencySlotClient {
	private static ItemStack stack = ItemStack.EMPTY;
	private static long version;
	private static boolean known;

	private InventoryEmergencySlotClient() {
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(InventoryEmergencySlotStatePayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> apply(payload.stack(), payload.version())));
		ClientPlayConnectionEvents.DISCONNECT.register(
				(listener, client) -> client.execute(InventoryEmergencySlotClient::clear));
		// Preserve creative browsing and the mount inventory. Ordinary E (including a
		// rebound mouse button) goes straight to the server-owned twelve-slot bag.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			var p = client.player;
			if (p == null || client.gameMode == null || client.gui.screen() != null
					|| client.gameMode.isServerControlledInventory() || p.hasInfiniteMaterials()
					|| p.isSpectator() || ClientCombat.isActive() || p.containerMenu != p.inventoryMenu
					|| !ClientPlayNetworking.canSend(GearOpenPayload.TYPE)) return;
			if (client.options.keyInventory.consumeClick()) {
				client.getTutorial().onOpenInventory();
				ClientPlayNetworking.send(GearOpenPayload.INSTANCE);
			}
		});
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (screen instanceof InventoryScreen inventory) {
				new InventoryEmergencySlotPanel(client, inventory).install();
			}
		});
	}

	private static void apply(ItemStack next, long nextVersion) {
		stack = next == null || next.isEmpty() ? ItemStack.EMPTY : next.copy();
		version = nextVersion;
		known = true;
	}

	private static void clear() {
		stack = ItemStack.EMPTY;
		version = 0L;
		known = false;
	}

	public static boolean known() {
		return known;
	}

	public static ItemStack stack() {
		return stack;
	}

	public static boolean requestSnapshot() {
		if (!ClientPlayNetworking.canSend(InventoryEmergencySlotPayload.TYPE)) {
			return false;
		}
		clear();
		ClientPlayNetworking.send(InventoryEmergencySlotPayload.query());
		return true;
	}

	public static boolean sendSwap(int menuSlot) {
		if (!known || !ClientPlayNetworking.canSend(InventoryEmergencySlotPayload.TYPE)) {
			return false;
		}
		ClientPlayNetworking.send(new InventoryEmergencySlotPayload(menuSlot, version));
		return true;
	}
}
