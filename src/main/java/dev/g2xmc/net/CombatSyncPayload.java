package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.AimState;
import dev.g2xmc.combat.CombatResources;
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
 * sights are up, the four weapon slots (occupancy, current magazine, capacity,
 * display name and held-fire flag), and the three combat resource bars.
 *
 * <p>The client never writes this back. Round counts come from the same item
 * stacks the server fires from, which keeps the HUD honest even when a shot was
 * refused by the fire-rate or swap gate. The resource values are sent only while
 * combat mode is active; outside it the tail is zero and the HUD hides the bars.
 *
 * <p>The resource tail is appended after the existing fields, and a decoder that
 * finds no tail (a packet written by the previous build) reads zeros. That keeps
 * the earlier wire layout readable instead of changing it.
 */
public record CombatSyncPayload(boolean active, int activeSlot, boolean aiming, int[] magazines, int[] capacities,
		String[] names, boolean[] automatic, float stamina, float staminaMax, float shield)
		implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CombatSyncPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("combat_sync"));

	/**
	 * Upper bound for a weapon display name on the wire.
	 *
	 * <p>Vanilla's own item-name limit is generous; 128 is far above any real gun
	 * name and far below anything that would matter for memory, so a hostile
	 * payload cannot use the name field to make the client allocate megabytes
	 * (security audit SEC-04).
	 */
	private static final int MAX_NAME_CHARS = 128;

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatSyncPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeBoolean(payload.active());
				buffer.writeVarInt(payload.activeSlot());
				buffer.writeBoolean(payload.aiming());
				// The length prefix stays: dropping it would change the layout of an
				// existing packet id, and a client built before this change would then
				// misread every subsequent field (review of SEC-04). It is written from
				// the fixed protocol constant, and the decoder requires that value.
				buffer.writeVarInt(WeaponLoadout.SIZE);
				for (int i = 0; i < payload.names().length; i++) {
					buffer.writeVarInt(payload.magazines()[i]);
					buffer.writeVarInt(payload.capacities()[i]);
					buffer.writeUtf(payload.names()[i], MAX_NAME_CHARS);
					buffer.writeBoolean(payload.automatic()[i]);
				}
				buffer.writeFloat(payload.stamina());
				buffer.writeFloat(payload.staminaMax());
				buffer.writeFloat(payload.shield());
			},
			buffer -> {
				boolean active = buffer.readBoolean();
				int activeSlot = buffer.readVarInt();
				boolean aiming = buffer.readBoolean();
				// SEC-04, keeping the wire format: the length prefix is still there, but
				// it must equal the protocol constant. Trusting it let a hostile server
				// send a negative or huge size and make the client allocate an arbitrary
				// array; rejecting anything else keeps the layout unchanged (an older
				// client still parses a packet from this build).
				int size = WeaponLoadout.SIZE;
				int declared = buffer.readVarInt();
				if (declared != size) {
					throw new io.netty.handler.codec.DecoderException(
							"g2xmc: combat_sync declared " + declared + " weapon slots, expected " + size);
				}
				int[] magazines = new int[size];
				int[] capacities = new int[size];
				String[] names = new String[size];
				boolean[] automatic = new boolean[size];
				for (int i = 0; i < size; i++) {
					magazines[i] = buffer.readVarInt();
					capacities[i] = buffer.readVarInt();
					names[i] = buffer.readUtf(MAX_NAME_CHARS);
					automatic[i] = buffer.readBoolean();
				}
				// The resource tail is additive: a packet from the previous build has
				// none, and reading zeros keeps that layout decodable.
				float stamina = 0.0F;
				float staminaMax = 0.0F;
				float shield = 0.0F;
				if (buffer.isReadable(Float.BYTES * 3)) {
					stamina = buffer.readFloat();
					staminaMax = buffer.readFloat();
					shield = buffer.readFloat();
				}
				return new CombatSyncPayload(active, activeSlot, aiming, magazines, capacities, names, automatic,
						stamina, staminaMax, shield);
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
		boolean active = CombatState.isActive(player.getUUID());
		// Reading the pools outside combat would create a default pool for a player
		// who is not using them; the HUD hides the bars there anyway.
		float stamina = 0.0F;
		float staminaMax = 0.0F;
		float shield = 0.0F;
		if (active) {
			stamina = (float) CombatResources.stamina(player);
			staminaMax = (float) CombatResources.staminaMax(player);
			shield = (float) CombatResources.shield(player);
		}
		return new CombatSyncPayload(active, activeSlot, aiming,
				magazines, capacities, names, automatic, stamina, staminaMax, shield);
	}

	/**
	 * Sends the snapshot.
	 *
	 * <p>No test hook here on purpose. An earlier version notified a static
	 * observer before this call, which proved only that a payload had been built:
	 * deleting the line below still left the assertion green (review of a822c81).
	 * Tests now read the packet the connection's channel actually writes, via
	 * {@code gametest.MockConnection}.
	 */
	public static void send(ServerPlayer player) {
		CombatSyncPayload payload = of(player);
		ServerPlayNetworking.send(player, payload);
		WeaponHudPayload.sendIfChanged(player, payload.active());
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
