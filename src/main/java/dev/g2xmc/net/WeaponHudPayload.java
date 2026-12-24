package dev.g2xmc.net;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.AmmoKind;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.player.Profiles;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;

/** Optional S2C companion to combat_sync: exact weapon visuals and the reserve behind the magazine. */
public record WeaponHudPayload(List<Slot> slots) implements CustomPacketPayload {
	public static final int RESERVE_UNLIMITED = -1;
	/** Client-only sentinel: an older server does not send this payload. */
	public static final int RESERVE_UNKNOWN = -2;
	public static final int RESERVE_NOT_APPLICABLE = -3;

	public static final CustomPacketPayload.Type<WeaponHudPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("weapon_hud_v1"));
	private static final int MAX_ITEM_ID_CHARS = 128;

	// Only accessed on the server thread; scoped to the negotiated connection,
	// not to the saved player. Weak keys also cover abrupt teardown.
	private static final Map<ServerGamePacketListenerImpl, WeaponHudPayload> LAST_SENT = new WeakHashMap<>();

	public record Slot(int reserve, Identifier visual) {
		public Slot {
			if (reserve < 0 && reserve != RESERVE_UNLIMITED && reserve != RESERVE_NOT_APPLICABLE) {
				throw new IllegalArgumentException("Invalid weapon HUD reserve: " + reserve);
			}
			if (visual != null && visual.toString().length() > MAX_ITEM_ID_CHARS) {
				throw new IllegalArgumentException("Weapon HUD item identifier is too long");
			}
		}
	}

	public WeaponHudPayload {
		slots = List.copyOf(slots);
		if (slots.size() != WeaponLoadout.SIZE) {
			throw new IllegalArgumentException("Expected exactly " + WeaponLoadout.SIZE + " weapon HUD slots");
		}
	}

	// Four slots, no remotely supplied collection length, and a bounded item id.
	public static final StreamCodec<RegistryFriendlyByteBuf, WeaponHudPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				for (Slot slot : payload.slots()) {
					buffer.writeVarInt(slot.reserve());
					buffer.writeUtf(slot.visual() == null ? "" : slot.visual().toString(), MAX_ITEM_ID_CHARS);
				}
			},
			buffer -> {
				List<Slot> slots = new ArrayList<>(WeaponLoadout.SIZE);
				for (int i = 0; i < WeaponLoadout.SIZE; i++) {
					int reserve = buffer.readVarInt();
					if (reserve < 0 && reserve != RESERVE_UNLIMITED && reserve != RESERVE_NOT_APPLICABLE) {
						throw new DecoderException("Invalid weapon HUD reserve: " + reserve);
					}
					String raw = buffer.readUtf(MAX_ITEM_ID_CHARS);
					Identifier visual = raw.isEmpty() ? null : Identifier.tryParse(raw);
					if (!raw.isEmpty() && visual == null) {
						throw new DecoderException("Invalid weapon HUD item identifier");
					}
					slots.add(new Slot(reserve, visual));
				}
				return new WeaponHudPayload(slots);
			});

	/** Reads the stored reserve, not the maximum capacity or the current magazine. */
	public static WeaponHudPayload of(WeaponLoadout loadout) {
		List<Slot> slots = new ArrayList<>(WeaponLoadout.SIZE);
		for (int i = 0; i < WeaponLoadout.SIZE; i++) {
			ItemStack melee = loadout.melee();
			int reserve = RESERVE_NOT_APPLICABLE;
			Identifier visual = null;
			if (i == WeaponLoadout.MELEE) {
				if (!melee.isEmpty()) {
					visual = BuiltInRegistries.ITEM.getKey(melee.getItem());
				}
			} else {
				GunState gun = loadout.get(i);
				if (!gun.isEmpty()) {
					var ammo = gun.reserve();
					reserve = ammo.active() == AmmoKind.DEF
							&& WeaponReserve.unlimited(gun.definition(), i)
							? RESERVE_UNLIMITED : ammo.count(ammo.active());
					visual = G2xmc.id(gun.model());
				}
			}
			// A long identifier from another mod must not prevent reporting ammo.
			if (visual != null && visual.toString().length() > MAX_ITEM_ID_CHARS) {
				visual = null;
			}
			slots.add(new Slot(reserve, visual));
		}
		return new WeaponHudPayload(slots);
	}

	/** Called after the normal combat packet; never sends another legacy packet. */
	public static void sendIfChanged(ServerPlayer player, boolean active) {
		if (!active || !ServerPlayNetworking.canSend(player, TYPE)) {
			forget(player);
			return;
		}
		WeaponHudPayload next = of(Profiles.get(player).loadout);
		if (!next.equals(LAST_SENT.get(player.connection))) {
			ServerPlayNetworking.send(player, next);
			LAST_SENT.put(player.connection, next);
		}
	}

	public static void forget(ServerPlayer player) {
		LAST_SENT.remove(player.connection);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
