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
 *
 * <p>Decoding deliberately does <b>not</b> consult {@code GameplayData}: a
 * catalogue lookup is business work, and the review of issue #25 pointed out
 * that doing it here contradicted the claim that all catalogue queries sit
 * behind the per-player budget. Decode checks only the format (length), and
 * {@link #isKnownTalent()} does the lookup — the handler calls it after taking a
 * token.
 */
public record TalentSpendPayload(String talentId) implements CustomPacketPayload {
	/** Guard rail so a malformed packet cannot allocate an absurd string. */
	private static final int MAX_ID_LENGTH = 64;

	public static final CustomPacketPayload.Type<TalentSpendPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("talent_spend"));

	public static final StreamCodec<RegistryFriendlyByteBuf, TalentSpendPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> buffer.writeUtf(payload.talentId(), MAX_ID_LENGTH),
			buffer -> new TalentSpendPayload(buffer.readUtf(MAX_ID_LENGTH)));

	/**
	 * Format check only: the id is non-empty and short enough to be a real id.
	 *
	 * <p>Cheap, so a handler may call it before the budget; it touches no
	 * registry.
	 */
	public boolean hasValidFormat() {
		return !talentId.isEmpty() && talentId.length() <= MAX_ID_LENGTH;
	}

	/**
	 * Whether the id names a talent that actually exists.
	 *
	 * <p>This is a catalogue lookup, so the handler calls it <b>after</b> taking a
	 * budget token (issue #25 review).
	 */
	public boolean isKnownTalent() {
		return hasValidFormat() && GameplayData.talent(talentId) != null;
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
