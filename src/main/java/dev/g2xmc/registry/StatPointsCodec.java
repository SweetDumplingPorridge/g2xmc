package dev.g2xmc.registry;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Codecs for the {@code g2xmc:stat_points} component (stat id -> points).
 *
 * <p>Hand-written rather than composed: the map helpers do not cover this shape,
 * and a manual decode lets unknown stat ids be dropped instead of failing an
 * entire item's sync.
 */
public final class StatPointsCodec {
	/** Longest stat id we will accept; the known ids are three characters. */
	private static final int MAX_ID = 16;

	public static final Codec<Map<String, Integer>> CODEC =
			Codec.unboundedMap(Codec.STRING, Codec.INT);

	public static final StreamCodec<RegistryFriendlyByteBuf, Map<String, Integer>> STREAM_CODEC =
			new StreamCodec<>() {
				@Override
				public Map<String, Integer> decode(RegistryFriendlyByteBuf buffer) {
					int size = buffer.readVarInt();
					Map<String, Integer> out = new HashMap<>(Math.max(4, size));
					for (int i = 0; i < size; i++) {
						String key = buffer.readUtf(MAX_ID);
						int value = buffer.readVarInt();
						if (value != 0) {
							out.put(key, value);
						}
					}
					return Map.copyOf(out);
				}

				@Override
				public void encode(RegistryFriendlyByteBuf buffer, Map<String, Integer> points) {
					buffer.writeVarInt(points.size());
					for (Map.Entry<String, Integer> entry : points.entrySet()) {
						buffer.writeUtf(entry.getKey(), MAX_ID);
						buffer.writeVarInt(entry.getValue());
					}
				}
			};

	private StatPointsCodec() {
	}
}
