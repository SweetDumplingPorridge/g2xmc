package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.minecraft.world.phys.Vec3;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** One receipt per accepted shot (including both armor-piercing components), only to its shooter. */
public record ShotHitPayload(int flags, Vec3 point) implements CustomPacketPayload {
	public static final int LANDED = 1, CRIT = 2, WEAK = 4, REAR = 8;
	public static final Type<ShotHitPayload> TYPE = new Type<>(G2xmc.id("shot_hit_v2"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShotHitPayload> CODEC = CustomPacketPayload.codec(
			(p, buf) -> {
				buf.writeByte(p.flags);
				buf.writeDouble(p.point.x);
				buf.writeDouble(p.point.y);
				buf.writeDouble(p.point.z);
			}, buf -> new ShotHitPayload(buf.readUnsignedByte(),
					new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble())));

	public static ShotHitPayload of(boolean critical, boolean weak, boolean rear, Vec3 point) {
		return new ShotHitPayload(LANDED | (critical ? CRIT : 0) | (weak ? WEAK : 0) | (rear ? REAR : 0), point);
	}

	public void send(ServerPlayer shooter) {
		if (shooter.connection != null)
			ServerPlayNetworking.send(shooter, this);
	}

	@Override public Type<ShotHitPayload> type() { return TYPE; }
}
