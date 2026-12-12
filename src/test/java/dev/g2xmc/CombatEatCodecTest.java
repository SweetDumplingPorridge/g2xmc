package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.g2xmc.net.CombatBackpackClosePayload;
import dev.g2xmc.net.CombatBackpackOpenPayload;
import dev.g2xmc.net.CombatEatPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

/** The S3b request layout and its cheap pre-budget format check. */
class CombatEatCodecTest {
	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	@Test
	void theRequestRoundTripsWithItsSlotAndHint() {
		CombatEatPayload original = new CombatEatPayload(UUID.randomUUID(), 7, "minecraft:apple");
		RegistryFriendlyByteBuf buffer = buffer();
		CombatEatPayload.CODEC.encode(buffer, original);
		assertEquals(original, CombatEatPayload.CODEC.decode(buffer));
	}

	@Test
	void theWireLayoutIsTheDocumentedOne() {
		UUID id = new UUID(0x1122334455667788L, 0x99AABBCCDDEEFF00L);
		RegistryFriendlyByteBuf buffer = buffer();
		buffer.writeLong(id.getMostSignificantBits());
		buffer.writeLong(id.getLeastSignificantBits());
		buffer.writeVarInt(12);
		buffer.writeUtf("minecraft:apple", CombatEatPayload.MAX_HINT_LENGTH);

		assertEquals(new CombatEatPayload(id, 12, "minecraft:apple"),
				CombatEatPayload.CODEC.decode(buffer));
	}

	@Test
	void malformedSlotOrHintIsRejectedBeforeTheBudget() {
		assertTrue(new CombatEatPayload(UUID.randomUUID(), 0, "").hasValidFormat());
		assertFalse(new CombatEatPayload(UUID.randomUUID(), -1, "").hasValidFormat());
		assertFalse(new CombatEatPayload(UUID.randomUUID(), 36, "").hasValidFormat());
		assertFalse(new CombatEatPayload(UUID.randomUUID(), 0,
				"x".repeat(CombatEatPayload.MAX_HINT_LENGTH + 1)).hasValidFormat());
		assertFalse(new CombatEatPayload(UUID.randomUUID(), 0, null).hasValidFormat());
	}

	@Test
	void thePacketIdsStayStable() {
		assertEquals("g2xmc:combat_eat", CombatEatPayload.TYPE.id().toString());
		assertEquals("g2xmc:combat_backpack_open", CombatBackpackOpenPayload.TYPE.id().toString());
		assertEquals("g2xmc:combat_backpack_close", CombatBackpackClosePayload.TYPE.id().toString());
	}
}
