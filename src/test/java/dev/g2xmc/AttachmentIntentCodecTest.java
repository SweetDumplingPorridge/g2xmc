package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.attachment.AttachmentNetwork.InstallPayload;
import dev.g2xmc.attachment.AttachmentNetwork.RemovePayload;
import dev.g2xmc.attachment.AttachmentNetwork.Reply;
import dev.g2xmc.attachment.AttachmentNetwork.WeaponSource;
import dev.g2xmc.attachment.AttachmentSample;
import dev.g2xmc.attachment.AttachmentSlot;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * The S4-4b-1 wire contract: the install/remove intents carry positions only, the
 * encoding has a fixed size (so there is no count or string for a hostile peer to
 * lie about), out-of-range values are rejected by {@code valid()} rather than
 * clamped, and a truncated packet fails the decode instead of producing a
 * half-read intent.
 *
 * <p>These tests need no world, which is why they live here and not in the
 * GameTest suite: the shape of a packet is a pure function of its bytes. The
 * server-side resolution and the entry gate are covered by
 * {@code attachment.AttachmentNetworkGameTest}.
 */
class AttachmentIntentCodecTest {
	private static final java.util.UUID GUN = new java.util.UUID(17L, 42L);
	private static final Path LANG = Path.of("src/main/resources/assets/g2xmc/lang");
	private static final String NETWORK_GAMETEST = "dev.g2xmc.attachment.AttachmentNetworkGameTest";

	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	/** A hand-written wire buffer: exactly the bytes a hostile client could send. */
	private static RegistryFriendlyByteBuf bytes(int... values) {
		RegistryFriendlyByteBuf buffer = buffer();
		for (int value : values) {
			buffer.writeByte(value);
		}
		return buffer;
	}

	private static JsonObject json(Path path) throws IOException {
		return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
	}

	@Test
	void sampleAllowsOnlyTheTwoExplicitSingleByteSlots() {
		for (int i = 0; i < 256; i++) {
			AttachmentSample sample = AttachmentSample.CODEC.decode(bytes(i));
			assertEquals(i == 0 || i == 1, sample.valid());
			RegistryFriendlyByteBuf out = buffer();
			AttachmentSample.CODEC.encode(out, sample);
			assertEquals(1, out.readableBytes());
			assertEquals(i, out.readUnsignedByte());
		}
		assertThrows(RuntimeException.class, () -> AttachmentSample.CODEC.decode(buffer()));
	}

	@Test
	void sampleMessagesAreLocalized() throws IOException {
		for (String language : List.of("en_us", "zh_cn")) {
			JsonObject lang = json(LANG.resolve(language + ".json"));
			for (String name : List.of("supply", "confirmSupply", "supplyHint", "stocked", "granted", "full")) {
				assertFalse(lang.get("g2xmc.kit." + name).getAsString().isBlank());
			}
		}
	}

	// ---- round trips and a fixed size -------------------------------------

	@Test
	void anInstallIntentRoundTripsThroughItsCodec() {
		for (int[] values : List.of(
				new int[] { WeaponSource.LOADOUT.code(), 0, 9, AttachmentSlot.MUZZLE.code() },
				new int[] { WeaponSource.LOADOUT.code(), 2, 35, AttachmentSlot.OPTIC.code() })) {
			InstallPayload payload = new InstallPayload(values[0], values[1], GUN, values[2], values[3]);
			assertTrue(payload.valid(), "the round-trip fixtures must be legal: " + payload);
			RegistryFriendlyByteBuf buffer = buffer();
			InstallPayload.CODEC.encode(buffer, payload);
			assertEquals(payload, InstallPayload.CODEC.decode(buffer),
					"the install intent must survive the wire: " + payload);
		}
	}

	@Test
	void aRemoveIntentRoundTripsThroughItsCodec() {
		RemovePayload payload = new RemovePayload(WeaponSource.LOADOUT.code(), 2, GUN,
				AttachmentSlot.OPTIC.code());
		assertTrue(payload.valid(), "the round-trip fixture must be legal: " + payload);
		RegistryFriendlyByteBuf buffer = buffer();
		RemovePayload.CODEC.encode(buffer, payload);
		assertEquals(payload, RemovePayload.CODEC.decode(buffer),
				"the remove intent must survive the wire");
	}

