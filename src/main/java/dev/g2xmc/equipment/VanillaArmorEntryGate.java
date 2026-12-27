package dev.g2xmc.equipment;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Shared vanilla inventory armor entry policy.
 *
 * <p>Every living non-spectator player manages armor through the 12-slot
 * equipment menu, so the four vanilla inventory armor entries are read-only and
 * direct right-click equipping is refused. This prevents wearing a second copy
 * of one armor piece alongside the shared menu slots.
 *
 * <p>The logical server never reads the client-synced value. A missing or
 * forged client state can only affect client-side interaction prediction; the
 * server still applies its own lock check.
 */
public final class VanillaArmorEntryGate {
	private static volatile boolean clientLocked;

	private VanillaArmorEntryGate() {
	}

	public static boolean trialForServer(ServerPlayer player) {
		return player != null && player.isAlive() && !player.isSpectator();
	}

	public static boolean shouldBlock(boolean logicalServer, boolean lockedForPlayer, boolean syncedClientLock) {
		if (logicalServer) {
			return lockedForPlayer;
		}
		return syncedClientLock;
	}

	public static boolean blocks(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			return shouldBlock(true, trialForServer(serverPlayer), false);
		}
		return shouldBlock(false, false, clientLocked);
	}

	public static void applyClientLock(boolean locked) {
		clientLocked = locked;
	}

	public static boolean clientLocked() {
		return clientLocked;
	}

	public static void resetClient() {
		clientLocked = false;
	}
}
