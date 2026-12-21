package dev.g2xmc.equipment;

import java.util.WeakHashMap;
import java.util.Map;

import dev.g2xmc.G2xmc;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-to-client replication of the admin trial state.
 *
 * <p>There is deliberately no client-to-server payload. The server recomputes
 * the state from operator permissions and sends one boolean only when changed.
 */
public final class VanillaArmorEntryNetwork {


	public static final CustomPacketPayload.Type<Payload> TYPE =
			new CustomPacketPayload.Type<>(G2xmc.id("vanilla_armor_lock_v1"));

	public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC =
			CustomPacketPayload.codec(
					(payload, buffer) -> buffer.writeBoolean(payload.locked()),
					buffer -> new Payload(buffer.readBoolean())
			);

	private VanillaArmorEntryNetwork() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);

		var sent = new WeakHashMap<ServerPlayer, Boolean>();
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				sync(handler.player, sent));

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				sent.remove(handler.player));

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) return;
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				sync(player, sent);
			}
		});
	}

	private static void sync(ServerPlayer player, Map<ServerPlayer, Boolean> sent) {
		if (!ServerPlayNetworking.canSend(player, TYPE)) return;
		boolean locked = VanillaArmorEntryGate.trialForServer(player);
		Boolean previous = sent.put(player, locked);
		if (Boolean.valueOf(locked).equals(previous)) {
			return;
		}
		ServerPlayNetworking.send(player, new Payload(locked));
	}

	public record Payload(boolean locked) implements CustomPacketPayload {
		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