	/** Original fixed-size fields plus the 16-byte gun identity. */
	@Test
	void theIntentsHaveAFixedWireSize() {
		RegistryFriendlyByteBuf install = buffer();
		InstallPayload.CODEC.encode(install,
				new InstallPayload(WeaponSource.LOADOUT.code(), 0, GUN, 9, AttachmentSlot.MUZZLE.code()));
		assertEquals(20, install.readableBytes(),
				"the install intent must be exactly 20 bytes, was " + install.readableBytes());

		RegistryFriendlyByteBuf remove = buffer();
		RemovePayload.CODEC.encode(remove,
				new RemovePayload(WeaponSource.LOADOUT.code(), 0, GUN, AttachmentSlot.MUZZLE.code()));
		assertEquals(19, remove.readableBytes(),
				"the remove intent must be exactly 19 bytes, was " + remove.readableBytes());
	}

	// ---- out-of-range values ---------------------------------------------

	@Test
	void anUnknownWeaponSourceIsMalformed() {
		assertFalse(new RemovePayload(0, 0, new java.util.UUID(0, 0), 0).valid());
		assertNull(WeaponSource.byCode(2), "a source this build does not model must not resolve");
		assertNull(WeaponSource.byCode(-1), "a negative source must not resolve");
		assertFalse(new InstallPayload(2, 0, GUN, 9, AttachmentSlot.MUZZLE.code()).valid(),
				"an unknown weapon source must be malformed");
		assertFalse(new RemovePayload(2, 0, GUN, AttachmentSlot.MUZZLE.code()).valid(),
				"an unknown weapon source must be malformed on both channels");
	}

	@Test
	void aSlotOutsideItsSourceIsMalformed() {
		// The two sources have different sizes; each bound must be applied to its own.
		assertFalse(new InstallPayload(WeaponSource.LOADOUT.code(), 3, GUN, 9,
				AttachmentSlot.MUZZLE.code()).valid(), "the melee slot cannot hold guns");
		assertFalse(new InstallPayload(WeaponSource.LOADOUT.code(), 0, GUN, 36,
				AttachmentSlot.MUZZLE.code()).valid(), "the bag has 36 addressable slots");
		assertFalse(new InstallPayload(WeaponSource.LOADOUT.code(), -1, GUN, 9,
				AttachmentSlot.MUZZLE.code()).valid(), "a negative slot must be malformed");
		assertTrue(new InstallPayload(WeaponSource.LOADOUT.code(), 0, GUN, 35,
				AttachmentSlot.MUZZLE.code()).valid(), "the last bag slot must stay legal");
	}

	@Test
	void theGunAndThePartCannotBeTheSameBagSlot() {
		assertFalse(new InstallPayload(1, 5, GUN, 5,
				AttachmentSlot.MUZZLE.code()).valid(),
				"one stack cannot be both the gun and the part");
		assertTrue(new InstallPayload(WeaponSource.LOADOUT.code(), 2, GUN, 2,
				AttachmentSlot.MUZZLE.code()).valid(),
				"a loadout slot number and a bag slot number are different spaces");
	}

	@Test
	void anUnknownAttachmentSlotIsMalformed() {
		assertNull(AttachmentSlot.byCode(8), "a slot code this build does not model must not resolve");
		assertFalse(new InstallPayload(WeaponSource.LOADOUT.code(), 0, GUN, 9, 8).valid(),
				"an unknown attachment slot must be malformed");
		assertFalse(new RemovePayload(WeaponSource.LOADOUT.code(), 0, GUN, 8).valid(),
				"an unknown attachment slot must be malformed on both channels");
	}

	/** Every byte at its maximum: decodes, and is then refused by {@code valid()}. */
	@Test
	void aMaxedOutBufferDecodesIntoAMalformedIntent() {
		InstallPayload install = InstallPayload.CODEC.decode(bytes(255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255));
		assertEquals(new InstallPayload(255, 255, new java.util.UUID(-1L, -1L), 255, 255), install,
				"the decoder must read raw bytes and leave the decision to valid()");
		assertFalse(install.valid(), "an all-255 intent must be malformed");

		RemovePayload remove = RemovePayload.CODEC.decode(bytes(255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255));
		assertFalse(remove.valid(), "an all-255 intent must be malformed on both channels");
	}

