package dev.g2xmc.net;

import java.util.Objects;

import dev.g2xmc.G2xmc;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server-to-client target snapshot for the signal compass.
 *
 * <p>Only the resolved target and mode travel; the client computes the live
 * direction and distance locally from its own position.
 */
public record SignalCompassPayload(boolean exploring, boolean hasTarget, int x, int y, int z,
		Identifier dimension, boolean approximate) implements CustomPacketPayload {
	public SignalCompassPayload(boolean exploring, boolean hasTarget, int x, int y, int z, Identifier dimension) {
		this(exploring, hasTarget, x, y, z, dimension, false);
	}

	public static final int MAX_DIMENSION_CHARS = 128;

	public static final Type<SignalCompassPayload> TYPE = new Type<>(G2xmc.id("signal_compass_v2"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SignalCompassPayload> CODEC =
			CustomPacketPayload.codec((payload, buffer) -> {
				buffer.writeBoolean(payload.exploring());
				buffer.writeBoolean(payload.hasTarget());
				buffer.writeInt(payload.x());
				buffer.writeInt(payload.y());
				buffer.writeInt(payload.z());
				buffer.writeUtf(payload.dimension().toString(), MAX_DIMENSION_CHARS);
				buffer.writeBoolean(payload.approximate());
			}, buffer -> {
				boolean exploring = buffer.readBoolean();
				boolean hasTarget = buffer.readBoolean();
				int x = buffer.readInt();
				int y = buffer.readInt();
				int z = buffer.readInt();
				String raw = PacketBounds.string(buffer, MAX_DIMENSION_CHARS, "signal compass dimension");
				Identifier dimension = Identifier.tryParse(raw);
				if (dimension == null) {
					throw new DecoderException("g2xmc: signal_compass_v2 carries an invalid dimension id");
				}
				return new SignalCompassPayload(exploring, hasTarget, x, y, z, dimension, buffer.readBoolean());
			});

	public SignalCompassPayload {
		Objects.requireNonNull(dimension, "dimension");
		if (dimension.toString().length() > MAX_DIMENSION_CHARS) {
			throw new IllegalArgumentException("signal compass dimension id is too long");
		}
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
