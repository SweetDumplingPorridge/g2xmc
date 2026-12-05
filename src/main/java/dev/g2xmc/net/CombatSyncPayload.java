package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.AimState;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.GunItem;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponSwap;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Server -> client mirror of combat mode: the flag, the active slot, whether the
 * sights are up, and the four weapon slots (occupancy, current magazine,
 * capacity, display name and held-fire flag).
 *
 * <p>The client never writes this back. Round counts come from the same item
 * stacks the server fires from, which keeps the HUD honest even when a shot was
 * refused by the fire-rate or swap gate.
 */
public record CombatSyncPayload(boolean active, int activeSlot, boolean aiming, int[] magazines, int[] capacities,
		String[] names, boolean[] automatic) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CombatSyncPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("combat_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatSyncPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeBoolean(payload.active());
				buffer.writeVarInt(payload.activeSlot());
				buffer.writeBoolean(payload.aiming());
				buffer.writeVarInt(payload.names().length);
				for (int i = 0; i < payload.names().length; i++) {
					buffer.writeVarInt(payload.magazines()[i]);
					buffer.writeVarInt(payload.capacities()[i]);
					buffer.writeUtf(payload.names()[i]);
					buffer.writeBoolean(payload.automatic()[i]);
				}
			},
			buffer -> {
				boolean active = buffer.readBoolean();
				int activeSlot = buffer.readVarInt();
				boolean aiming = buffer.readBoolean();
				int size = buffer.readVarInt();
				int[] magazines = new int[size];
				int[] capacities = new int[size];
				String[] names = new String[size];
				boolean[] automatic = new boolean[size];
				for (int i = 0; i < size; i++) {
					magazines[i] = buffer.readVarInt();
					capacities[i] = buffer.readVarInt();
					names[i] = buffer.readUtf();
					automatic[i] = buffer.readBoolean();
				}
				return new CombatSyncPayload(active, activeSlot, aiming, magazines, capacities, names, automatic);
			});

	/** Builds the payload from the authoritative server state. */
	public static CombatSyncPayload of(ServerPlayer player) {
		WeaponLoadout loadout = Profiles.get(player).loadout;
		int size = WeaponLoadout.SIZE;
		int[] magazines = new int[size];
		int[] capacities = new int[size];
		String[] names = new String[size];
		boolean[] automatic = new boolean[size];
		for (int i = 0; i < size; i++) {
			ItemStack stack = loadout.get(i);
			names[i] = stack.isEmpty() ? "" : stack.getHoverName().getString();
			if (stack.getItem() instanceof GunItem gun) {
				magazines[i] = stack.getOrDefault(G2Components.MAGAZINE, 0);
				capacities[i] = gun.magazine();
				automatic[i] = gun.definition().mc().automatic();
			}
		}
		int activeSlot = WeaponSwap.activeSlot(player);
		boolean aiming = activeSlot >= 0 && AimState.isAiming(player, activeSlot);
		return new CombatSyncPayload(CombatState.isActive(player.getUUID()), activeSlot, aiming,
				magazines, capacities, names, automatic);
	}

	public static void send(ServerPlayer player) {
		ServerPlayNetworking.send(player, of(player));
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