	/**
	 * A short packet must fail while it is being read. That is what the vanilla
	 * pipeline turns into a disconnect; the alternative — returning a payload built
	 * from whatever bytes were there — would be an intent nobody sent.
	 */
	@Test
	void aTruncatedIntentFailsTheDecode() {
		assertThrows(RuntimeException.class, () -> InstallPayload.CODEC.decode(bytes(0, 0, 0)),
				"a three-byte install intent must not decode");
		assertThrows(RuntimeException.class, () -> RemovePayload.CODEC.decode(bytes(0, 0)),
				"a two-byte remove intent must not decode");
		assertThrows(RuntimeException.class, () -> InstallPayload.CODEC.decode(buffer()),
				"an empty buffer must not decode");
	}

	// ---- stable codes -----------------------------------------------------

	/**
	 * The numbers are on the wire, so they are part of the protocol: reordering an
	 * enum constant must not silently change what a client is asking for.
	 */
	@Test
	void theWireCodesAreStable() {
		assertEquals(0, WeaponSource.LOADOUT.code(), "loadout wire code");
		assertNull(WeaponSource.byCode(1), "retired inventory wire code");
		assertEquals(8, AttachmentSlot.values().length, "eight decoded slots");
		assertEquals(0, AttachmentSlot.MUZZLE.code(), "muzzle wire code");
		assertEquals(1, AttachmentSlot.OPTIC.code(), "optic wire code");
		assertEquals(WeaponSource.LOADOUT, WeaponSource.byCode(0));
		assertNull(WeaponSource.byCode(255));
		assertEquals(AttachmentSlot.MUZZLE, AttachmentSlot.byCode(0));
		assertEquals(AttachmentSlot.OPTIC, AttachmentSlot.byCode(1));
	}

	// ---- the reply the client can actually see ----------------------------

	/**
	 * Every reply is shown through the overlay, so every reply needs a key in both
	 * shipped languages; a missing one shows the raw key to the player.
	 */
	@Test
	void everyReplyHasBothTranslations() throws IOException {
		for (String language : List.of("en_us", "zh_cn")) {
			JsonObject lang = json(LANG.resolve(language + ".json"));
			for (Reply reply : Reply.values()) {
				String key = "g2xmc.attachment." + reply.name().toLowerCase(Locale.ROOT);
				assertTrue(lang.has(key), language + " is missing " + key);
				assertFalse(lang.get(key).getAsString().isBlank(), language + " left " + key + " blank");
			}
		}
	}

	@Test
	void onlyTheOutcomesWithoutASideEffectAreSilent() {
		for (Reply reply : Reply.values()) {
			boolean silent = reply == Reply.DENIED || reply == Reply.THROTTLED || reply == Reply.MALFORMED;
			assertEquals(!silent, reply.reported(),
					reply + " must be " + (silent ? "silent" : "reported"));
		}
		assertTrue(Reply.INSTALLED.changed() && Reply.REMOVED.changed(),
				"the two successes are the only outcomes that mutated a stack");
	}

	/**
	 * A GameTest class that is not listed in {@code fabric-gametest} compiles and
	 * then never runs, which looks exactly like a passing suite with fewer tests.
	 */
	@Test
	void theNetworkGameTestsAreRegistered() throws IOException {
		JsonObject mod = json(Path.of("src/main/resources/fabric.mod.json"));
		JsonElement entrypoints = mod.getAsJsonObject("entrypoints").get("fabric-gametest");
		assertNotNull(entrypoints, "fabric-gametest entrypoint is missing");
		List<String> registered = entrypoints.getAsJsonArray().asList().stream()
				.map(JsonElement::getAsString)
				.toList();
		assertTrue(registered.contains(NETWORK_GAMETEST),
				"the S4-4b-1 GameTests must be registered or they never run, found " + registered);
	}
}
