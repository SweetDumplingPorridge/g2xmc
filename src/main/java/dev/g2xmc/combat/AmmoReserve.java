package dev.g2xmc.combat;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** 一把枪的八弹种备弹及当前装弹种类；值不可变，适合作为组件值。 */
public record AmmoReserve(AmmoKind active, Map<AmmoKind, Integer> counts) {
	private static final int MAX_ID = 24;

	public static final AmmoReserve EMPTY = new AmmoReserve(AmmoKind.DEF, Map.of());

	public static final Codec<AmmoReserve> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			AmmoKind.CODEC.fieldOf("active").forGetter(AmmoReserve::active),
			Codec.unboundedMap(AmmoKind.CODEC, Codec.intRange(1, Integer.MAX_VALUE))
					.optionalFieldOf("counts", Map.<AmmoKind, Integer>of())
					.forGetter(AmmoReserve::counts))
			.apply(instance, AmmoReserve::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, AmmoReserve> STREAM_CODEC = new StreamCodec<>() {
		@Override
		public AmmoReserve decode(RegistryFriendlyByteBuf buffer) {
			AmmoKind active = AmmoKind.byId(buffer.readUtf(MAX_ID));
			if (active == null) {
				throw new DecoderException("unknown active ammo kind");
			}
			int size = buffer.readVarInt();
			if (size < 0 || size > AmmoKind.values().length) {
				throw new DecoderException("invalid ammo reserve size " + size);
			}
			EnumMap<AmmoKind, Integer> counts = new EnumMap<>(AmmoKind.class);
			for (int i = 0; i < size; i++) {
				AmmoKind kind = AmmoKind.byId(buffer.readUtf(MAX_ID));
				int rounds = buffer.readVarInt();
				if (kind == null || rounds <= 0 || counts.containsKey(kind)) {
					throw new DecoderException("invalid ammo reserve entry");
				}
				if (rounds > 0) {
					counts.put(kind, rounds);
				}
			}
			return new AmmoReserve(active, counts);
		}

		@Override
		public void encode(RegistryFriendlyByteBuf buffer, AmmoReserve value) {
			buffer.writeUtf(value.active.id(), MAX_ID);
			int size = 0;
			for (int rounds : value.counts.values()) {
				if (rounds > 0) {
					size++;
				}
			}
			buffer.writeVarInt(size);
			for (Map.Entry<AmmoKind, Integer> entry : value.counts.entrySet()) {
				if (entry.getValue() > 0) {
					buffer.writeUtf(entry.getKey().id(), MAX_ID);
					buffer.writeVarInt(entry.getValue());
				}
			}
		}
	};

	public AmmoReserve {
		Objects.requireNonNull(active, "active");
		EnumMap<AmmoKind, Integer> clean = new EnumMap<>(AmmoKind.class);
		if (counts != null) {
			for (Map.Entry<AmmoKind, Integer> entry : counts.entrySet()) {
				if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0) {
					clean.put(entry.getKey(), entry.getValue());
				}
			}
		}
		counts = Collections.unmodifiableMap(clean);
	}

	public int count(AmmoKind kind) {
		return this.counts.getOrDefault(kind, 0);
	}

	public boolean isEmpty() {
		return this.counts.isEmpty();
	}

	public AmmoReserve withActive(AmmoKind kind) {
		return new AmmoReserve(Objects.requireNonNull(kind, "kind"), this.counts);
	}

	public AmmoReserve withCount(AmmoKind kind, int rounds) {
		Objects.requireNonNull(kind, "kind");
		EnumMap<AmmoKind, Integer> next = new EnumMap<>(AmmoKind.class);
		next.putAll(this.counts);
		if (rounds <= 0) {
			next.remove(kind);
		} else {
			next.put(kind, rounds);
		}
		return new AmmoReserve(this.active, next);
	}

	public AmmoReserve add(AmmoKind kind, int rounds, int capacity) {
		if (kind == null || rounds <= 0 || capacity <= 0) {
			return this;
		}
		int room = Math.max(0, capacity - count(kind));
		int stored = Math.min(rounds, room);
		return stored <= 0 ? this : withCount(kind, count(kind) + stored);
	}

	/** 不足时返回 {@code null}，调用方不得部分扣除。 */
	public AmmoReserve withdraw(AmmoKind kind, int rounds) {
		if (kind == null || rounds < 0) {
			return null;
		}
		if (rounds == 0) {
			return this;
		}
		int current = count(kind);
		return current < rounds ? null : withCount(kind, current - rounds);
	}

	/** 旧存档单值只属于该枪的默认弹种，不广播到八个格子。 */
	public static AmmoReserve legacy(int rounds, AmmoKind kind) {
		AmmoKind active = kind == null ? AmmoKind.DEF : kind;
		return rounds <= 0 ? new AmmoReserve(active, Map.of())
				: new AmmoReserve(active, Map.of(active, rounds));
	}
}
