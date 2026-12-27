package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import dev.g2xmc.block.CommissionBoard;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Only the accepting player sees these compact, server-formatted objectives. */
public record DailyTracker(int limit, int paid, List<String> lines) implements CustomPacketPayload {
	public static final Type<DailyTracker> TYPE = new Type<>(G2xmc.id("daily_tracker"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DailyTracker> CODEC = CustomPacketPayload.codec(
			(p, buf) -> {
				buf.writeByte(p.limit);
				buf.writeByte(p.paid);
				buf.writeByte(p.lines.size());
				for (String line : p.lines) buf.writeUtf(line, 80);
			}, buf -> {
				int limit = buf.readUnsignedByte(), paid = buf.readUnsignedByte(), count = buf.readUnsignedByte();
				if (count > CommissionBoard.MAX_TASKS || limit > CommissionBoard.MAX_TASKS || paid > limit)
					throw new IllegalArgumentException("Invalid daily commission counts");
				var lines = new ArrayList<String>(count);
				for (int i = 0; i < count; i++) lines.add(buf.readUtf(80));
				return new DailyTracker(limit, paid, List.copyOf(lines));
			});

	public static void send(ServerPlayer player, int limit, int paid, List<String> lines) {
		if (player.connection != null && ServerPlayNetworking.canSend(player, TYPE))
			ServerPlayNetworking.send(player, new DailyTracker(limit, paid, lines));
	}

	@Override public Type<DailyTracker> type() { return TYPE; }
}
