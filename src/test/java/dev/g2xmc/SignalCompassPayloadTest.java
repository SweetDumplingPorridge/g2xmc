package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import dev.g2xmc.net.SignalCompassPayload;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;

class SignalCompassPayloadTest {
	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	@Test
	void targetAndModeRoundTrip() {
		Identifier dim = Identifier.withDefaultNamespace("overworld");
		SignalCompassPayload original = new SignalCompassPayload(true, true, -12, 64, 300, dim, true);
		RegistryFriendlyByteBuf buffer = buffer();
		SignalCompassPayload.CODEC.encode(buffer, original);
		assertEquals(original, SignalCompassPayload.CODEC.decode(buffer));

		SignalCompassPayload none = new SignalCompassPayload(false, false, 0, 0, 0, dim);
		buffer = buffer();
		SignalCompassPayload.CODEC.encode(buffer, none);
		assertEquals(none, SignalCompassPayload.CODEC.decode(buffer));
	}

	@Test
	void invalidDimensionIdOnWireIsRejected() {
		RegistryFriendlyByteBuf buffer = buffer();
		buffer.writeBoolean(false);
		buffer.writeBoolean(false);
		buffer.writeInt(0);
		buffer.writeInt(0);
		buffer.writeInt(0);
		buffer.writeUtf("not a valid id", SignalCompassPayload.MAX_DIMENSION_CHARS);
		assertThrows(DecoderException.class, () -> SignalCompassPayload.CODEC.decode(buffer));
	}

	@Test
	void constructorRejectsMissingOrOverlongDimension() {
		assertThrows(NullPointerException.class,
				() -> new SignalCompassPayload(false, false, 0, 0, 0, null));
		Identifier overlong = Identifier.fromNamespaceAndPath("g2xmc",
				"a".repeat(SignalCompassPayload.MAX_DIMENSION_CHARS));
		assertThrows(IllegalArgumentException.class,
				() -> new SignalCompassPayload(false, false, 0, 0, 0, overlong));
	}
}
