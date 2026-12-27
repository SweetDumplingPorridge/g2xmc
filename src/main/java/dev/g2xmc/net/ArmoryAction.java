package dev.g2xmc.net;

import java.util.UUID;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ArmoryAction(int menuId, long version, String action, UUID id, int slot)
		implements CustomPacketPayload {
	public static final String EQUIP = "equip";
	public static final String STORE = "store";
	public static final String EXCHANGE = "exchange";
	public static final String PAGE = "page";
	public static final String FIT = "fit";
	public static final String PART = "part";
	private static final int MAX_ACTION_CHARS = 16;

	public static final CustomPacketPayload.Type<ArmoryAction> TYPE =
			new CustomPacketPayload.Type<>(G2xmc.id("armory_action_v1"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ArmoryAction> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeVarInt(payload.menuId());
				buffer.writeLong(payload.version());
				buffer.writeUtf(payload.action(), MAX_ACTION_CHARS);
				buffer.writeUUID(payload.id());
				buffer.writeVarInt(payload.slot());
			},
			buffer -> new ArmoryAction(buffer.readVarInt(), buffer.readLong(),
					PacketBounds.string(buffer, MAX_ACTION_CHARS, "armory action"),
					buffer.readUUID(), buffer.readVarInt()));

	public ArmoryAction {
		action = action == null ? "" : action;
		id = id == null ? ArmorySnapshot.ZERO_ID : id;
	}

	public boolean valid() {
		if (menuId <= 0 || version < 0) {
			return false;
		}
		return switch (action) {
			case EQUIP -> !ArmorySnapshot.ZERO_ID.equals(id)
					&& slot >= 0 && slot < dev.g2xmc.combat.WeaponLoadout.MELEE;
			case STORE, EXCHANGE -> !ArmorySnapshot.ZERO_ID.equals(id);
			case FIT -> !ArmorySnapshot.ZERO_ID.equals(id) && slot >= 0 && slot < ArmorySnapshot.MAX_PARTS;
			case PAGE -> ArmorySnapshot.ZERO_ID.equals(id) && slot >= 0;
			case PART -> ArmorySnapshot.ZERO_ID.equals(id)
					&& slot >= 0 && slot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE;
			default -> false;
		};
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
