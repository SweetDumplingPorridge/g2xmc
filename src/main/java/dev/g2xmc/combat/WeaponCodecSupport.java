package dev.g2xmc.combat;

import java.util.function.Function;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;

/** Shared codec plumbing for the gun/armory/loadout records. */
final class WeaponCodecSupport {
	private WeaponCodecSupport() {
	}

	/**
	 * Applies the same invariant check to decoding and encoding, so an invalid
	 * state cannot be written back even if it was constructed programmatically.
	 */
	static <A> Codec<A> validated(Codec<A> raw, Function<A, DataResult<A>> checker) {
		Encoder<A> encoder = new Encoder<A>() {
			@Override
			public <T> DataResult<T> encode(A value, DynamicOps<T> ops, T prefix) {
				return checker.apply(value).flatMap(checked -> raw.encode(checked, ops, prefix));
			}
		};
		Decoder<A> decoder = new Decoder<A>() {
			@Override
			public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
				return raw.decode(ops, input).flatMap(pair -> checker.apply(pair.getFirst())
						.map(checked -> Pair.of(checked, pair.getSecond())));
			}
		};
		return Codec.of(encoder, decoder);
	}
}
