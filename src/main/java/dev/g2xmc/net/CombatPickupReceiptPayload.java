package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.CombatManualPickup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Optional S2C receipt for the exact server-processed pickup intent. */
public record CombatPickupReceiptPayload(int menuId, long session, long request, int outcomeCode)
		implements CustomPacketPayload {
	public static final Type<CombatPickupReceiptPayload> TYPE =
			new Type<>(G2xmc.id("combat_pickup_receipt_v1"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatPickupReceiptPayload> CODEC =
			CustomPacketPayload.codec((payload, buffer) -> {
				buffer.writeVarInt(payload.menuId());
				buffer.writeLong(payload.session());
				buffer.writeLong(payload.request());
				buffer.writeVarInt(payload.outcomeCode());
			}, buffer -> new CombatPickupReceiptPayload(buffer.readVarInt(), buffer.readLong(),
					buffer.readLong(), buffer.readVarInt()));

	public CombatPickupReceiptPayload {
		if (menuId <= 0 || session <= 0 || request <= 0
				|| outcomeCode <= 0 || outcomeCode > CombatManualPickup.Outcome.values().length) {
			throw new IllegalArgumentException("Invalid pickup receipt");
		}
	}

	public boolean matches(int menuId, long session, long request) {
		return this.menuId == menuId && this.session == session && this.request == request;
	}

	/** Legacy clients still receive the original menu DataSlot. */
	public static void send(ServerPlayer player, CombatPickupReceiptPayload receipt) {
		if (ServerPlayNetworking.canSend(player, TYPE)) {
			ServerPlayNetworking.send(player, receipt);
		}
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
