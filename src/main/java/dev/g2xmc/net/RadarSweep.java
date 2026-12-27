package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import java.util.BitSet;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** One north-up snapshot. Each bit covers two blocks, even in a dense horde. */
public record RadarSweep(BitSet cells) implements CustomPacketPayload {
	public static final int WIDTH = 31;
	private static final int SIZE = WIDTH * WIDTH;
	public static final Type<RadarSweep> TYPE = new Type<>(G2xmc.id("radar_sweep"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RadarSweep> CODEC = CustomPacketPayload.codec(
			(packet, buf) -> buf.writeFixedBitSet(packet.cells, SIZE),
			buf -> new RadarSweep(buf.readFixedBitSet(SIZE)));

	public static void send(ServerPlayer player, BitSet cells) {
		if (player.connection != null && ServerPlayNetworking.canSend(player, TYPE))
			ServerPlayNetworking.send(player, new RadarSweep(cells));
	}

	@Override
	public Type<RadarSweep> type() { return TYPE; }
}
