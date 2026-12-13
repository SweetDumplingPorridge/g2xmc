package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;

import dev.g2xmc.attachment.Attachment;
import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.combat.AimState;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;

/**
 * S4-1/S4-2 data contract: the attachment component round-trips, an empty record
 * reproduces the current numbers exactly, each effect only reads its own slot,
 * and an illegal combination is refused instead of being applied — on both the
 * persistence codec and the wire, because a packet has no {@code DataResult}.
 *
 * <p>The light pistol's authored values are used as the reference gun
 * ({@code noise = 1.0}, hip cone {@code 3.0°}, aimed cone {@code 1.05°}), because
 * the "unchanged" claims are only meaningful against real numbers.
 */
class AttachmentCodecTest {
	private static final double HIP = 3.0;
	private static final double ADS = 1.05;
	private static final double NOISE = 1.0;

	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	private static WeaponAttachments suppressed() {
		return WeaponAttachments.EMPTY.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id());
	}

	private static WeaponAttachments scoped() {
		return WeaponAttachments.EMPTY.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id());
	}

	// ---- empty means "the numbers we already had" --------------------------

	@Test
	void anEmptyRecordWritesNoField() {
		JsonObject json = WeaponAttachments.CODEC.encodeStart(JsonOps.INSTANCE, WeaponAttachments.EMPTY)
				.getOrThrow().getAsJsonObject();
		assertTrue(json.isEmpty(), "an empty attachment record must write no fields, wrote " + json);
	}

	@Test
	void anAbsentComponentDecodesToEmpty() {
		JsonObject json = new JsonObject();
		assertEquals(WeaponAttachments.EMPTY,
				WeaponAttachments.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(),
				"a stack without the component must read as no attachments");
	}

	@Test
	void theEmptyMultipliersLeaveEveryNumberExactlyWhereItWas() {
		assertEquals(1.0, WeaponAttachments.EMPTY.noiseMultiplier(),
				"no muzzle must leave the noise loudness alone");
		assertEquals(1.0, WeaponAttachments.EMPTY.adsSpreadMultiplier(),
				"no optic must leave the aimed cone alone");

		assertEquals(NOISE, NOISE * WeaponAttachments.EMPTY.noiseMultiplier(),
				"the shot's noise must be bit-identical without attachments");
		// The aimed cone goes through the raise interpolation, so "unchanged" is
		// asserted to 1e-12 rather than bit-exactly; the hip cone at raise 0 is the
		// term that must stay exact.
		assertEquals(ADS, AimState.spread(HIP, ADS * WeaponAttachments.EMPTY.adsSpreadMultiplier(), 1.0, false),
				1e-12, "the aimed cone must be unchanged without attachments");
		assertEquals(HIP, AimState.spread(HIP, ADS * WeaponAttachments.EMPTY.adsSpreadMultiplier(), 0.0, false),
				0.0, "the hip cone must be bit-identical without attachments");
	}

	// ---- round trips -------------------------------------------------------

	@Test
	void muzzleAndOpticRoundTripThroughNbt() {
		WeaponAttachments mounted = suppressed().with(AttachmentSlot.OPTIC, Attachments.SCOPE.id());
		Tag tag = WeaponAttachments.CODEC.encodeStart(NbtOps.INSTANCE, mounted).getOrThrow();
		assertEquals(mounted, WeaponAttachments.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow(),
				"attachments must survive persistence");
	}

	@Test
	void theStreamCodecRoundTripsBothEmptyAndMounted() {
		for (WeaponAttachments value : new WeaponAttachments[] { WeaponAttachments.EMPTY,
				suppressed(), scoped(), suppressed().with(AttachmentSlot.OPTIC, Attachments.SCOPE.id()) }) {
			RegistryFriendlyByteBuf buffer = buffer();
			WeaponAttachments.STREAM_CODEC.encode(buffer, value);
			assertEquals(value, WeaponAttachments.STREAM_CODEC.decode(buffer),
					"attachments must survive the network codec: " + value);
		}
	}

	@Test
	void unmountingOneSlotLeavesTheOtherAlone() {
		WeaponAttachments both = suppressed().with(AttachmentSlot.OPTIC, Attachments.SCOPE.id());
		assertEquals(scoped(), both.without(AttachmentSlot.MUZZLE),
				"pulling the muzzle must not touch the optic");
		assertEquals(suppressed(), both.without(AttachmentSlot.OPTIC),
				"pulling the optic must not touch the muzzle");
		assertTrue(both.without(AttachmentSlot.MUZZLE).without(AttachmentSlot.OPTIC).isEmpty(),
				"unmounting both must leave the empty record");
	}

	// ---- each effect reads only its own slot -------------------------------

	@Test
	void theSuppressorOnlyChangesNoise() {
		WeaponAttachments value = suppressed();
		assertEquals(Attachments.SUPPRESSOR.noiseMultiplier(), value.noiseMultiplier(), 0.0);
		assertTrue(value.noiseMultiplier() < 1.0, "a suppressor must actually lower the loudness");
		assertEquals(1.0, value.adsSpreadMultiplier(),
				"a muzzle attachment must not change the aimed cone");
		// The shot resolves noise as `mc.noise() * noiseMultiplier()`; damage, range and
		// armour piercing never read this record at all.
		assertEquals(0.35, NOISE * value.noiseMultiplier(), 1e-12,
				"the suppressed light pistol must emit 35% of its loudness");
	}

	@Test
	void theOpticOnlyChangesTheAimedCone() {
		WeaponAttachments value = scoped();
		assertEquals(1.0, value.noiseMultiplier(), "an optic must not change the noise");
		assertTrue(value.adsSpreadMultiplier() < 1.0, "a scope must actually tighten the aimed cone");

		double aimed = AimState.spread(HIP, ADS * value.adsSpreadMultiplier(), 1.0, false);
		assertEquals(ADS * Attachments.SCOPE.adsSpreadMultiplier(), aimed, 1e-12,
				"the scoped light pistol must use a tightened aimed cone");
		assertEquals(0.63, aimed, 1e-12, "1.05° * 0.60 must be 0.63°, got " + aimed);
		assertEquals(HIP, AimState.spread(HIP, ADS * value.adsSpreadMultiplier(), 0.0, true),
				0.0, "an optic must not tighten hip fire");
	}

	@Test
	void anIdFiledUnderTheWrongSlotAppliesNothing() {
		// Only reachable through the canonical constructor; the codec and `with`
		// both refuse it. Defence in depth: a misfiled id grants no bonus.
		WeaponAttachments misfiled = new WeaponAttachments(Optional.of(Attachments.SCOPE.id()), Optional.empty());
		assertEquals(1.0, misfiled.noiseMultiplier(),
				"a scope in the muzzle slot must not silence the gun");
		assertEquals(1.0, misfiled.adsSpreadMultiplier(),
				"a scope in the muzzle slot must not tighten the aimed cone either");
	}

	// ---- illegal combinations ---------------------------------------------

	@Test
	void aScopeInTheMuzzleFieldIsRejectedByTheCodec() {
		JsonObject json = new JsonObject();
		json.addProperty("muzzle", Attachments.SCOPE.id().toString());
		DataResult<WeaponAttachments> result = WeaponAttachments.CODEC.parse(JsonOps.INSTANCE, json);
		assertTrue(result.error().isPresent(),
				"a scope in the muzzle slot must be refused, decoded " + result.result());
		String message = result.error().orElseThrow().message();
		assertTrue(message.contains("g2xmc:scope") && message.contains("MUZZLE"),
				"the refusal must name the attachment and the slot, was: " + message);
	}

	@Test
	void anUnknownAttachmentIdIsRejectedByTheCodec() {
		JsonObject json = new JsonObject();
		json.addProperty("optic", "g2xmc:not_a_real_optic");
		DataResult<WeaponAttachments> result = WeaponAttachments.CODEC.parse(JsonOps.INSTANCE, json);
		assertTrue(result.error().isPresent(),
				"an id this build does not know must be refused, decoded " + result.result());
		assertTrue(result.error().orElseThrow().message().contains("g2xmc:not_a_real_optic"),
				"the refusal must name the unknown id, was: " + result.error().orElseThrow().message());
	}

	@Test
	void mountingIntoTheWrongSlotThrows() {
		IllegalArgumentException wrongSlot = assertThrows(IllegalArgumentException.class,
				() -> WeaponAttachments.EMPTY.with(AttachmentSlot.MUZZLE, Attachments.SCOPE.id()));
		assertTrue(wrongSlot.getMessage().contains("fits OPTIC, not MUZZLE"),
				"the guard must say which slot the attachment fits, was: " + wrongSlot.getMessage());

		IllegalArgumentException unknown = assertThrows(IllegalArgumentException.class,
				() -> WeaponAttachments.EMPTY.with(AttachmentSlot.OPTIC, G2xmc.id("not_a_real_optic")));
		assertTrue(unknown.getMessage().contains("unknown attachment"),
				"the guard must say the id is unknown, was: " + unknown.getMessage());
	}

	// ---- the same refusal on the wire --------------------------------------
	//
	// `Codec#validate` does not exist on a StreamCodec, so these tests decode a
	// hand-written buffer instead of round-tripping: they must fail on the wire
	// path alone, not on the persistence codec that the other tests already cover.

	/** The wire format written by hand: two presence flags, then the ids present. */
	private static RegistryFriendlyByteBuf wireBuffer(Optional<Identifier> muzzle, Optional<Identifier> optic) {
		RegistryFriendlyByteBuf buffer = buffer();
		ByteBufCodecs.<ByteBuf, Identifier>optional(Identifier.STREAM_CODEC).encode(buffer, muzzle);
		ByteBufCodecs.<ByteBuf, Identifier>optional(Identifier.STREAM_CODEC).encode(buffer, optic);
		return buffer;
	}

	@Test
	void theStreamCodecRejectsAnUnknownAttachmentIdOnDecode() {
		RegistryFriendlyByteBuf buffer = wireBuffer(Optional.empty(), Optional.of(G2xmc.id("not_a_real_optic")));
		DecoderException rejected = assertThrows(DecoderException.class,
				() -> WeaponAttachments.STREAM_CODEC.decode(buffer),
				"a packet carrying an id this build does not know must be refused, not installed");
		assertTrue(rejected.getMessage().contains("g2xmc:not_a_real_optic"),
				"the refusal must name the unknown id, was: " + rejected.getMessage());
	}

	@Test
	void theStreamCodecRejectsAMisFiledIdOnDecode() {
		RegistryFriendlyByteBuf buffer = wireBuffer(Optional.of(Attachments.SCOPE.id()), Optional.empty());
		DecoderException rejected = assertThrows(DecoderException.class,
				() -> WeaponAttachments.STREAM_CODEC.decode(buffer),
				"a packet carrying a scope in the muzzle slot must be refused, not installed");
		assertTrue(rejected.getMessage().contains("fits OPTIC, not MUZZLE"),
				"the refusal must name the slot mismatch, was: " + rejected.getMessage());
	}

	@Test
	void theStreamCodecRefusesToSendAnIllegalValue() {
		// Defence in depth: this build must not emit what its own decoder rejects,
		// even for a value that only the canonical constructor can produce.
		WeaponAttachments misfiled = new WeaponAttachments(Optional.of(Attachments.SCOPE.id()), Optional.empty());
		IllegalStateException rejected = assertThrows(IllegalStateException.class,
				() -> WeaponAttachments.STREAM_CODEC.encode(buffer(), misfiled),
				"an illegal value must not be serialised onto the wire");
		assertTrue(rejected.getMessage().contains("fits OPTIC, not MUZZLE"),
				"the refusal must name the slot mismatch, was: " + rejected.getMessage());
	}

	@Test
	void theStreamCodecStillAcceptsEmptyOnTheWire() {
		assertEquals(WeaponAttachments.EMPTY,
				WeaponAttachments.STREAM_CODEC.decode(wireBuffer(Optional.empty(), Optional.empty())),
				"no field must stay legal on the wire: the validation must not reject the baseline");
		assertEquals(suppressed(),
				WeaponAttachments.STREAM_CODEC.decode(
						wireBuffer(Optional.of(Attachments.SUPPRESSOR.id()), Optional.empty())),
				"a legal muzzle must stay legal on the wire");
		assertEquals(scoped(),
				WeaponAttachments.STREAM_CODEC.decode(
						wireBuffer(Optional.empty(), Optional.of(Attachments.SCOPE.id()))),
				"a legal optic must stay legal on the wire");
	}

	@Test
	void anAttachmentMayNotWidenOrAmplify() {
		assertThrows(IllegalArgumentException.class,
				() -> new Attachment(G2xmc.id("loudener"), AttachmentSlot.MUZZLE, 1.5, 1.0),
				"a muzzle that makes a gun louder is not allowed");
		assertThrows(IllegalArgumentException.class,
				() -> new Attachment(G2xmc.id("wobbler"), AttachmentSlot.OPTIC, 1.0, 1.2),
				"an optic that widens the aimed cone is not allowed");
		assertThrows(IllegalArgumentException.class,
				() -> new Attachment(G2xmc.id("silent"), AttachmentSlot.MUZZLE, 0.0, 1.0),
				"a zero multiplier would delete the noise event instead of quietening it");
	}

	@Test
	void theCatalogueIdsAreStable() {
		assertEquals("g2xmc:suppressor", Attachments.SUPPRESSOR.id().toString(),
				"the stored id is part of the save format");
		assertEquals("g2xmc:scope", Attachments.SCOPE.id().toString(),
				"the stored id is part of the save format");
		assertNotEquals(Attachments.SUPPRESSOR.slot(), Attachments.SCOPE.slot(),
				"the two first-slice attachments must live in different slots");
	}
}
