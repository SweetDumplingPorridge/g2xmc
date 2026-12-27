package dev.g2xmc.workstation;

import dev.g2xmc.G2xmc;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Bounded integer-only C2S requests; server menu owns kind, labels and validation. */
public final class WorkstationNetwork {
	public static final int PAGE = 1;
	public static final int APPLY = 2;
	public static final int DEPOSIT = 4;
	public static final int UNEQUIP = 5;

	private WorkstationNetwork() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Payload.TYPE, Payload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Payload.TYPE, (payload, context) ->
				context.server().execute(() -> {
					ServerPlayer player = context.player();
					if (!payload.valid() || player.containerMenu == null
							|| !(player.containerMenu instanceof WorkstationMenu menu)
							|| menu.containerId != payload.menuId()) {
						return;
					}
					menu.accept(player, payload);
				}));
	}

	public record Payload(int menuId, int op, int value, long session, long request,
			int quote)
			implements CustomPacketPayload {
		public Payload(int menuId, int op, int value, long session, long request) {
			this(menuId, op, value, session, request, 0);
		}

		public static final Type<Payload> TYPE = new Type<>(G2xmc.id("workstation_request_v2"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC =
				CustomPacketPayload.codec((payload, buffer) -> {
					buffer.writeVarInt(payload.menuId());
					buffer.writeByte(payload.op());
					buffer.writeVarInt(payload.value());
					buffer.writeLong(payload.session());
					buffer.writeLong(payload.request());
					buffer.writeVarInt(payload.quote());
				}, buffer -> new Payload(buffer.readVarInt(), buffer.readUnsignedByte(),
						buffer.readVarInt(), buffer.readLong(), buffer.readLong(),
						buffer.readVarInt()));

		public boolean valid() {
			return menuId > 0 && (op == PAGE || op == APPLY || op == DEPOSIT || op == UNEQUIP) && value >= 0
					&& session > 0 && request > 0 && quote >= 0;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
