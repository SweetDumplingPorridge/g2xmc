package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client asks the server to cast the skill in the requested slot. The server resolves
 * the slot against the player's active character, so the client never decides
 * which skill is legal.
 */
public record SkillCastPayload(int slot) implements CustomPacketPayload {
	public static final int RELEASE_BEAM = 2;
	public static final CustomPacketPayload.Type<SkillCastPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("skill_cast"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SkillCastPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> buffer.writeVarInt(payload.slot()),
			buffer -> new SkillCastPayload(buffer.readVarInt()));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
