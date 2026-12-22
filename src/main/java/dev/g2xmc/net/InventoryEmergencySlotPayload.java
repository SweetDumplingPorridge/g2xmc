package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S：查询应急格快照，或在版本仍匹配时请求与光标或普通背包格交换，或快速取回。 */
public record InventoryEmergencySlotPayload(int menuSlot, long version) implements CustomPacketPayload {
	public static final int QUERY = -1;
	public static final int CURSOR = -2;
	public static final int QUICK_MOVE = -3;
	public static final Type<InventoryEmergencySlotPayload> TYPE =
			new Type<>(G2xmc.id("inventory_emergency_slot_v1"));

	public static final StreamCodec<RegistryFriendlyByteBuf, InventoryEmergencySlotPayload> CODEC =
			CustomPacketPayload.codec((payload, buffer) -> {
				buffer.writeVarInt(payload.menuSlot());
				buffer.writeLong(payload.version());
			}, buffer -> new InventoryEmergencySlotPayload(buffer.readVarInt(), buffer.readLong()));

	public static InventoryEmergencySlotPayload query() {
		return new InventoryEmergencySlotPayload(QUERY, 0L);
	}

	public boolean isQuery() {
		return menuSlot == QUERY;
	}

	public boolean valid() {
		return menuSlot == QUERY || menuSlot == CURSOR || menuSlot == QUICK_MOVE
				|| (menuSlot >= 0 && menuSlot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
