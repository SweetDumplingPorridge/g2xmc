package dev.g2xmc.equipment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import dev.g2xmc.net.GearOpenPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

class GearOpenPayloadTest {
	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	@Test
	void theOpenIntentRoundTripsAsAnEmptyPacket() {
		RegistryFriendlyByteBuf buffer = buffer();
		GearOpenPayload.CODEC.encode(buffer, GearOpenPayload.INSTANCE);
		assertEquals(0, buffer.readableBytes(), "the open intent must carry no state");
		GearOpenPayload decoded = GearOpenPayload.CODEC.decode(buffer);
		assertEquals(GearOpenPayload.INSTANCE, decoded,
				"the open intent must decode back to the singleton");
	}

	@Test
	void thePacketIdStaysStable() {
		assertEquals("g2xmc:gear_open_v1", GearOpenPayload.TYPE.id().toString());
	}
}
