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

	@Test void muzzleAndReceiptPacketsKeepIdentityAndActualHit() {
		var buffer = buffer();
		try {
			var axes = new dev.g2xmc.combat.HandheldAim.Axes(new net.minecraft.world.phys.Vec3(1,0,0),
					new net.minecraft.world.phys.Vec3(0,0,1));
			var snapshot = new dev.g2xmc.net.AimPayload(4, 500, 2, 2, java.util.UUID.randomUUID(),
					"revolve", 75, axes, false, new net.minecraft.world.phys.Vec3(45.25,57,-23.5));
			dev.g2xmc.net.AimPayload.CODEC.encode(buffer, snapshot);
			assertEquals(snapshot, dev.g2xmc.net.AimPayload.CODEC.decode(buffer));
			var old = new dev.g2xmc.net.AimPayload(4,500,1,2,java.util.UUID.randomUUID(),
					"light_pistol",100,axes,false,null);
			assertEquals(false, old.newerThan(snapshot));
			assertEquals(true, snapshot.newerThan(old));
			var hit = dev.g2xmc.net.ShotHitPayload.of(true, true, false, new net.minecraft.world.phys.Vec3(30_000_000.125,70,-57));
			dev.g2xmc.net.ShotHitPayload.CODEC.encode(buffer, hit);
			assertEquals(hit, dev.g2xmc.net.ShotHitPayload.CODEC.decode(buffer));
			assertEquals(0, buffer.readableBytes());
		} finally {
			buffer.release();
		}
	}

	@Test void shoulderHasNoReservedWireValue() {
		var buffer = buffer();
		try {
			for (int action : new int[]{dev.g2xmc.net.CombatActionPayload.FIRE, dev.g2xmc.net.CombatActionPayload.SHOULDER}) {
				for (int side : new int[]{-127,0,127}) {
					var payload = new dev.g2xmc.net.CombatActionPayload(action,2,side);
					dev.g2xmc.net.CombatActionPayload.CODEC.encode(buffer, payload);
					assertEquals(payload, dev.g2xmc.net.CombatActionPayload.CODEC.decode(buffer));
				}
				buffer.writeVarInt(action);
				buffer.writeVarInt(2);
				buffer.writeByte(255);
				assertThrows(IllegalArgumentException.class, () -> dev.g2xmc.net.CombatActionPayload.CODEC.decode(buffer));
				assertThrows(IllegalArgumentException.class, () -> new dev.g2xmc.net.CombatActionPayload(action,2,-128));
			}
		} finally {
			buffer.release();
		}
	}
}
