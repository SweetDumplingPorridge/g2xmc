package dev.g2xmc.player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import dev.g2xmc.net.MemberSwitchDebugPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

/**
 * Per-connection debug switch that lets an administrator switch characters at
 * any location from the K screen.
 *
 * <p>The switch is cleared when the connection joins or ends, survives death
 * and respawn while the connection stays open, and is not re-checked against
 * the current operator permission after being enabled. Non-administrators can
 * never enable it.
 */
public final class MemberSwitchDebug {
	private static final Set<UUID> ENABLED = new HashSet<>();

	private MemberSwitchDebug() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(
				MemberSwitchDebugPayload.TYPE, MemberSwitchDebugPayload.CODEC);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ENABLED.remove(handler.player.getUUID());
			ServerPlayNetworking.send(handler.player, new MemberSwitchDebugPayload(false));
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				ENABLED.remove(handler.player.getUUID()));
	}

	public static boolean enabled(ServerPlayer player) {
		return player != null && ENABLED.contains(player.getUUID());
	}

	public static boolean set(ServerPlayer player, boolean enabled) {
		if (player == null) {
			return false;
		}
		if (enabled && !player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
			return false;
		}
		if (enabled) {
			ENABLED.add(player.getUUID());
		} else {
			ENABLED.remove(player.getUUID());
		}
		ServerPlayNetworking.send(player, new MemberSwitchDebugPayload(enabled));
		return true;
	}
}
