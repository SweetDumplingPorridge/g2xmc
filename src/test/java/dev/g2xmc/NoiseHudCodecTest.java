package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.g2xmc.net.NoiseHudPayload;
import dev.g2xmc.net.NoiseHudPayload.Entry;
import dev.g2xmc.noise.NoiseKind;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;

/**
 * The {@code g2xmc:noise_hud_v1} wire format (S5-3, D97).
 *
 * <p>What is asserted here is the contract the cloud work group's HUD reads: a
 * window with and without a source survives the round trip byte for byte, an
 * empty window is legal, and every value a peer could lie about is refused rather
 * than clamped or guessed — the entry count, a kind code this build does not
 * model, a non-finite position, a negative radius, a negative sequence and a
 * dimension id that is invalid or too long.
 *
 * <p>Why a rejected value matters more than a clamped one: the decoder runs on the
 * receiving side, so "clamp" would mean a client silently draws a noise that never
 * happened, and the readout's only job is to be believable.
 */
class NoiseHudCodecTest {
	private static final UUID SOURCE = UUID.fromString("00000000-0000-0000-0000-0000000000c1");

	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	private static Entry entry(NoiseKind kind, double x, double radius, Optional<UUID> source, long sequence) {
		return new Entry(kind, x, 64.5, -8.25, radius, source, G2xmc.id("patrol"), sequence, 1200L + sequence);
	}

	@Test
	void roundTripsTheWindowInOrderWithAndWithoutASource() {
		NoiseHudPayload fixture = new NoiseHudPayload(List.of(
				entry(NoiseKind.FIRE, 1.5, 11.2, Optional.of(SOURCE), 7L),
				entry(NoiseKind.RELOAD, 1.5, 2.4, Optional.empty(), 8L),
				entry(NoiseKind.EXPLOSION, 3.25, 20.0, Optional.of(SOURCE), 9L)));
		RegistryFriendlyByteBuf buffer = buffer();
		try {
			NoiseHudPayload.CODEC.encode(buffer, fixture);
			NoiseHudPayload decoded = NoiseHudPayload.CODEC.decode(buffer);
			assertEquals(fixture, decoded);
			assertEquals(List.of(NoiseKind.FIRE, NoiseKind.RELOAD, NoiseKind.EXPLOSION),
					decoded.entries().stream().map(Entry::kind).toList(),
					"the window must stay in the order the bus remembered it");
			assertEquals(9L, decoded.latestSequence());
			assertEquals(0, buffer.readableBytes(), "the codec must consume exactly what it wrote");
		} finally {
			buffer.release();
		}
	}

	@Test
	void roundTripsAnEmptyWindow() {
		NoiseHudPayload fixture = new NoiseHudPayload(List.of());
		RegistryFriendlyByteBuf buffer = buffer();
		try {
			NoiseHudPayload.CODEC.encode(buffer, fixture);
			NoiseHudPayload decoded = NoiseHudPayload.CODEC.decode(buffer);
			assertEquals(fixture, decoded);
			assertEquals(-1L, decoded.latestSequence(), "an empty window has no newest sequence");
			assertEquals(0, buffer.readableBytes());
		} finally {
			buffer.release();
		}
	}

	@Test
	void thePayloadRefusesToCarryMoreThanTheCeiling() {
		assertThrows(IllegalArgumentException.class,
				() -> new NoiseHudPayload(java.util.Collections.nCopies(NoiseHudPayload.MAX_ENTRIES + 1,
						entry(NoiseKind.FIRE, 0.0, 1.0, Optional.empty(), 0L))),
				"a longer window is a build error, not a packet");
	}

	@Test
	void aCountAboveTheCeilingIsRefusedBeforeAllocating() {
		RegistryFriendlyByteBuf buffer = buffer();
		try {
			// The shape that would make a client allocate an arbitrary list.
			buffer.writeVarInt(NoiseHudPayload.MAX_ENTRIES + 1);
			assertThrows(DecoderException.class, () -> NoiseHudPayload.CODEC.decode(buffer));
		} finally {
			buffer.release();
		}
	}

