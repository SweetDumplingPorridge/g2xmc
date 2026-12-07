package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.g2xmc.combat.Bars;
import dev.g2xmc.net.CombatResourcesPayload;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * The combat_resources wire format and the bar arithmetic behind the B7 HUD.
 *
 * <p>The payload record itself cannot be loaded here: its static initialiser calls
 * {@code G2xmc.id(...)}, which needs the registry bootstrap, and these unit tests
 * deliberately stay bootstrap-free (see {@link CombatModuleTest}). So the codec is
 * written by hand through {@link Bars#encode}/{@link Bars#decode}, which is the
 * same pair the record delegates to -- the test is not a second implementation.
 */
class CombatBarsTest {
	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	private static CombatResourcesPayload sample() {
		return new CombatResourcesPayload(80.0, 100.0, 12.5, 40.0, 30.0, 45.0, 3.0, 10.0);
	}

	@Test
	void roundTripKeepsEveryBar() {
		RegistryFriendlyByteBuf buf = buffer();
		Bars.encode(sample(), buf);
		CombatResourcesPayload decoded = Bars.decode(buf);
		assertEquals(80.0f, (float) decoded.stamina());
		assertEquals(100.0f, (float) decoded.staminaMax());
		assertEquals(12.5f, (float) decoded.shield());
		assertEquals(40.0f, (float) decoded.shieldMax());
		assertEquals(30.0f, (float) decoded.armour());
		assertEquals(45.0f, (float) decoded.armourMax());
		assertEquals(3.0f, (float) decoded.pain());
		assertEquals(10.0f, (float) decoded.painMax());
		assertEquals(0, buf.readableBytes(), "the decoder must consume the whole payload");
	}

	/** The layout is exactly four pairs of floats; nothing else rides along. */
	@Test
	void theWireLayoutIsOnlyTheEightBarFloats() {
		RegistryFriendlyByteBuf buf = buffer();
		Bars.encode(sample(), buf);
		assertEquals(8 * Float.BYTES, buf.readableBytes(),
				"combat_resources carries eight floats and no countdown field");
	}

	/**
	 * The channel id is versioned on purpose (second-round review, PR #20).
	 *
	 * <p>A preview build of this branch shipped {@code combat_resources} with a
	 * trailing varint. Reusing that id for a shorter layout is the SEC-04 mistake:
	 * the client would read eight floats and hand the leftover byte to the next
	 * packet. Pinning the id here means the change cannot be undone by accident.
	 */
	@Test
	void theChannelIdIsVersionedSoTheOldLayoutCannotBeCrossRead() {
		assertEquals("g2xmc:combat_resources_v2", CombatResourcesPayload.TYPE.id().toString(),
				"the four-bar layout must not reuse the preview id, whose layout carried a varint");
	}

	@Test
	void encoderClampsRatherThanSendingAnUnreadableValue() {
		RegistryFriendlyByteBuf buf = buffer();
		Bars.encode(new CombatResourcesPayload(-5.0, 100.0, Double.NaN, 40.0, 1e9, 45.0, 0.0, 0.0), buf);
		CombatResourcesPayload decoded = Bars.decode(buf);
		assertEquals(0.0f, (float) decoded.stamina(), "a negative bar must be clamped to 0");
		assertEquals(0.0f, (float) decoded.shield(), "NaN must be clamped to 0, not propagated");
		assertEquals((float) CombatResourcesPayload.MAX_BAR_VALUE, (float) decoded.armour());
	}

	@Test
	void decoderRejectsANegativeBar() {
		RegistryFriendlyByteBuf buf = buffer();
		buf.writeFloat(-1.0f);
		for (int i = 0; i < 7; i++) {
			buf.writeFloat(1.0f);
		}
		DecoderException error = assertThrows(DecoderException.class, () -> Bars.decode(buf));
		assertTrue(error.getMessage().contains("stamina"), error.getMessage());
	}

	@Test
	void decoderRejectsNaN() {
		RegistryFriendlyByteBuf buf = buffer();
		buf.writeFloat(Float.NaN);
		for (int i = 0; i < 7; i++) {
			buf.writeFloat(1.0f);
		}
		assertThrows(DecoderException.class, () -> Bars.decode(buf));
	}

	@Test
	void decoderRejectsAnOversizedBar() {
		RegistryFriendlyByteBuf buf = buffer();
		buf.writeFloat((float) (CombatResourcesPayload.MAX_BAR_VALUE + 1.0));
		for (int i = 0; i < 7; i++) {
			buf.writeFloat(1.0f);
		}
		assertThrows(DecoderException.class, () -> Bars.decode(buf));
	}

	@Test
	void fractionClampsAndNeverDividesByZero() {
		assertEquals(0.5, Bars.fraction(50.0, 100.0));
		assertEquals(1.0, Bars.fraction(200.0, 100.0), "an over-full bar must clamp to 1");
		assertEquals(0.0, Bars.fraction(0.0, 0.0), "a zero cap must read as empty, not NaN");
		assertEquals(0.0, Bars.fraction(10.0, -1.0), "a negative cap must read as empty");
		assertEquals(0.0, Bars.fraction(Double.NaN, 100.0));
		assertFalse(Double.isNaN(Bars.fraction(0.0, 0.0)));
	}

	@Test
	void filledWidthRoundsDownButKeepsAPixelWhenFilled() {
		assertEquals(0, Bars.filledWidth(80, 0.0));
		assertEquals(1, Bars.filledWidth(80, 0.001), "a non-empty bar must show at least one pixel");
		assertEquals(40, Bars.filledWidth(80, 0.5));
		assertEquals(80, Bars.filledWidth(80, 1.0));
		assertEquals(0, Bars.filledWidth(0, 0.5), "a zero-width bar draws nothing");
		assertEquals(0, Bars.filledWidth(80, Double.NaN));
	}

	@Test
	void sameBarsComparesTheWireValuesOnly() {
		CombatResourcesPayload a = new CombatResourcesPayload(80.0, 100.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
		CombatResourcesPayload b = new CombatResourcesPayload(80.0, 100.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
		assertTrue(dev.g2xmc.combat.BarSync.sameBars(a, b),
				"identical snapshots must compare equal so the throttle can skip them");
		CombatResourcesPayload c = new CombatResourcesPayload(79.0, 100.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
		assertFalse(dev.g2xmc.combat.BarSync.sameBars(a, c), "a moved bar must force a resend");
	}
}

