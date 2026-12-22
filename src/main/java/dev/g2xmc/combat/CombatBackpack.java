package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.player.Inventory;

/**
 * Opens the server-owned combat backpack. The legacy TTL map is reserved for
 * debug commands and GameTests: it never authorizes the real screen or its packet.
 */
public final class CombatBackpack {
	/** Slots 0..35 (hotbar + main inventory); armour/offhand are not food slots. */
	public static final int MAX_SLOT = Inventory.INVENTORY_SIZE - 1;

	/** How long an open session survives without a close packet (30 s). */
	public static final int SESSION_TICKS = 600;

	/** Opt-in for the C2S entry; off by default until S3c has a real screen. */
	public static final String CLIENT_PROPERTY = "g2xmc.combatBackpack";

	/** Expiry game time per player. */
	private static final Map<UUID, Long> OPEN = new HashMap<>();

	private CombatBackpack() {
	}

	/**
	 * The menu remains a debug-only pilot until slot-mutation coverage and live
	 * screen cases have passed. Operators can
	 * opt in with {@code -Dg2xmc.combatBackpack=true}; the debug commands bypass
	 * this on purpose and remain the only test entry.
	 */
	public static boolean clientEntryAllowed(ServerPlayer player) {
		return Boolean.getBoolean(CLIENT_PROPERTY)
				&& player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	static boolean openMenu(ServerPlayer player) {
		if (dev.g2xmc.skill.YukKit.restricted(player) || !clientEntryAllowed(player) || !ActionGate.canAct(player)
				|| !CombatState.isActive(player.getUUID())) {
			return false;
		}
		if (player.containerMenu instanceof CombatBackpackMenu menu) {
			return menu.stillValid(player);
		}
		if (player.containerMenu != player.inventoryMenu) {
			return false;
		}
		// Opening I must preserve T/Y, including the source slot write counter.
		endDebugSession(player);
		return CombatBackpackMenu.openFor(player);
	}

	/** Opens (or refreshes) the session; only in combat and while not downed. */
	public static boolean open(ServerPlayer player) {
		UUID id = player.getUUID();
		if (dev.g2xmc.skill.YukKit.restricted(player) || !CombatState.isActive(id) || !ActionGate.canAct(player)
				|| player.containerMenu instanceof CombatBackpackMenu) {
			return false;
		}
		OPEN.put(id, player.level().getGameTime()
				+ ServerConfig.current().combat().backpack().sessionTicks());
		return true;
	}

	/** Closes the session and cancels an active eat. Safe when already closed. */
	public static void close(ServerPlayer player) {
		close(player, true);
	}

	public static void close(ServerPlayer player, boolean notifyClient) {
		OPEN.remove(player.getUUID());
		// Send the cancelled progress first, then drop the recent request ids.
		CombatEating.cancel(player, CombatEating.Cancel.SESSION_ENDED);
		CombatEating.clear(player.getUUID());
		if (notifyClient && player.containerMenu instanceof CombatBackpackMenu) {
			player.closeContainer();
		}
	}

	/**
	 * True while the session is open and unexpired. An expired session is dropped
	 * and an active eat is cancelled here, so every caller sees the same boundary.
	 */
	public static boolean isOpen(ServerPlayer player) {
		UUID id = player.getUUID();
		Long expiry = OPEN.get(id);
		if (expiry == null) {
			return false;
		}
		if (player.level().getGameTime() >= expiry) {
			endDebugSession(player);
			return false;
		}
		return true;
	}

	private static void endDebugSession(ServerPlayer player) {
		if (OPEN.remove(player.getUUID()) != null) CombatEating.debugBackpackEnded(player);
	}

	/** Advances expiry once per server tick; cheap when no session exists. */
	public static void tick(ServerPlayer player) {
		isOpen(player);
	}

	/** Remaining session ticks, or 0 when closed. */
	public static int remainingTicks(ServerPlayer player) {
		Long expiry = OPEN.get(player.getUUID());
		if (expiry == null) {
			return 0;
		}
		return (int) Math.max(0, expiry - player.level().getGameTime());
	}

	public static int clear(UUID player) {
		return OPEN.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = OPEN.size();
		OPEN.clear();
		return dropped;
	}
}
