package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server tells the client a skill went on cooldown, so the HUD can count down.
 * The client only displays this; it never gates casting on it.
 */
public record SkillCooldownPayload(String skillId, int ticks) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SkillCooldownPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("skill_cooldown"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SkillCooldownPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeUtf(payload.skillId());
				buffer.writeVarInt(payload.ticks());
			},
			buffer -> new SkillCooldownPayload(buffer.readUtf(), buffer.readVarInt()));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
