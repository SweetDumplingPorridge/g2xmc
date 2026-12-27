package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.g2xmc.net.WeaponHudPayload;
import dev.g2xmc.net.WeaponHudPayload.Slot;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;

class WeaponHudCodecTest {
	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	@Test
	void roundTripsFixedSlotsWithFiniteUnlimitedAndAbsentAmmo() {
		var fixture = new WeaponHudPayload(List.of(
				new Slot(24, G2xmc.id("ar")),
				new Slot(0, G2xmc.id("rf")),
				new Slot(WeaponHudPayload.RESERVE_UNLIMITED, G2xmc.id("light_pistol")),
				new Slot(WeaponHudPayload.RESERVE_NOT_APPLICABLE, Identifier.tryParse("minecraft:iron_sword"))), 2.75f, 36f, 55, 8, 73, 4);
		var buffer = buffer();
		try {
			WeaponHudPayload.CODEC.encode(buffer, fixture);
			assertEquals(fixture, WeaponHudPayload.CODEC.decode(buffer));
			assertEquals(0, buffer.readableBytes());
		} finally {
			buffer.release();
		}
	}

	@Test
	void unknownIsNeverANetworkValue() {
		var buffer = buffer();
		try {
			buffer.writeVarInt(WeaponHudPayload.RESERVE_UNKNOWN);
			assertThrows(DecoderException.class, () -> WeaponHudPayload.CODEC.decode(buffer));
		} finally {
			buffer.release();
		}
	}

	@Test
	void itemIdIsBoundedBeforeDecodingTheString() {
		var buffer = buffer();
		try {
			buffer.writeVarInt(0);
			buffer.writeVarInt(Integer.MAX_VALUE);
			assertThrows(DecoderException.class, () -> WeaponHudPayload.CODEC.decode(buffer));
		} finally {
			buffer.release();
		}
	}
}
