package dev.g2xmc.attachment;

import java.util.WeakHashMap;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.Downed;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Optional presentation hint only. Both incoming intents still pass the full D93 gate. */
public record AttachmentAccess(boolean available) implements CustomPacketPayload {
	public static final Type<AttachmentAccess> TYPE = new Type<>(G2xmc.id("attachment_access_v1"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AttachmentAccess> CODEC =
			CustomPacketPayload.codec((value, buf) -> buf.writeBoolean(value.available()),
					buf -> new AttachmentAccess(buf.readUnsignedByte() == 1));

	/** Shared server-side eligibility for the UI and its development samples. */
	static boolean availableTo(ServerPlayer player) {
		return AttachmentNetwork.clientEntryAllowed(player)
				&& player.isAlive() && !player.isSpectator()
				&& !CombatState.isActive(player.getUUID()) && !Downed.isDowned(player);
	}

	static void init() {
		AttachmentSample.init();
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
		// A new player instance (including respawn) always receives its own first snapshot.
		var sent = new WeakHashMap<ServerPlayer, Boolean>();
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> sent.remove(player));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (var level : server.getAllLevels()) {
				for (var player : level.players()) {
					boolean open = availableTo(player);
					// A periodic positive refresh covers same-level client rebuilds and
					// expires on the client if updates ever stop reaching this connection.
					if (Boolean.valueOf(open).equals(sent.get(player)) && (!open || server.getTickCount() % 40 != 0)) {
						continue;
					}
					if (ServerPlayNetworking.canSend(player, TYPE)) {
						ServerPlayNetworking.send(player, new AttachmentAccess(open));
						sent.put(player, open);
						if (open) AttachmentGunsPayload.send(player);
					}
				}
			}
		});
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
