package dev.g2xmc.net;

import java.util.Map;
import java.util.WeakHashMap;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.combat.CombatState;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * Optional S2C companion to {@code combat_sync}: the server's stamina, its current
 * cap (hunger-scaled in combat) and the shield.
 *
 * <p>Kept in its own packet id instead of appended to {@code combat_sync} so the
 * older packet layout is untouched in both directions. A client that never receives
 * this payload shows the bars as unknown ("—"), which is also what an older server
 * means by not sending it: absent is distinguishable from a real zero shield.
 */
public record CombatResourcesPayload(float stamina, float staminaMax, float shield)
		implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CombatResourcesPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("combat_resources_v1"));

	// Only accessed on the server thread; keyed by connection, not save data.
	private static final Map<ServerGamePacketListenerImpl, CombatResourcesPayload> LAST_SENT = new WeakHashMap<>();

	public CombatResourcesPayload {
		requireAmount("stamina", stamina);
		requireAmount("staminaMax", staminaMax);
		requireAmount("shield", shield);
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatResourcesPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeFloat(payload.stamina());
				buffer.writeFloat(payload.staminaMax());
				buffer.writeFloat(payload.shield());
			},
			buffer -> {
				float stamina = buffer.readFloat();
				float staminaMax = buffer.readFloat();
				float shield = buffer.readFloat();
				// A hostile server must not put NaN/Infinity into the HUD arithmetic.
				requireFinite("stamina", stamina);
				requireFinite("staminaMax", staminaMax);
				requireFinite("shield", shield);
				return new CombatResourcesPayload(stamina, staminaMax, shield);
			});

	/** Builds the snapshot from the authoritative pools; only meaningful in combat. */
	public static CombatResourcesPayload of(ServerPlayer player) {
		return new CombatResourcesPayload(
				(float) CombatResources.stamina(player),
				(float) CombatResources.staminaMax(player),
				(float) CombatResources.shield(player));
	}

	/**
	 * Sends the snapshot when it changed.
	 *
	 * <p>Inactive combat sends nothing and drops the cached value; the client hides
	 * the bars, and the next entry is a fresh snapshot.
	 */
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
