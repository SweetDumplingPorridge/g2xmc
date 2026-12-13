package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.g2xmc.net.CombatEatProgressPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

/** The optional S3c eat-progress layout and its bounds. */
class CombatEatProgressCodecTest {
	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	@Test
	void theProgressRoundTrips() {
		CombatEatProgressPayload original = new CombatEatProgressPayload(
				UUID.randomUUID(), 7, 21, 32, CombatEatProgressPayload.ACTIVE, 0);
		RegistryFriendlyByteBuf buffer = buffer();
		CombatEatProgressPayload.CODEC.encode(buffer, original);
		assertEquals(original, CombatEatProgressPayload.CODEC.decode(buffer));
	}

	@Test
	void invalidProgressIsRejected() {
		UUID id = UUID.randomUUID();
		assertThrows(IllegalArgumentException.class, () -> new CombatEatProgressPayload(
				id, -1, 0, 0, CombatEatProgressPayload.ACTIVE, 0));
		assertThrows(IllegalArgumentException.class, () -> new CombatEatProgressPayload(
				id, 0, 33, 32, CombatEatProgressPayload.ACTIVE, 0));
		assertThrows(IllegalArgumentException.class, () -> new CombatEatProgressPayload(
				id, 0, 0, 32, 3, 0));
	}

	@Test
	void thePacketIdStaysStable() {
		assertEquals("g2xmc:combat_eat_progress_v1", CombatEatProgressPayload.TYPE.id().toString());
	}
}
