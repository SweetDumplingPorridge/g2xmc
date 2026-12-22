package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** S2C：应急格当前真实物品与槽版本；空栈也携带版本。 */
public record InventoryEmergencySlotStatePayload(ItemStack stack, long version)
		implements CustomPacketPayload {
	public static final Type<InventoryEmergencySlotStatePayload> TYPE =
			new Type<>(G2xmc.id("inventory_emergency_slot_state_v1"));

	public static final StreamCodec<RegistryFriendlyByteBuf, InventoryEmergencySlotStatePayload> CODEC =
			CustomPacketPayload.codec((payload, buffer) -> {
				ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, payload.stack());
				buffer.writeLong(payload.version());
			}, buffer -> new InventoryEmergencySlotStatePayload(
					ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer), buffer.readLong()));

	public InventoryEmergencySlotStatePayload {
		stack = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
