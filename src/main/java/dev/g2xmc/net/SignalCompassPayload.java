package dev.g2xmc.net;

import java.util.Objects;
import dev.g2xmc.G2xmc;
import dev.g2xmc.world.camp.SignalCompassGeometry.Direction;
import dev.g2xmc.world.camp.SignalCompassState;
import dev.g2xmc.world.camp.SignalCompassState.Mode;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** An exact position is sent only for a close, verified target on the scan tick. */
public record SignalCompassPayload(Identifier dimension, Mode mode, long readyAt, Direction bearing,
		BlockPos highlight, boolean approximate, boolean searching) implements CustomPacketPayload {
	public static final int MAX_DIMENSION_CHARS = 128;
	public static final Type<SignalCompassPayload> TYPE = new Type<>(G2xmc.id("field_scan"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SignalCompassPayload> CODEC =
			CustomPacketPayload.codec((p, b) -> {
				b.writeUtf(p.dimension.toString(), MAX_DIMENSION_CHARS);
				b.writeByte(p.mode.ordinal());
				b.writeLong(p.readyAt);
				b.writeByte(p.bearing == null ? 0 : p.bearing.ordinal() + 1);
				b.writeBoolean(p.highlight != null);
				if (p.highlight != null) b.writeBlockPos(p.highlight);
				b.writeBoolean(p.approximate);
				b.writeBoolean(p.searching);
			}, b -> {
				var dim = Identifier.tryParse(PacketBounds.string(b, MAX_DIMENSION_CHARS, "field scan dimension"));
				int mode = b.readUnsignedByte();
				long time = b.readLong();
				int dir = b.readUnsignedByte();
				if (dim == null || mode >= Mode.values().length || dir > Direction.values().length)
					throw new DecoderException("invalid scan snapshot");
				return new SignalCompassPayload(dim, Mode.values()[mode], time,
						dir == 0 ? null : Direction.values()[dir - 1], b.readBoolean() ? b.readBlockPos() : null,
						b.readBoolean(), b.readBoolean());
			});

	public SignalCompassPayload {
		Objects.requireNonNull(mode);
		if (Objects.requireNonNull(dimension).toString().length() > MAX_DIMENSION_CHARS
				|| highlight != null && (approximate || bearing == null) || searching && bearing != null)
			throw new IllegalArgumentException("invalid scan result");
	}

	public boolean hasTarget() { return bearing != null; }
	public long started() { return readyAt - SignalCompassState.COOLDOWN; }
	@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
