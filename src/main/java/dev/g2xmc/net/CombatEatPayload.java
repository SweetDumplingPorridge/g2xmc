package dev.g2xmc.net;

import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.CombatBackpack;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client -> server eat intent (S3b).
 *
 * <p>Only the slot and a hint of the item travel; the server re-reads the stack
 * from its own inventory. {@code requestId} scopes one attempt so a replay inside
 * its TTL cannot start a second eat. {@code expectedItem} is untrusted and only
 * used as a diagnostic hint; the slot mapping comes from the server session.
 *
 * @deprecated S3c uses {@link dev.g2xmc.combat.CombatBackpackNetwork.EatPayload}
 * ({@code combat_backpack_eat_v2}) with the menu id/session/request binding; this
 * v1 payload is no longer registered and remains only for the legacy codec test.
 */
public record CombatEatPayload(UUID requestId, int slot, String expectedItem) implements CustomPacketPayload {
	/** Longest accepted item-id hint; anything longer is malformed, not a catalog key. */
	public static final int MAX_HINT_LENGTH = 128;

	public static final CustomPacketPayload.Type<CombatEatPayload> TYPE =
			new CustomPacketPayload.Type<>(G2xmc.id("combat_eat"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatEatPayload> CODEC =
			CustomPacketPayload.codec((payload, buffer) -> {
				buffer.writeLong(payload.requestId().getMostSignificantBits());
				buffer.writeLong(payload.requestId().getLeastSignificantBits());
				buffer.writeVarInt(payload.slot());
				buffer.writeUtf(payload.expectedItem(), MAX_HINT_LENGTH);
			}, buffer -> new CombatEatPayload(
					new UUID(buffer.readLong(), buffer.readLong()),
					buffer.readVarInt(),
					buffer.readUtf(MAX_HINT_LENGTH)));

	/** Cheap format check, run before the budget token is spent. */
	public boolean hasValidFormat() {
		return requestId != null
				&& slot >= 0
				&& slot <= CombatBackpack.MAX_SLOT
				&& expectedItem != null
				&& expectedItem.length() <= MAX_HINT_LENGTH;
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
