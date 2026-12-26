package dev.g2xmc.net;

import java.util.Map;
import java.util.WeakHashMap;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.CombatSession;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * Optional S2C companion to {@code combat_sync}: stamina, its current cap, the
 * shield charge and the enabled generator’s coverage. The charge percentage
 * travels with the pool so recovery is visible while the weapon is idle.
 *
 * <p>The enabled flag is what separates "no generator / not in combat" from an
 * enabled but empty shield: both send {@code shield = 0}, and the HUD draws an
 * empty enabled shield as recharging instead of hiding the track.
 */
public record CombatResourcesPayload(float stamina, float staminaMax, float shield, boolean shieldEnabled,
		int arc, int shieldPercent, int painPercent, boolean guarding, int foodHundredths, int saturationHundredths)
		implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CombatResourcesPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("combat_resources_v4"));

	private static final Map<ServerGamePacketListenerImpl, CombatResourcesPayload> LAST_SENT = new WeakHashMap<>();

	public CombatResourcesPayload {
		requireAmount("stamina", stamina);
		requireAmount("staminaMax", staminaMax);
		requireAmount("shield", shield);
		if (arc < 0 || arc > 360 || shieldPercent < 0 || shieldPercent > 100 || painPercent < 0 || painPercent > 100
				|| foodHundredths < 0 || foodHundredths > 2000 || saturationHundredths < 0 || saturationHundredths > 2000) {
			throw new IllegalArgumentException("Invalid resource readout");
		}
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatResourcesPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeFloat(payload.stamina());
				buffer.writeFloat(payload.staminaMax());
				buffer.writeFloat(payload.shield());
				buffer.writeBoolean(payload.shieldEnabled());
				buffer.writeVarInt(payload.arc());
				buffer.writeVarInt(payload.shieldPercent());
				buffer.writeVarInt(payload.painPercent());
				buffer.writeBoolean(payload.guarding());
				buffer.writeVarInt(payload.foodHundredths());
				buffer.writeVarInt(payload.saturationHundredths());
			},
			buffer -> {
				float stamina = buffer.readFloat();
				float staminaMax = buffer.readFloat();
				float shield = buffer.readFloat();
				boolean shieldEnabled = buffer.readBoolean();
				requireFinite("stamina", stamina);
				requireFinite("staminaMax", staminaMax);
				requireFinite("shield", shield);
				return new CombatResourcesPayload(stamina, staminaMax, shield, shieldEnabled,
						PacketBounds.count(buffer, 360, "generator arc"), PacketBounds.count(buffer, 100, "shield percent"),
						PacketBounds.count(buffer, 100, "pain percent"), buffer.readBoolean(),
						PacketBounds.count(buffer, 2000, "food"), PacketBounds.count(buffer, 2000, "saturation"));
			});

	/** Builds the snapshot from the authoritative pools; only meaningful in combat. */
	public static CombatResourcesPayload of(ServerPlayer player) {
		boolean enabled = CombatResources.shieldEnabled(player);
		return new CombatResourcesPayload(
				(float) CombatResources.stamina(player),
				(float) CombatResources.staminaMax(player),
				(float) CombatResources.shield(player),
				enabled, enabled ? Math.clamp(Math.round(CombatResources.shieldArcDegrees(player)), 0, 360) : 0,
				enabled ? Math.clamp(Math.round(100 * CombatResources.shieldFraction(player)), 0, 100) : 0,
				(int) Math.ceil(100 * Math.clamp(CombatResources.painFraction(player), 0, 1)),
				dev.g2xmc.skill.MmjKit.guarding(player),
				Math.clamp(Math.round(100 * CombatSession.food(player)), 0, 2000),
				Math.clamp(Math.round(100 * player.getFoodData().getSaturationLevel()), 0, 2000));
	}

	public static void sendIfChanged(ServerPlayer player, boolean active) {
		if (!active || !ServerPlayNetworking.canSend(player, TYPE)
				|| !CombatState.isActive(player.getUUID())) {
			forget(player);
			return;
		}
		CombatResourcesPayload next = of(player);
		if (!next.equals(LAST_SENT.get(player.connection))) {
			ServerPlayNetworking.send(player, next);
			LAST_SENT.put(player.connection, next);
		}
	}

	public static void forget(ServerPlayer player) {
		LAST_SENT.remove(player.connection);
	}

	private static void requireAmount(String name, float value) {
		if (!Float.isFinite(value) || value < 0.0F) {
			throw new IllegalArgumentException("Invalid combat resource " + name + ": " + value);
		}
	}

	private static void requireFinite(String name, float value) {
		if (!Float.isFinite(value) || value < 0.0F) {
			throw new DecoderException("Invalid combat resource " + name + ": " + value);
		}
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
