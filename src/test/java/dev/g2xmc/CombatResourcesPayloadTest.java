package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import dev.g2xmc.net.CombatResourcesPayload;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * The optional combat-resource companion.
 *
 * <p>The payload has no registry fields, so an empty registry is enough. The
 * important input distinction is outside this class: no payload means "unknown"
 * (the client shows "—"), while a payload with {@code shield = 0} is a real zero.
 * The GameTest covers both sides of that; here we pin the values and the bounds.
 */
class CombatResourcesPayloadTest {
	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	@Test
	void aSnapshotRoundTripsIncludingARealZeroShield() {
		CombatResourcesPayload original = new CombatResourcesPayload(42.5F, 100.0F, 0.0F);

		RegistryFriendlyByteBuf buffer = buffer();
		CombatResourcesPayload.CODEC.encode(buffer, original);
		CombatResourcesPayload decoded = CombatResourcesPayload.CODEC.decode(buffer);

		assertEquals(original.stamina(), decoded.stamina(), 1e-4F);
		assertEquals(original.staminaMax(), decoded.staminaMax(), 1e-4F);
		assertEquals(0.0F, decoded.shield(), 1e-4F, "a real zero shield must survive the wire");
	}

	@Test
	void negativeAndNonFiniteAmountsAreRejectedBeforeSending() {
		for (float value : new float[] { -0.1F, Float.NaN, Float.POSITIVE_INFINITY }) {
			assertThrows(IllegalArgumentException.class,
					() -> new CombatResourcesPayload(value, 100.0F, 0.0F),
					"stamina must reject " + value);
			assertThrows(IllegalArgumentException.class,
					() -> new CombatResourcesPayload(10.0F, value, 0.0F),
					"staminaMax must reject " + value);
			assertThrows(IllegalArgumentException.class,
					() -> new CombatResourcesPayload(10.0F, 100.0F, value),
					"shield must reject " + value);
		}
	}

	@Test
	void aHostileSnapshotIsRejectedOnDecode() {
		RegistryFriendlyByteBuf buffer = buffer();
		buffer.writeFloat(10.0F);
		buffer.writeFloat(Float.NaN);
		buffer.writeFloat(0.0F);
		assertThrows(DecoderException.class, () -> CombatResourcesPayload.CODEC.decode(buffer));
	}
}
