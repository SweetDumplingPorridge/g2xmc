package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client mirror of the per-connection K anywhere-switch debug flag. */
public record MemberSwitchDebugPayload(boolean enabled) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MemberSwitchDebugPayload> TYPE =
			new CustomPacketPayload.Type<>(G2xmc.id("member_switch_debug_v1"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MemberSwitchDebugPayload> CODEC =
			CustomPacketPayload.codec((payload, buffer) -> buffer.writeBoolean(payload.enabled()),
					buffer -> new MemberSwitchDebugPayload(buffer.readBoolean()));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
