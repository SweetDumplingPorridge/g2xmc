package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.net.CombatSyncPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * The real combat_sync codec, not just the helper it uses.
 *
 * <p>Security review, round 2: {@code PacketBoundsTest} exercised the generic
 * buffer helper, which proves nothing about whether the packet still accepts the
 * layout an older client would send. Encoding with this build and decoding with
 * this build would also prove nothing -- both halves would agree on a wrong
 * format. So the byte sequences below are written out by hand in the pre-change
 * layout (boolean, varint slot, boolean aiming, varint count, then the entries)
 * and fed to the decoder directly.
 */
class CombatSyncCodecTest {
	/** The layout has no registry-bound fields, so an empty registry is enough. */
	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	/**
	 * Writes a packet exactly as the previous build did.
	 *
	 * <p>Deliberately does not call the codec's encoder: the point is to pin the
	 * bytes independently of the implementation under test.
	 */
	private static RegistryFriendlyByteBuf legacyPacket(boolean active, int activeSlot, boolean aiming,
			int[] magazines, int[] capacities, String[] names, boolean[] automatic) {
		RegistryFriendlyByteBuf buffer = buffer();
		buffer.writeBoolean(active);
		buffer.writeVarInt(activeSlot);
		buffer.writeBoolean(aiming);
		buffer.writeVarInt(names.length);   // the length prefix the review asked to keep
		for (int i = 0; i < names.length; i++) {
			buffer.writeVarInt(magazines[i]);
			buffer.writeVarInt(capacities[i]);
			buffer.writeUtf(names[i]);
			buffer.writeBoolean(automatic[i]);
		}
		return buffer;
	}

	@Test
	void decodesAPacketInTheOldLayout() {
		int size = WeaponLoadout.SIZE;
		int[] magazines = new int[size];
		int[] capacities = new int[size];
		String[] names = new String[size];
		boolean[] automatic = new boolean[size];
		for (int i = 0; i < size; i++) {
			magazines[i] = i * 3;
			capacities[i] = 12;
			names[i] = "gun" + i;
			automatic[i] = i % 2 == 0;
		}

		CombatSyncPayload decoded = CombatSyncPayload.CODEC.decode(
				legacyPacket(true, 2, true, magazines, capacities, names, automatic));

		assertTrue(decoded.active(), "the active flag did not survive the old layout");
		assertEquals(2, decoded.activeSlot());
		assertTrue(decoded.aiming());
		assertArrayEquals(magazines, decoded.magazines(), "magazines were misaligned");
		assertArrayEquals(capacities, decoded.capacities(), "capacities were misaligned");
		assertArrayEquals(names, decoded.names(), "names were misaligned");
		assertArrayEquals(automatic, decoded.automatic(), "the automatic flags were misaligned");
		// The resource tail did not exist in the old layout: it must read as absent,
		// not shift or corrupt the fields above.
		assertEquals(0.0F, decoded.stamina(), "an old packet has no stamina value");
		assertEquals(0.0F, decoded.staminaMax(), "an old packet has no stamina cap");
		assertEquals(0.0F, decoded.shield(), "an old packet has no shield value");
	}

	@Test
	void aPacketWrittenByThisBuildIsReadBackIdentically() {
		// The round-trip alone is not proof of compatibility (both halves could be
		// wrong together), which is why the legacy-layout test above exists. It is
		// still worth pinning that the encoder and decoder agree with each other.
		int size = WeaponLoadout.SIZE;
		int[] magazines = new int[size];
		int[] capacities = new int[size];
		String[] names = new String[size];
		boolean[] automatic = new boolean[size];
		for (int i = 0; i < size; i++) {
			magazines[i] = 5 - i;
			capacities[i] = 30;
			names[i] = "w" + i;
			automatic[i] = true;
		}
		CombatSyncPayload original = new CombatSyncPayload(false, -1, false,
				magazines, capacities, names, automatic, 42.5F, 100.0F, 7.5F);

		RegistryFriendlyByteBuf buffer = buffer();
		CombatSyncPayload.CODEC.encode(buffer, original);
		CombatSyncPayload decoded = CombatSyncPayload.CODEC.decode(buffer);

		assertEquals(original.active(), decoded.active());
		assertEquals(original.activeSlot(), decoded.activeSlot());
		assertEquals(original.aiming(), decoded.aiming());
		assertArrayEquals(original.magazines(), decoded.magazines());
		assertArrayEquals(original.capacities(), decoded.capacities());
		assertArrayEquals(original.names(), decoded.names());
		assertArrayEquals(original.automatic(), decoded.automatic());
		assertEquals(original.stamina(), decoded.stamina(), 1e-4F, "stamina did not round-trip");
		assertEquals(original.staminaMax(), decoded.staminaMax(), 1e-4F, "the stamina cap did not round-trip");
		assertEquals(original.shield(), decoded.shield(), 1e-4F, "shield did not round-trip");
	}

	/**
	 * The prefix must still be written: an older client reads it as the count and
	 * would lose every following field if it were absent.
	 */
	@Test
	void theEncoderStillWritesTheCountPrefix() {
		int size = WeaponLoadout.SIZE;
		String[] names = new String[size];
		java.util.Arrays.fill(names, "");
		CombatSyncPayload payload = new CombatSyncPayload(false, 0, false,
				new int[size], new int[size], names, new boolean[size], 0.0F, 0.0F, 0.0F);

		RegistryFriendlyByteBuf buffer = buffer();
		CombatSyncPayload.CODEC.encode(buffer, payload);

		// Skip boolean + varint(slot) + boolean, then read the count.
		buffer.readBoolean();
		buffer.readVarInt();
		buffer.readBoolean();
		assertEquals(size, buffer.readVarInt(),
				"the slot-count prefix must be written so an older client stays aligned");
	}

	/** A count other than the protocol constant must be refused, not allocated. */
	@Test
	void aWrongSlotCountIsRejected() {
		int size = WeaponLoadout.SIZE;
		RegistryFriendlyByteBuf buffer = buffer();
		buffer.writeBoolean(true);
		buffer.writeVarInt(0);
		buffer.writeBoolean(false);
		buffer.writeVarInt(size + 1);   // a peer claiming a different protocol shape

		io.netty.handler.codec.DecoderException e = assertThrows(
				io.netty.handler.codec.DecoderException.class,
				() -> CombatSyncPayload.CODEC.decode(buffer));
		assertTrue(e.getMessage().contains(String.valueOf(size)),
				"the failure should name the expected slot count, got: " + e.getMessage());
	}

	@Test
	void aNegativeSlotCountIsRejected() {
		RegistryFriendlyByteBuf buffer = buffer();
		buffer.writeBoolean(true);
		buffer.writeVarInt(0);
		buffer.writeBoolean(false);
		buffer.writeVarInt(-1);

		assertThrows(io.netty.handler.codec.DecoderException.class,
				() -> CombatSyncPayload.CODEC.decode(buffer));
	}
}
