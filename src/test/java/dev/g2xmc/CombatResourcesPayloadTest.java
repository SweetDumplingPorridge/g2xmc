package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.g2xmc.net.CombatResourcesPayload;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

class CombatResourcesPayloadTest {
	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	@Test
	void aSnapshotRoundTripsIncludingARealZeroShieldAndEnabledFlag() {
		CombatResourcesPayload enabled = new CombatResourcesPayload(42.5F, 100.0F, 0.0F, true, 210, 0, 64, true, 1950, 0);
		RegistryFriendlyByteBuf first = buffer();
		CombatResourcesPayload.CODEC.encode(first, enabled);
		CombatResourcesPayload decoded = CombatResourcesPayload.CODEC.decode(first);
		assertEquals(210, decoded.arc());
		assertEquals(0, decoded.shieldPercent());
		assertEquals(enabled.stamina(), decoded.stamina(), 1e-4F);
		assertEquals(enabled.staminaMax(), decoded.staminaMax(), 1e-4F);
		assertEquals(1950, decoded.foodHundredths());
		assertEquals(0, decoded.saturationHundredths());
		assertEquals(0.0F, decoded.shield(), 1e-4F, "a real zero shield must survive the wire");
		assertTrue(decoded.shieldEnabled(), "the enabled flag must survive the wire");

		CombatResourcesPayload disabled = new CombatResourcesPayload(10.0F, 100.0F, 0.0F, false, 0, 0, 0, false, 2000, 500);
		RegistryFriendlyByteBuf second = buffer();
		CombatResourcesPayload.CODEC.encode(second, disabled);
		CombatResourcesPayload decodedDisabled = CombatResourcesPayload.CODEC.decode(second);
		assertFalse(decodedDisabled.shieldEnabled(), "a disabled shield must round-trip as disabled");
	}

	@Test
	void negativeAndNonFiniteAmountsAreRejectedBeforeSending() {
		for (float value : new float[] { -0.1F, Float.NaN, Float.POSITIVE_INFINITY }) {
			assertThrows(IllegalArgumentException.class,
					() -> new CombatResourcesPayload(value, 100.0F, 0.0F, false, 0, 0, 0, false, 2000, 500),
					"stamina must reject " + value);
			assertThrows(IllegalArgumentException.class,
					() -> new CombatResourcesPayload(10.0F, value, 0.0F, false, 0, 0, 0, false, 2000, 500),
					"staminaMax must reject " + value);
			assertThrows(IllegalArgumentException.class,
					() -> new CombatResourcesPayload(10.0F, 100.0F, value, false, 0, 0, 0, false, 2000, 500),
					"shield must reject " + value);
		}
	}

	@Test
	void foodAndSaturationAreBoundedInHundredths() {
		for (int bad : new int[]{-1, 2001}) {
			assertThrows(IllegalArgumentException.class, () ->
					new CombatResourcesPayload(0, 100, 0, false, 0, 0, 0, false, bad, 0));
			assertThrows(IllegalArgumentException.class, () ->
					new CombatResourcesPayload(0, 100, 0, false, 0, 0, 0, false, 0, bad));
		}
	}

	@Test
	void aHostileSnapshotIsRejectedOnDecode() {
		RegistryFriendlyByteBuf buffer = buffer();
		buffer.writeFloat(10.0F);
		buffer.writeFloat(Float.NaN);
		buffer.writeFloat(0.0F);
		buffer.writeBoolean(true);
		assertThrows(DecoderException.class, () -> CombatResourcesPayload.CODEC.decode(buffer));
	}
}
