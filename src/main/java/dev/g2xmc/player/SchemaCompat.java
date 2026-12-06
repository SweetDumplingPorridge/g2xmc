package dev.g2xmc.player;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import com.mojang.serialization.MapLike;

/**
 * Wraps a record codec so fields this build does not know about are carried
 * through a load/save cycle instead of being erased.
 *
 * <p>Why this exists: every field of {@link PlayerProfile} and
 * {@link CharacterState} is an {@code optionalFieldOf}, so a save written by a
 * <em>newer</em> build decodes fine — and then the next autosave writes the
 * object back without the fields only the newer build understood. That is a
 * silent downgrade: the player's file looks valid, the numbers are just gone.
 * Reading unknown fields "leniently" is only safe if they are also written back.
 *
 * <p>The wrapper keeps the decoded payload of every unknown key (typed as
 * {@link Dynamic}, so it is independent of whether the ops are NBT or JSON) and
 * re-emits it next to the fields the record codec produces. Known keys always
 * win: an unknown field can never shadow a field this build owns.
 * The wrapper does not version records. {@link PlayerProfile#schemaVersion}
 * versions the whole save, including its nested {@link CharacterState} records.
 * PlayerProfile keeps a loaded schema newer than this build's, so the newer
 * build still recognises its own data.
 *
 * <p>Scope: the wrapper is applied per record. Nested records must be wrapped
 * themselves to be protected (both {@link PlayerProfile} and
 * {@link CharacterState} are). Value-shaped types with an additive schema inside
 * — {@code WeaponLoadout}, item stacks — are not wrapped; an unknown field there
 * would still be dropped, which is why the schema number is the primary signal.
 */
public final class SchemaCompat {
	private SchemaCompat() {
	}

	/**
	 * @param known  the record codec this build owns
	 * @param fields the field names {@code known} emits; a key outside this set is
	 *               treated as unknown and preserved
	 * @param reader reads the preserved unknown fields of a value
	 * @param writer stores the preserved unknown fields on a freshly decoded value
	 */
	public static <A> Codec<A> preservingUnknown(Codec<A> known, Set<String> fields,
			Function<A, Map<String, Dynamic<?>>> reader, BiConsumer<A, Map<String, Dynamic<?>>> writer) {
		// Encoder and Decoder declare a generic type parameter on the method itself,
		// so they cannot be written as lambdas; anonymous classes keep the <T>.
		Encoder<A> encoder = new Encoder<A>() {
			@Override
			public <T> DataResult<T> encode(A value, DynamicOps<T> ops, T prefix) {
				return encodeWith(known, reader.apply(value), value, ops, prefix);
			}
		};
		Decoder<A> decoder = new Decoder<A>() {
			@Override
			public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
				// The whole map is consumed, so the remainder is the input itself.
				return decodeWith(known, fields, writer, ops, input).map(value -> Pair.of(value, input));
			}
		};
		return Codec.of(encoder, decoder);
	}

	private static <A, T> DataResult<T> encodeWith(Codec<A> known, Map<String, Dynamic<?>> unknown, A value,
			DynamicOps<T> ops, T prefix) {
		DataResult<T> encoded = known.encode(value, ops, prefix);
		if (unknown.isEmpty()) {
			return encoded;
		}
		return encoded.flatMap(payload -> {
			Optional<MapLike<T>> read = ops.getMap(payload).result();
			if (read.isEmpty()) {
				// The record codec produced something that is not a map; there is no
				// place to attach unknown fields, so keep its output untouched.
				return DataResult.success(payload);
			}
			Map<T, T> merged = new LinkedHashMap<>();
			read.get().entries().forEach(entry -> merged.put(entry.getFirst(), entry.getSecond()));
			unknown.forEach((key, stored) -> merged.putIfAbsent(ops.createString(key),
					stored.castTyped(ops).getValue()));
			return DataResult.success(ops.createMap(merged.entrySet().stream()
					.map(entry -> Pair.of(entry.getKey(), entry.getValue()))));
		});
	}

	private static <A, T> DataResult<A> decodeWith(Codec<A> known, Set<String> fields,
			BiConsumer<A, Map<String, Dynamic<?>>> writer, DynamicOps<T> ops, T input) {
		DataResult<A> parsed = known.parse(ops, input);
		Optional<MapLike<T>> read = ops.getMap(input).result();
		if (read.isEmpty()) {
			return parsed;
		}
		Map<String, Dynamic<?>> unknown = new LinkedHashMap<>();
		read.get().entries().forEach(entry -> {
			String key = ops.getStringValue(entry.getFirst()).result().orElse(null);
			if (key != null && !fields.contains(key)) {
				unknown.put(key, new Dynamic<>(ops, entry.getSecond()));
			}
		});
		if (unknown.isEmpty()) {
			return parsed;
		}
		return parsed.map(value -> {
			writer.accept(value, Map.copyOf(unknown));
			return value;
		});
	}
}
