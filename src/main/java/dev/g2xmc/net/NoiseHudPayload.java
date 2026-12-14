package dev.g2xmc.net;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.noise.NoiseSnapshot;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Server -&gt; client read-only copy of the noise bus's recent window, for the debug
 * HUD (S5-3, {@code DECISIONS D97}).
 *
 * <p><b>What it is.</b> A snapshot: the newest {@link #MAX_ENTRIES} emissions the
 * server still remembers, oldest first, each reduced to the fields a HUD needs to
 * draw it — kind, position, resolved radius, source (when there is one), the
 * level's game time and the bus's own sequence. Nothing else travels: no
 * {@code ItemStack}, no model instance, no level reference, so a client cannot
 * learn anything the server did not already state in a debug line.
 *
 * <p><b>Read-only by construction.</b> The channel is registered server-to-client
 * only and no receiver is registered for it anywhere in this repository, so
 * receiving one cannot change a single server value: the client has nothing to
 * call. There is deliberately no subscription intent either — the send side is a
 * server-side timer ({@code NoiseHud}), not something a client asks for, so no
 * new client-to-server entry point exists (and nothing needs
 * {@code RequestBudget}, which exists to bound client requests).
 *
 * <p><b>Why the window is fixed and small.</b> {@link NoiseBus} keeps
 * {@code HISTORY_LIMIT} entries for the text readout; a HUD shows a handful, so
 * the packet carries at most {@link #MAX_ENTRIES} and the <em>newest</em> ones.
 * The bound is stated once, here, and enforced on both sides: the builder slices
 * to it, the constructor refuses a longer list (a programming error, not peer
 * input), and the decoder rejects a larger count off the wire before allocating
 * anything ({@link PacketBounds}). The dimension id is a bounded string for the
 * same reason; every other field has a fixed width.
 *
 * <p>The layout is fixed: a count, then that many entries of
 * {@code kind + x/y/z + radius + hasSource(+uuid) + sequence + gameTime + dimension}.
 * A future field therefore needs a new payload id rather than a longer body, so an
 * older client cannot silently misread the one after it.
 */
public record NoiseHudPayload(List<Entry> entries) implements CustomPacketPayload {
	/**
	 * How many emissions one packet may carry.
	 *
	 * <p>8 is what a debug overlay can show at once without turning into a log; it
	 * is a bound, not a tuning knob (raising it only makes the packet bigger).
	 */
	public static final int MAX_ENTRIES = 8;

	/**
	 * Upper bound for a dimension id on the wire.
	 *
	 * <p>Vanilla ids are short ({@code minecraft:overworld}); 128 is far above any
	 * real one and far below anything that would matter for memory, the same bound
	 * the other payloads use for registry ids.
	 */
	public static final int MAX_DIMENSION_CHARS = 128;

	public static final CustomPacketPayload.Type<NoiseHudPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("noise_hud_v1"));

	/**
	 * One remembered emission, as the HUD sees it.
	 *
	 * @param kind      what produced the noise, written as {@link NoiseKind#code()}
	 * @param x         the noise's position
	 * @param y         the noise's position
	 * @param z         the noise's position
	 * @param radius    the radius the model resolved, in blocks, {@code >= 0}
	 * @param source    who caused it; empty for ambient noise, never null
	 * @param dimension the level it happened in, as an id
	 * @param sequence  the bus's emission counter: the only reliable ordering key,
	 *                  because a level's game time can stand still
	 * @param gameTime  the level's game time at the moment of emission
	 */
	public record Entry(NoiseKind kind, double x, double y, double z, double radius, Optional<UUID> source,
			Identifier dimension, long sequence, long gameTime) {
		public Entry {
			Objects.requireNonNull(kind, "a noise HUD entry needs a kind");
			Objects.requireNonNull(source, "source is empty, not null, when nothing caused the noise");
			Objects.requireNonNull(dimension, "a noise HUD entry needs the dimension it happened in");
			if (!finite(x) || !finite(y) || !finite(z)) {
				throw new IllegalArgumentException("a noise HUD position must be finite, was ("
						+ x + ", " + y + ", " + z + ")");
			}
			if (!finite(radius) || radius < 0.0) {
				throw new IllegalArgumentException("a noise HUD radius must be finite and >= 0, was " + radius);
			}
			if (sequence < 0L) {
				throw new IllegalArgumentException("a noise HUD sequence must be >= 0, was " + sequence);
			}
			if (gameTime < 0L) {
				throw new IllegalArgumentException("a noise HUD game time must be >= 0, was " + gameTime);
			}
			if (dimension.toString().length() > MAX_DIMENSION_CHARS) {
				throw new IllegalArgumentException("a noise HUD dimension id must be at most "
						+ MAX_DIMENSION_CHARS + " characters, was " + dimension.toString().length());
			}
		}

		/** The position as a vector, so a consumer does not rebuild it from three fields. */
		public Vec3 position() {
			return new Vec3(x, y, z);
		}
	}

	public NoiseHudPayload {
		entries = List.copyOf(entries);
		if (entries.size() > MAX_ENTRIES) {
			throw new IllegalArgumentException("a noise HUD packet carries at most " + MAX_ENTRIES
					+ " entries, was " + entries.size());
		}
	}

	/**
	 * The wire format: a bounded count, then fixed-width entries.
	 *
	 * <p>The count is written from {@code entries.size()} and read through
	 * {@link PacketBounds#count}, so a hostile or newer server cannot make the
	 * client allocate an arbitrary list; the dimension string is read through
	 * {@link PacketBounds#string}, so it cannot be unbounded either. Everything a
	 * decode can reject is rejected with {@link DecoderException}, which the packet
	 * pipeline turns into a disconnect — the correct answer to a peer whose message
	 * shape this build does not model.
	 */
	public static final StreamCodec<RegistryFriendlyByteBuf, NoiseHudPayload> CODEC =
			CustomPacketPayload.codec((payload, buffer) -> {
				buffer.writeVarInt(payload.entries().size());
				for (Entry entry : payload.entries()) {
					buffer.writeByte(entry.kind().code());
					buffer.writeDouble(entry.x());
					buffer.writeDouble(entry.y());
					buffer.writeDouble(entry.z());
					buffer.writeDouble(entry.radius());
					buffer.writeBoolean(entry.source().isPresent());
					entry.source().ifPresent(buffer::writeUUID);
					buffer.writeVarLong(entry.sequence());
					buffer.writeVarLong(entry.gameTime());
					buffer.writeUtf(entry.dimension().toString(), MAX_DIMENSION_CHARS);
				}
			}, buffer -> {
				int size = PacketBounds.count(buffer, MAX_ENTRIES, "noise HUD entries");
				List<Entry> entries = new ArrayList<>(size);
				for (int i = 0; i < size; i++) {
					NoiseKind kind = NoiseKind.byCode(buffer.readUnsignedByte());
					if (kind == null) {
						throw new DecoderException("g2xmc: noise_hud_v1 carries a kind code this build"
								+ " does not model at entry " + i);
					}
					double x = buffer.readDouble();
					double y = buffer.readDouble();
					double z = buffer.readDouble();
					double radius = buffer.readDouble();
					if (!finite(x) || !finite(y) || !finite(z)) {
						throw new DecoderException("g2xmc: noise_hud_v1 position " + i
								+ " is not finite");
					}
					if (!finite(radius) || radius < 0.0) {
						throw new DecoderException("g2xmc: noise_hud_v1 radius " + i
								+ " must be finite and >= 0, was " + radius);
					}
					Optional<UUID> source = buffer.readBoolean() ? Optional.of(buffer.readUUID())
							: Optional.empty();
					long sequence = buffer.readVarLong();
					long gameTime = buffer.readVarLong();
					if (sequence < 0L || gameTime < 0L) {
						throw new DecoderException("g2xmc: noise_hud_v1 entry " + i
								+ " has a negative sequence or game time");
					}
					String raw = PacketBounds.string(buffer, MAX_DIMENSION_CHARS, "noise HUD dimension");
					Identifier dimension = Identifier.tryParse(raw);
					if (dimension == null) {
						throw new DecoderException("g2xmc: noise_hud_v1 entry " + i
								+ " carries an invalid dimension id");
					}
					entries.add(new Entry(kind, x, y, z, radius, source, dimension, sequence, gameTime));
				}
				return new NoiseHudPayload(entries);
			});

	/**
	 * The newest {@link #MAX_ENTRIES} emissions of a history, oldest first.
	 *
	 * <p>The server's history is longer than a packet may be
	 * ({@link NoiseBus#HISTORY_LIMIT}), so this <b>truncates from the old end</b>:
	 * a HUD wants what just happened, and the last element of the returned list is
	 * therefore always the newest emission the bus holds. A read-only copy — a
	 * {@link NoiseBus.HistoryEntry} list is already immutable, and the entries are
	 * converted, not referenced, so a consumer cannot reach the bus through them.
	 *
	 * <p>An entry whose dimension id is longer than {@link #MAX_DIMENSION_CHARS} is
	 * dropped rather than allowed to break the whole packet: the id is not
	 * truncatable (a truncated id names nothing), and losing one exotic debug line
	 * is better than an exception inside the server tick.
	 */
	public static NoiseHudPayload of(List<NoiseBus.HistoryEntry> history) {
		Objects.requireNonNull(history, "a noise HUD snapshot needs the history it copies");
		int from = Math.max(0, history.size() - MAX_ENTRIES);
		List<Entry> entries = new ArrayList<>(Math.min(history.size(), MAX_ENTRIES));
		for (NoiseBus.HistoryEntry record : history.subList(from, history.size())) {
			NoiseSnapshot snapshot = record.snapshot();
			NoiseEvent event = snapshot.event();
			if (event.dimension().toString().length() > MAX_DIMENSION_CHARS) {
				continue;
			}
			Vec3 position = event.position();
			entries.add(new Entry(event.kind(), position.x, position.y, position.z, snapshot.radius(),
					event.source(), event.dimension(), record.sequence(), record.gameTime()));
		}
		return new NoiseHudPayload(entries);
	}

	/** The sequence of the newest entry, or {@code -1} when the window is empty. */
	public long latestSequence() {
		return entries.isEmpty() ? -1L : entries.get(entries.size() - 1).sequence();
	}

	/** Local duplicate of the shipped finiteness rule, so a decode check reads on its own. */
	private static boolean finite(double value) {
		return Double.isFinite(value);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
