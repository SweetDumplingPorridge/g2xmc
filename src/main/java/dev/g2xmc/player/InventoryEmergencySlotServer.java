package dev.g2xmc.player;

import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.EmergencyTreatment;
import dev.g2xmc.net.InventoryEmergencySlotPayload;
import dev.g2xmc.net.InventoryEmergencySlotStatePayload;
import dev.g2xmc.net.RequestBudget;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 服务端入口：只接受本人的生存背包和非战斗装备菜单。
 * 光标与空位都由服务端读取。
 */
public final class InventoryEmergencySlotServer {

	private InventoryEmergencySlotServer() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(
				InventoryEmergencySlotPayload.TYPE, InventoryEmergencySlotPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(
				InventoryEmergencySlotStatePayload.TYPE, InventoryEmergencySlotStatePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(InventoryEmergencySlotPayload.TYPE,
				(payload, context) -> context.server().execute(
						() -> accept(context.player(), payload)));
	}

	private static void accept(ServerPlayer player, InventoryEmergencySlotPayload payload) {
		if (player == null || !payload.valid()
				|| !RequestBudget.tryConsume(player.getUUID(),
						player.level().getGameTime(), RequestBudget.Channel.EMERGENCY_SLOT)) {
			return;
		}
		if (!canUseInventory(player)) {
			return;
		}
		if (payload.isQuery()) {
			sendState(player);
			return;
		}
		if (payload.version() != EmergencySlot.version(player)) {
			sendState(player);
			return;
		}

		var menu = player.containerMenu;
		exchange(player, payload.menuSlot());
		menu.broadcastChanges();
		sendState(player);
	}

	static boolean exchange(ServerPlayer player, int action) {
		var menu = player.containerMenu;
		ItemStack outgoing = EmergencySlot.get(player);
		ItemStack carried = menu.getCarried();
		if (action >= 0) return carried.isEmpty() && EmergencySlot.swap(player, action);
		if (action == InventoryEmergencySlotPayload.QUICK_MOVE) {
			return carried.isEmpty() && !outgoing.isEmpty()
					&& EmergencySlot.swap(player, player.getInventory().getFreeSlot());
		}
		if (action != InventoryEmergencySlotPayload.CURSOR
				|| (outgoing.isEmpty() && carried.isEmpty())
				|| !EmergencySlot.replace(player, outgoing, carried)) return false;
		menu.setCarried(outgoing);
		return true;
	}

	private static boolean canUseInventory(ServerPlayer player) {
		return ActionGate.canAct(player)
				&& !CombatState.isActive(player.getUUID())
				&& !EmergencyTreatment.busy(player)
				&& (player.containerMenu == player.inventoryMenu
					|| player.containerMenu instanceof dev.g2xmc.equipment.GearMenu gear && !gear.field())
				&& player.containerMenu.stillValid(player)
				&& !player.isUsingItem();
	}

	private static void sendState(ServerPlayer player) {
		ItemStack stack = EmergencySlot.get(player);
		ServerPlayNetworking.send(player, new InventoryEmergencySlotStatePayload(
				stack, EmergencySlot.version(player)));
	}
}
