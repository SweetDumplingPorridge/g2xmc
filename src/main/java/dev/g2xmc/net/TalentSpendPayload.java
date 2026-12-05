package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.GameplayData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client -> server request to spend one point on a talent.
 *
 * <p>The client sends only the talent id. Whether that is legal, affordable and
 * reachable is decided in {@code TalentProgression.spend} on the server.
 */
public record TalentSpendPayload(String talentId) implements CustomPacketPayload {
	/** Guard rail so a malformed packet cannot allocate an absurd string. */
	private static final int MAX_ID_LENGTH = 64;

	public static final CustomPacketPayload.Type<TalentSpendPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("talent_spend"));

	public static final StreamCodec<RegistryFriendlyByteBuf, TalentSpendPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> buffer.writeUtf(payload.talentId(), MAX_ID_LENGTH),
			buffer -> {
				String id = buffer.readUtf(MAX_ID_LENGTH);
				// Validate on decode too: the id must exist before it reaches the
				// progression code, so a bad packet is dropped rather than logged.
				return new TalentSpendPayload(GameplayData.talent(id) == null ? "" : id);
			});

	public boolean isValid() {
		return !talentId.isEmpty();
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
