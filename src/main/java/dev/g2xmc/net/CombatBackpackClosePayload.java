package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client closes the combat backpack session (S3b).
 *
 * <p>Closing is also a cancel condition: the authoritative eat is dropped without
 * consuming. The server does not trust a hidden client progress bar instead.
 *
 * @deprecated S3c closes through the vanilla container lifecycle; this v1 payload
 * is no longer registered and remains only for the legacy codec test.
 */
public record CombatBackpackClosePayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CombatBackpackClosePayload> TYPE =
			new CustomPacketPayload.Type<>(G2xmc.id("combat_backpack_close"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatBackpackClosePayload> CODEC =
			CustomPacketPayload.codec((payload, buffer) -> {
			}, buffer -> new CombatBackpackClosePayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
