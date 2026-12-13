package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client asks to open the combat backpack session (S3b).
 *
 * <p>The server decides whether it is allowed (combat, not downed) and owns the
 * session lifetime; this packet is only the screen's open intent. S3c binds the
 * real backpack screen to it.
 */
public record CombatBackpackOpenPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CombatBackpackOpenPayload> TYPE =
			new CustomPacketPayload.Type<>(G2xmc.id("combat_backpack_open"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatBackpackOpenPayload> CODEC =
			CustomPacketPayload.codec((payload, buffer) -> {
			}, buffer -> new CombatBackpackOpenPayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
