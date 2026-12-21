package dev.g2xmc.equipment;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Admin trial policy for vanilla inventory armor entries.
 *
 * <p>The logical server never reads the client-synced value. A missing or forged
 * client state can only affect client-side interaction prediction; the server
 * still applies its own operator check.
 */
public final class VanillaArmorEntryGate {
	private static volatile boolean clientLocked;

	private VanillaArmorEntryGate() {
	}

	public static boolean trialForServer(ServerPlayer player) {
		return dev.g2xmc.command.G2Permissions.admin(player.createCommandSourceStack());
	}

	public static boolean shouldBlock(boolean logicalServer, boolean operator, boolean syncedClientLock) {
		if (logicalServer) {
			return operator;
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
