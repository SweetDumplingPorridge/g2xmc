package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client -> server growth request from the K screen.
 *
 * <p>The client only names what it saw and what it wants; every legality check
 * (state, combat, points, ownership and the snapshot version) is repeated on the
 * server in {@code dev.g2xmc.player.GrowthActions}.
 *
 * @param action  {@link #CHARACTER}, {@link #STAT} or {@link #SKILL}
 * @param target  chosen character id, stat key or skill id
 * @param active  the active character the client rendered the action for
 * @param version profile snapshot version the client saw
 */
public record GrowthActionPayload(String action, String target, String active, long version)
		implements CustomPacketPayload {
	public static final String CHARACTER = "character";
	public static final String STAT = "stat";
	public static final String SKILL = "skill";

	/** Guard rails so a malformed packet cannot allocate an absurd string. */
	private static final int MAX_ACTION_CHARS = 16;
	private static final int MAX_ID_CHARS = 64;

	public static final CustomPacketPayload.Type<GrowthActionPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("growth_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, GrowthActionPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeUtf(payload.action(), MAX_ACTION_CHARS);
				buffer.writeUtf(payload.target(), MAX_ID_CHARS);
				buffer.writeUtf(payload.active(), MAX_ID_CHARS);
				buffer.writeLong(payload.version());
			},
			buffer -> new GrowthActionPayload(
					PacketBounds.string(buffer, MAX_ACTION_CHARS, "growth action"),
					PacketBounds.string(buffer, MAX_ID_CHARS, "growth target"),
					PacketBounds.string(buffer, MAX_ID_CHARS, "growth active character"),
					buffer.readLong()));

	/** Format check only: no registry or catalogue lookup. */
	public boolean hasValidFormat() {
		return action != null && target != null && active != null
				&& !action.isEmpty() && action.length() <= MAX_ACTION_CHARS
				&& !target.isEmpty() && target.length() <= MAX_ID_CHARS
				&& !active.isEmpty() && active.length() <= MAX_ID_CHARS
				&& (CHARACTER.equals(action) || STAT.equals(action) || SKILL.equals(action));
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
