package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import dev.g2xmc.block.CommissionBoard;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Only the accepting player sees these compact, server-formatted objectives. */
public record DailyTracker(int limit, int paid, List<Line> lines) implements CustomPacketPayload {
	public record Line(String text, Optional<GlobalPos> destination) {}

	public static final Type<DailyTracker> TYPE = new Type<>(G2xmc.id("daily_tracker"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DailyTracker> CODEC = CustomPacketPayload.codec(
			(p, buf) -> {
				buf.writeByte(p.limit);
				buf.writeByte(p.paid);
				buf.writeByte(p.lines.size());
				for (var line : p.lines) {
					buf.writeUtf(line.text, 80);
					buf.writeBoolean(line.destination.isPresent());
					line.destination.ifPresent(pos -> GlobalPos.STREAM_CODEC.encode(buf, pos));
				}
			}, buf -> {
				int limit = buf.readUnsignedByte(), paid = buf.readUnsignedByte(), count = buf.readUnsignedByte();
				if (count > CommissionBoard.MAX_TASKS || limit > CommissionBoard.MAX_TASKS || paid > limit)
					throw new IllegalArgumentException("Invalid daily commission counts");
				var lines = new ArrayList<Line>(count);
				for (int i = 0; i < count; i++) lines.add(new Line(buf.readUtf(80),
						buf.readBoolean() ? Optional.of(GlobalPos.STREAM_CODEC.decode(buf)) : Optional.empty()));
				return new DailyTracker(limit, paid, List.copyOf(lines));
			});

	public static void send(ServerPlayer player, int limit, int paid, List<Line> lines) {
		if (player.connection != null && ServerPlayNetworking.canSend(player, TYPE))
			ServerPlayNetworking.send(player, new DailyTracker(limit, paid, lines));
	}

	@Override public Type<DailyTracker> type() { return TYPE; }

	public static String direction(net.minecraft.core.BlockPos here, net.minecraft.core.BlockPos there) {
		double bearing = Math.atan2(there.getX() - here.getX(), here.getZ() - there.getZ());
		int sector = Math.floorMod((int) Math.round(4 * bearing / Math.PI), 8);
		String name = switch (sector) {
			case 0 -> "北";
			case 1 -> "东北";
			case 2 -> "东";
			case 3 -> "东南";
			case 4 -> "南";
			case 5 -> "西南";
			case 6 -> "西";
			default -> "西北";
		};
		return name + " " + Math.round(Math.sqrt(here.distSqr(there))) + " 格";
	}
}
