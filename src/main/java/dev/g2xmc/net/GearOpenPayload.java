package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import dev.g2xmc.equipment.GearMenu;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client intent to open the 12-slot equipment menu from the vanilla inventory.
 *
 * <p>The server owns admission: alive, not a spectator, out of combat and still
 * viewing the vanilla inventory menu. The payload carries no state.
 */
public record GearOpenPayload() implements CustomPacketPayload {
	public static final GearOpenPayload INSTANCE = new GearOpenPayload();
	public static final Type<GearOpenPayload> TYPE =
			new Type<>(G2xmc.id("gear_open_v1"));
	public static final StreamCodec<RegistryFriendlyByteBuf, GearOpenPayload> CODEC =
			CustomPacketPayload.codec((payload, buffer) -> { }, buffer -> INSTANCE);

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) ->
				context.server().execute(() -> {
					var player = context.player();
					if (player.containerMenu != player.inventoryMenu) {
						return;
					}
					GearMenu.openFor(player);
				}));
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
