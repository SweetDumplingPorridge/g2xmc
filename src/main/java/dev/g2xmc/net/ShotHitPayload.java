package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** One receipt per accepted shot (including both armor-piercing components), only to its shooter. */
public record ShotHitPayload(int flags) implements CustomPacketPayload {
	public static final int LANDED = 1, CRIT = 2, WEAK = 4, REAR = 8;
	public static final Type<ShotHitPayload> TYPE = new Type<>(G2xmc.id("shot_hit"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShotHitPayload> CODEC = CustomPacketPayload.codec(
			(p, buf) -> buf.writeByte(p.flags), buf -> new ShotHitPayload(buf.readUnsignedByte()));

	public static ShotHitPayload of(boolean critical, boolean weak, boolean rear) {
		return new ShotHitPayload(LANDED | (critical ? CRIT : 0) | (weak ? WEAK : 0) | (rear ? REAR : 0));
	}

	public void send(ServerPlayer shooter) {
		if (shooter.connection != null)
			ServerPlayNetworking.send(shooter, this);
	}

	@Override public Type<ShotHitPayload> type() { return TYPE; }
}
