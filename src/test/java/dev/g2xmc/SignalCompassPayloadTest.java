package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import dev.g2xmc.net.SignalCompassPayload;
import dev.g2xmc.world.camp.SignalCompassState.Mode;
import dev.g2xmc.world.camp.SignalCompassGeometry.Direction;
import net.minecraft.core.BlockPos;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;

class SignalCompassPayloadTest {
	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	private void check(SignalCompassPayload p) {
		var buffer = buffer();
		SignalCompassPayload.CODEC.encode(buffer, p);
		assertEquals(p, SignalCompassPayload.CODEC.decode(buffer));
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void targetAndModeRoundTrip() {
		var dim = Identifier.withDefaultNamespace("overworld");
		check(new SignalCompassPayload(dim, Mode.UNEXPLORED, 600, Direction.NORTH, null, true, false));
		check(new SignalCompassPayload(dim, Mode.ACTIVE, 0, null, null, false, false));
		check(new SignalCompassPayload(dim, Mode.MARKER, 680, Direction.WEST, new BlockPos(-12,64,300), false, false));
	}

	@Test
	void invalidDimensionIdOnWireIsRejected() {
		var b = buffer();
		b.writeUtf("not a valid id");
		b.writeByte(0).writeLong(0).writeByte(0);
		assertThrows(DecoderException.class, () -> SignalCompassPayload.CODEC.decode(b));
	}

	@Test
	void constructorRejectsMissingOrOverlongDimensionAndFalsePrecision() {
		assertThrows(NullPointerException.class,
				() -> new SignalCompassPayload(null, Mode.ACTIVE, 0, null, null, false, false));
		var overlong = Identifier.fromNamespaceAndPath("g2xmc", "a".repeat(SignalCompassPayload.MAX_DIMENSION_CHARS));
		assertThrows(IllegalArgumentException.class,
				() -> new SignalCompassPayload(overlong, Mode.ACTIVE, 0, null, null, false, false));
		assertThrows(IllegalArgumentException.class, () -> new SignalCompassPayload(
				Identifier.withDefaultNamespace("overworld"), Mode.UNEXPLORED, 600, Direction.EAST, BlockPos.ZERO, true, false));
	}
}
