package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.g2xmc.combat.CombatManualPickup;
import dev.g2xmc.net.CombatPickupReceiptPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

class CombatPickupReceiptCodecTest {
	@Test
	void theReceiptRoundTripsForEveryOutcome() {
		for (var outcome : CombatManualPickup.Outcome.values()) {
			var original = new CombatPickupReceiptPayload(7, Long.MAX_VALUE, 123456789012L, outcome.ordinal() + 1);
			var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
			try {
				CombatPickupReceiptPayload.CODEC.encode(buffer, original);
				assertEquals(original, CombatPickupReceiptPayload.CODEC.decode(buffer));
			} finally {
				buffer.release();
			}
		}
		assertEquals("g2xmc:combat_pickup_receipt_v1", CombatPickupReceiptPayload.TYPE.id().toString());
	}

	@Test
	void invalidReceiptIsRejected() {
		assertThrows(IllegalArgumentException.class, () -> new CombatPickupReceiptPayload(0, 1, 1, 1));
		assertThrows(IllegalArgumentException.class, () -> new CombatPickupReceiptPayload(1, 0, 1, 1));
		assertThrows(IllegalArgumentException.class, () -> new CombatPickupReceiptPayload(1, 1, 0, 1));
		assertThrows(IllegalArgumentException.class, () -> new CombatPickupReceiptPayload(1, 1, 1, 0));
		assertThrows(IllegalArgumentException.class, () -> new CombatPickupReceiptPayload(1, 1, 1,
				CombatManualPickup.Outcome.values().length + 1));
	}

	@Test
	void onlyExactIntentMatchesEvenForEqualOutcomes() {
		int full = CombatManualPickup.Outcome.INVENTORY_FULL.ordinal() + 1;
		var earlier = new CombatPickupReceiptPayload(7, 9, 11, full);
		var latest = new CombatPickupReceiptPayload(7, 9, 12, full);
		assertFalse(earlier.matches(7, 9, 12));
		assertTrue(latest.matches(7, 9, 12));
		assertFalse(latest.matches(8, 9, 12));
		assertFalse(latest.matches(7, 10, 12));
	}
}
