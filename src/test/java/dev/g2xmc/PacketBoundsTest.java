package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import dev.g2xmc.net.PacketBounds;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

/**
 * The bounds checks added for security audit SEC-04.
 *
 * <p>The review asked for a normal round-trip and for a rejected out-of-range
 * value, not just the happy path. These use the raw {@link FriendlyByteBuf}
 * helpers rather than a payload codec, because the payloads need a registry-aware
 * buffer; the rule under test is the bound itself.
 */
class PacketBoundsTest {
	@Test
	void aNormalCountPassesThrough() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeVarInt(5);
		assertEquals(5, PacketBounds.count(buffer, 64, "test"));
	}

	@Test
	void zeroIsAllowed() {
		// An empty collection is legitimate: a player with no unlocks, no zones.
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeVarInt(0);
		assertEquals(0, PacketBounds.count(buffer, 64, "test"));
	}

	@Test
	void theExactMaximumIsAllowed() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeVarInt(64);
		assertEquals(64, PacketBounds.count(buffer, 64, "test"));
	}

	@Test
	void oneOverTheMaximumIsRejected() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeVarInt(65);
		assertThrows(io.netty.handler.codec.DecoderException.class,
				() -> PacketBounds.count(buffer, 64, "test"),
				"a count above the ceiling must be rejected before allocation");
	}

	@Test
	void aHugeCountIsRejected() {
		// This is the shape that made the client try to allocate gigabytes.
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeVarInt(Integer.MAX_VALUE);
		assertThrows(io.netty.handler.codec.DecoderException.class,
				() -> PacketBounds.count(buffer, 256, "test"));
	}

	@Test
	void aNegativeCountIsRejected() {
		// VarInt can encode a negative; `new int[size]` with it would throw deep in
		// the allocator instead of failing the decode with a clear message.
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeVarInt(-1);
		assertThrows(io.netty.handler.codec.DecoderException.class,
				() -> PacketBounds.count(buffer, 64, "test"));
	}

	@Test
	void aBoundedStringRoundTrips() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeUtf("wind_dash", 64);
		assertEquals("wind_dash", PacketBounds.string(buffer, 64, "id"));
	}
}
