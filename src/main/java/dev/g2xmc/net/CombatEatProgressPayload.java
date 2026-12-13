package dev.g2xmc.net;

import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.CombatBackpack;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Optional S2C eat progress for the S3c screen (issue #38).
 *
 * <p>Kept as a separate packet and sent only when the server can send it. The
 * client uses it to draw the progress bar and to clear it on cancel; the server
 * remains authoritative. A missing packet means "no active eat", not "zero
 * progress", so the client must not invent a bar.
 */
public record CombatEatProgressPayload(UUID requestId, int slot, int remaining, int total, int state, int reason)
		implements CustomPacketPayload {
	public static final int ACTIVE = 0;
	public static final int FINISHED = 1;
	public static final int CANCELLED = 2;

	public static final CustomPacketPayload.Type<CombatEatProgressPayload> TYPE =
			new CustomPacketPayload.Type<>(G2xmc.id("combat_eat_progress_v1"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatEatProgressPayload> CODEC =
			CustomPacketPayload.codec((payload, buffer) -> {
				buffer.writeLong(payload.requestId().getMostSignificantBits());
				buffer.writeLong(payload.requestId().getLeastSignificantBits());
				buffer.writeVarInt(payload.slot());
				buffer.writeVarInt(payload.remaining());
				buffer.writeVarInt(payload.total());
				buffer.writeVarInt(payload.state());
				buffer.writeVarInt(payload.reason());
			}, buffer -> {
				try {
					return new CombatEatProgressPayload(
							new UUID(buffer.readLong(), buffer.readLong()),
							buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
							buffer.readVarInt(), buffer.readVarInt());
				} catch (IllegalArgumentException exception) {
					throw new DecoderException("Invalid eat progress payload", exception);
				}
			});

	public CombatEatProgressPayload {
		if (requestId == null || slot < 0 || slot > CombatBackpack.MAX_SLOT
				|| remaining < 0 || total < 0 || remaining > total
				|| state < ACTIVE || state > CANCELLED || reason < 0) {
			throw new IllegalArgumentException("Invalid eat progress payload");
		}
	}

	public boolean isValid() {
		return requestId != null && slot >= 0 && slot <= CombatBackpack.MAX_SLOT
				&& remaining >= 0 && total >= 0 && remaining <= total
				&& state >= ACTIVE && state <= CANCELLED && reason >= 0;
	}

	/** Sends only when the connection can accept this optional payload. */
	public static void send(ServerPlayer player, CombatEatProgressPayload payload) {
		if (ServerPlayNetworking.canSend(player, TYPE)) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