	@Test
	void anUnknownKindCodeIsRefused() {
		RegistryFriendlyByteBuf buffer = buffer();
		try {
			buffer.writeVarInt(1);
			buffer.writeByte(200);
			assertThrows(DecoderException.class, () -> NoiseHudPayload.CODEC.decode(buffer),
					"a kind code this build does not model must be refused, not mapped to a neighbour");
		} finally {
			buffer.release();
		}
	}

	@Test
	void aNonFinitePositionIsRefused() {
		RegistryFriendlyByteBuf buffer = buffer();
		try {
			writeEntryHeader(buffer, NoiseKind.FIRE);
			buffer.writeDouble(Double.NaN);
			buffer.writeDouble(64.0);
			buffer.writeDouble(0.0);
			buffer.writeDouble(4.0);
			assertThrows(DecoderException.class, () -> NoiseHudPayload.CODEC.decode(buffer));
		} finally {
			buffer.release();
		}
	}

	@Test
	void aNegativeRadiusIsRefused() {
		RegistryFriendlyByteBuf buffer = buffer();
		try {
			writeEntryHeader(buffer, NoiseKind.FIRE);
			buffer.writeDouble(0.0);
			buffer.writeDouble(64.0);
			buffer.writeDouble(0.0);
			buffer.writeDouble(-1.0);
			assertThrows(DecoderException.class, () -> NoiseHudPayload.CODEC.decode(buffer),
					"a negative radius is not a value a model can produce");
		} finally {
			buffer.release();
		}
	}

	@Test
	void aNegativeSequenceIsRefused() {
		RegistryFriendlyByteBuf buffer = buffer();
		try {
			writeEntryHeader(buffer, NoiseKind.FIRE);
			buffer.writeDouble(0.0);
			buffer.writeDouble(64.0);
			buffer.writeDouble(0.0);
			buffer.writeDouble(4.0);
			buffer.writeBoolean(false);
			buffer.writeVarLong(-1L);
			buffer.writeVarLong(0L);
			assertThrows(DecoderException.class, () -> NoiseHudPayload.CODEC.decode(buffer));
		} finally {
			buffer.release();
		}
	}

	@Test
	void anInvalidDimensionIdIsRefused() {
		RegistryFriendlyByteBuf buffer = buffer();
		try {
			writeEntryHeader(buffer, NoiseKind.RELOAD);
			buffer.writeDouble(0.0);
			buffer.writeDouble(64.0);
			buffer.writeDouble(0.0);
			buffer.writeDouble(2.4);
			buffer.writeBoolean(false);
			buffer.writeVarLong(0L);
			buffer.writeVarLong(0L);
			// Uppercase and spaces are not legal in an id, so this cannot be parsed.
			buffer.writeUtf("NOT A VALID ID", NoiseHudPayload.MAX_DIMENSION_CHARS);
			assertThrows(DecoderException.class, () -> NoiseHudPayload.CODEC.decode(buffer),
					"an unparsable dimension id must be refused");
		} finally {
			buffer.release();
		}
	}

	@Test
	void anOverlongDimensionIsRefused() {
		String overlong = "g2xmc:" + "a".repeat(NoiseHudPayload.MAX_DIMENSION_CHARS);
		RegistryFriendlyByteBuf buffer = buffer();
		try {
			writeEntryHeader(buffer, NoiseKind.RELOAD);
			buffer.writeDouble(0.0);
			buffer.writeDouble(64.0);
			buffer.writeDouble(0.0);
			buffer.writeDouble(2.4);
			buffer.writeBoolean(false);
			buffer.writeVarLong(0L);
			buffer.writeVarLong(0L);
			buffer.writeUtf(overlong);
			assertThrows(DecoderException.class, () -> NoiseHudPayload.CODEC.decode(buffer),
					"the dimension string is read with an explicit limit and must fail past it");
		} finally {
			buffer.release();
		}
	}

	/** The count prefix plus one entry's kind byte, for the hand-written rejection cases. */
	private static void writeEntryHeader(RegistryFriendlyByteBuf buffer, NoiseKind kind) {
		buffer.writeVarInt(1);
		buffer.writeByte(kind.code());
	}
}
