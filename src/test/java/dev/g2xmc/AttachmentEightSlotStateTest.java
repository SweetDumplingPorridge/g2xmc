package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;

import org.junit.jupiter.api.Test;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import io.netty.buffer.Unpooled;

class AttachmentEightSlotStateTest {
	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	private static WeaponAttachments allEight() {
		return WeaponAttachments.EMPTY
				.with(AttachmentSlot.LASER, Attachments.original(20))
				.with(AttachmentSlot.GRIP, Attachments.original(5))
				.with(AttachmentSlot.KNIFE, Attachments.original(21))
				.with(AttachmentSlot.BUTT, Attachments.original(3))
				.with(AttachmentSlot.MAG, Attachments.original(1))
				.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id())
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id())
				.with(AttachmentSlot.TRIPOD, Attachments.original(67));
	}

	@Test
	void theEightSlotsFollowTheDecodedTableAndKeepLegacyWireCodes() {
		assertEquals(8, AttachmentSlot.values().length);
		String[] sourceNames = new String[8];
		for (int i = 0; i < sourceNames.length; i++) {
			sourceNames[i] = AttachmentSlot.values()[i].sourceName();
		}
		org.junit.jupiter.api.Assertions.assertArrayEquals(
				new String[] { "S01_Laser", "S02_Grip", "S03_Knife", "S04_Butt",
						"S05_Mag", "S06_Scope", "S07_Muzzle", "S08_Tripod" },
				sourceNames);
		assertEquals(0, AttachmentSlot.MUZZLE.code());
		assertEquals(1, AttachmentSlot.OPTIC.code());
		for (int code = 0; code < 8; code++) {
			assertEquals(code, AttachmentSlot.byCode(code).code());
		}
	}

	@Test
	void originalIdsRoundTripWithoutAcceptingNonCanonicalSpellings() {
		Identifier id = Attachments.original(102);
		assertEquals("g2xmc:attach/102", id.toString());
		assertEquals(OptionalInt.of(102), Attachments.originalNumber(id));
		assertFalse(Attachments.originalNumber(Identifier.parse("g2xmc:attach/0102")).isPresent());
		assertFalse(Attachments.originalNumber(Identifier.parse("g2xmc:attach/-1")).isPresent());
		assertThrows(IllegalArgumentException.class, () -> Attachments.original(-1));
	}

	@Test
	void allEightSlotsCoexistAndRemovingOneLeavesSeven() {
		WeaponAttachments value = allEight();
		for (AttachmentSlot slot : AttachmentSlot.values()) {
			assertTrue(value.get(slot).isPresent(), slot.key());
		}
		WeaponAttachments withoutLaser = value.without(AttachmentSlot.LASER);
		assertTrue(withoutLaser.get(AttachmentSlot.LASER).isEmpty());
		for (AttachmentSlot slot : AttachmentSlot.values()) {
			if (slot != AttachmentSlot.LASER) {
				assertEquals(value.get(slot), withoutLaser.get(slot), slot.key());
			}
		}
	}

	@Test
	void allEightSurviveNbtAndJsonRoundTrips() {
		WeaponAttachments value = allEight();
		Tag encoded = WeaponAttachments.CODEC.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
		assertEquals(value, WeaponAttachments.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow());

		var json = WeaponAttachments.CODEC.encodeStart(
				com.mojang.serialization.JsonOps.INSTANCE, value).getOrThrow();
		assertEquals(value, WeaponAttachments.CODEC.parse(
				com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow());
	}

	@Test
	void legacyNbtAndUnknownKeysArePreservedExactly() {
		CompoundTag old = new CompoundTag();
		old.putString("muzzle", Attachments.SUPPRESSOR.id().toString());
		old.putString("optic", Attachments.SCOPE.id().toString());
		old.putInt("future_slot_mask", 7);
		old.putString("future_name", "keep");

		WeaponAttachments decoded = WeaponAttachments.CODEC
				.parse(NbtOps.INSTANCE, old).getOrThrow();
		assertEquals(Attachments.SUPPRESSOR.id(), decoded.muzzle().orElseThrow());
		assertEquals(Attachments.SCOPE.id(), decoded.optic().orElseThrow());

		Tag saved = WeaponAttachments.CODEC.encodeStart(NbtOps.INSTANCE, decoded).getOrThrow();
		assertEquals(old, saved);

		WeaponAttachments changed = decoded.with(AttachmentSlot.LASER, Attachments.original(20));
		CompoundTag changedTag = (CompoundTag) WeaponAttachments.CODEC
				.encodeStart(NbtOps.INSTANCE, changed).getOrThrow();
		assertEquals(7, changedTag.getInt("future_slot_mask").orElseThrow());
		assertEquals("keep", changedTag.getString("future_name").orElseThrow());
	}

	@Test
	void streamRoundTripsEightSlotsAndStillReadsBothLegacyLayouts() {
		WeaponAttachments value = allEight();
		RegistryFriendlyByteBuf buffer = buffer();
		WeaponAttachments.STREAM_CODEC.encode(buffer, value);
		assertEquals(value, WeaponAttachments.STREAM_CODEC.decode(buffer));

		RegistryFriendlyByteBuf oldMuzzle = buffer();
		oldMuzzle.writeBoolean(true);
		Identifier.STREAM_CODEC.encode(oldMuzzle, Attachments.SUPPRESSOR.id());
		oldMuzzle.writeBoolean(false);
		assertEquals(
				WeaponAttachments.EMPTY.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id()),
				WeaponAttachments.STREAM_CODEC.decode(oldMuzzle));

		RegistryFriendlyByteBuf oldOptic = buffer();
		oldOptic.writeBoolean(false);
		oldOptic.writeBoolean(true);
		Identifier.STREAM_CODEC.encode(oldOptic, Attachments.SCOPE.id());
		assertEquals(
				WeaponAttachments.EMPTY.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id()),
				WeaponAttachments.STREAM_CODEC.decode(oldOptic));
	}

	@Test
	void knownWrongSlotAndArbitraryUnknownIdsAreStillRejected() {
		assertThrows(IllegalArgumentException.class,
				() -> WeaponAttachments.EMPTY.with(AttachmentSlot.MUZZLE, Attachments.SCOPE.id()));
		assertThrows(IllegalArgumentException.class,
				() -> WeaponAttachments.EMPTY.with(AttachmentSlot.LASER, G2xmc.id("not_a_real_part")));
	}
}
