package dev.g2xmc.player;

import dev.g2xmc.G2xmc;
import dev.g2xmc.net.RequestBudget;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** One bounded C2S intent for the D123 disassembly menu; no stack or rule is sent. */
public final class DisassemblyNetwork {
	private DisassemblyNetwork() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Payload.TYPE, Payload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Payload.TYPE, (payload, context) ->
				context.server().execute(() -> {
					ServerPlayer player = context.player();
					if (!payload.valid() || !(player.containerMenu instanceof DisassemblyMenu menu)
							|| menu.containerId != payload.menuId()) {
						return;
					}
					if (!RequestBudget.tryConsume(player.getUUID(), player.level().getGameTime(),
							RequestBudget.Channel.DISASSEMBLY)) {
						return;
					}
					menu.accept(player, payload);
				}));
	}

	public record Payload(int menuId, int slot, long session, long request) implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(G2xmc.id("disassembly_request_v1"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC =
				CustomPacketPayload.codec((payload, buffer) -> {
					buffer.writeVarInt(payload.menuId());
					buffer.writeByte(payload.slot());
					buffer.writeLong(payload.session());
					buffer.writeLong(payload.request());
				}, buffer -> new Payload(buffer.readVarInt(), buffer.readUnsignedByte(),
						buffer.readLong(), buffer.readLong()));

		public boolean valid() {
			return menuId > 0 && slot >= 0 && slot < DisassemblyMenu.SLOTS
					&& session > 0 && request > 0;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
