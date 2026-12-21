package dev.g2xmc.equipment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Persistent capacity and remaining capacity owned by one armour stack. */
public record ArmorPlateState(double capacity, double remaining) {
	private record Raw(double capacity, double remaining) {
	}

	private static final Codec<Raw> RAW_CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.DOUBLE.fieldOf("capacity").forGetter(Raw::capacity),
			Codec.DOUBLE.fieldOf("remaining").forGetter(Raw::remaining)
	).apply(instance, Raw::new));

	public static final Codec<ArmorPlateState> CODEC = RAW_CODEC.comapFlatMap(
			ArmorPlateState::decode, ArmorPlateState::encode);

	public static final StreamCodec<ByteBuf, ArmorPlateState> STREAM_CODEC =
			ByteBufCodecs.fromCodec(CODEC);

	public ArmorPlateState {
		if (!Double.isFinite(capacity) || capacity <= 0.0) {
			throw new IllegalArgumentException("armour capacity must be finite and positive, was " + capacity);
		}
		if (!Double.isFinite(remaining) || remaining < 0.0 || remaining > capacity) {
			throw new IllegalArgumentException(
					"armour remaining must be in [0, " + capacity + "], was " + remaining);
		}
	}

	private static DataResult<ArmorPlateState> decode(Raw raw) {
		if (!Double.isFinite(raw.capacity()) || raw.capacity() <= 0.0) {
			return DataResult.error(() -> "invalid armour capacity " + raw.capacity());
		}
		if (!Double.isFinite(raw.remaining()) || raw.remaining() < 0.0
				|| raw.remaining() > raw.capacity()) {
			return DataResult.error(() -> "invalid armour remaining " + raw.remaining());
		}
		return DataResult.success(new ArmorPlateState(raw.capacity(), raw.remaining()));
	}

	private static Raw encode(ArmorPlateState state) {
		return new Raw(state.capacity(), state.remaining());
	}

	public boolean damaged() {
		return remaining < capacity - ArmorPlates.EPSILON;
	}
}
