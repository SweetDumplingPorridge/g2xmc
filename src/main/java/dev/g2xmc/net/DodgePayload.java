package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client -> server request to perform a combat roll.
 *
 * <p>A separate payload from {@link CombatActionPayload} because rolling is a
 * movement action available even outside the weapon-slot verbs, and the server
 * adjudicates the cooldown and invulnerability window.
 */
public record DodgePayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<DodgePayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("dodge"));

	public static final StreamCodec<RegistryFriendlyByteBuf, DodgePayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
			},
			buffer -> new DodgePayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
