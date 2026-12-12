package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.player.Inventory;

/**
 * Server-confirmed combat backpack session (issue #38 S3b).
 *
 * <p>Vanilla's own inventory screen is client-only: {@code containerMenu ==
 * inventoryMenu} is also true when no screen is open, so it cannot prove the
 * backpack is visible. S3b therefore uses an explicit session that the client
 * opens and closes through its own packets; the eat request is only accepted
 * while that session is open and unexpired. S3c binds the real screen to these
 * packets and still owes the real-client proof that open/close are recognised.
 *
 * <p>The session is deliberately small: one per player, combat-only, with a
 * 30 s expiry so a lost close packet cannot leave it open forever. Closing it
 * cancels an active eat.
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
	 * The C2S entry is closed by default: a modified client must not be able to
	 * open a session or start an eat before S3c ships a real screen. Operators can
	 * opt in with {@code -Dg2xmc.combatBackpack=true}; the debug commands bypass
	 * this on purpose and remain the only test entry.
	 */
	public static boolean clientEntryAllowed(ServerPlayer player) {
		return Boolean.getBoolean(CLIENT_PROPERTY)
				&& player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	/** Opens (or refreshes) the session; only in combat and while not downed. */
	public static boolean open(ServerPlayer player) {
		UUID id = player.getUUID();
		if (!CombatState.isActive(id) || Downed.isDowned(player)) {
			return false;
		}
		OPEN.put(id, player.level().getGameTime() + SESSION_TICKS);
		return true;
	}

	/** Closes the session and cancels an active eat. Safe when already closed. */
	public static void close(ServerPlayer player) {
		OPEN.remove(player.getUUID());
		// clear() also drops the recent request ids: a manual exit, a replacement
		// entity or a dimension change must not leave old ids blocking a new session.
		CombatEating.clear(player.getUUID());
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
			OPEN.remove(id);
			CombatEating.cancel(player, CombatEating.Cancel.SESSION_ENDED);
			return false;
		}
		return true;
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
