package dev.g2xmc.combat;

import java.util.UUID;

import dev.g2xmc.net.CombatSyncPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * The single place a combat session ends.
 *
 * <p>Before this class there were three exit paths — the manual toggle in
 * {@link WeaponSlots}, the disconnect/respawn hooks in {@code G2Events}, and the
 * server-stop sweep in {@code ServerState} — each clearing a different subset.
 * The tables drifted apart (disconnect left the aim/swap/recoil/melee records
 * behind) and, worse, one of the effects lives on the <em>entity</em>, not in a
 * static table: the pain stagger writes a movement modifier, and the only code
 * that removed it was the per-tick pass that runs for combat-active players. A
 * player who left combat with a full pain bar kept the −60% speed forever.
 *
 * <p>So the exit is one method with an explicit reason. The reasons keep their
 * genuinely different semantics:
 * <ul>
 *   <li>{@link Reason#MANUAL} — refused while downed (D83): the player must be
 *       revived or reach the 10 s timeout; no state is modified on refusal.
 *       A non-downed manual exit is the ordinary toggle.</li>
 *   <li>{@link Reason#DISCONNECT} — drop the session without killing anyone; keep a
 *       running exit window, and do not re-send a snapshot to a client that is gone;</li>
 *   <li>{@link Reason#RESPAWN} — a real death: drop the session, clear the exit window
 *       and the food timers so the next life starts clean, and do not re-send;</li>
 *   <li>{@link Reason#REPLACED} — an alive=true replacement (dimension change): drop
 *       the session, keep a running window and the timers, and resend the snapshot.</li>
 * </ul>
 * <p>{@code SERVER_STOP} is handled by {@code ServerState} (only static tables matter).
 *
 * <p>Session-scoped state (pools, swap, aim, recoil, melee cooldown) is always
 * dropped. Save data is never touched, and skill cooldowns are deliberately not
 * cleared: they survive a relog by design (D34).
 */
public final class CombatLifecycle {
	/** Why a session is ending; the reason decides the downed/resync handling. */
	public enum Reason {
		/** The player pressed the combat toggle. */
		MANUAL,
		/** The connection ended. */
		DISCONNECT,
		/** The player respawned after a real death. Clears the exit window and food timers. */
		RESPAWN,
		/**
		 * The player was replaced by an {@code alive=true} respawn (dimension change,
		 * all data kept). Not a death: a running exit window and food timers survive.
		 */
		REPLACED
	}

	private CombatLifecycle() {
	}

	/**
	 * Ends the player's combat session and removes every effect it put on the
	 * entity or into a session table.
	 *
	 * @return {@code true} when the player actually was in combat mode
	 */
	public static boolean exit(ServerPlayer player, Reason reason) {
		// Owner ruling (D83): a downed player cannot end the session manually.
		// Refuse before any state modification; disconnect/respawn/replacement
		// take their own cleanup paths and must still work.
		if (reason == Reason.MANUAL && Downed.isDowned(player)) {
			return false;
		}
		UUID id = player.getUUID();
		boolean wasActive = CombatState.isActive(id);
		CombatState.set(id, false);
		// S3: eating from the backpack is a combat-mode action; leaving the mode,
		// dying or disconnecting closes the session and cancels the eat.
		CombatBackpack.close(player, reason != Reason.DISCONNECT);

		// Session state: hunger snapshot, pools (which also removes the stagger
		// modifier from the entity), plate capacity, and the handling records.
		// CombatSession.exit runs first: it records the leave time, which the plate
		// clear reads to decide whether a quick re-entry may refill (SEC-02).
		// Only a manual leave arms the re-entry cooldown; a disconnect, a real death
		// and an alive=true replacement each handle the running exit window differently
		// (see CombatSession.exit).
		CombatSession.exit(player, reason);
		CombatResources.exit(player, reason == Reason.MANUAL);
		G2Armor.clearForExit(player);
		FireRateGate.clear(id);
		WeaponSwap.clear(id);
		AimState.clear(id);
		Recoil.clear(id);
		QuickMelee.clear(id);

		if (Downed.isDowned(player)) {
			// Only non-manual reasons reach here (manual was refused above):
			// disconnect/respawn/replacement clear the state without a kill.
			Downed.clear(id);
			Downed.unrestrict(player);
		} else if (wasActive) {
			// Defensive: only a session that existed can have left an entity modifier
			// behind. Doing this unconditionally would also clear invulnerability that
			// came from somewhere else (a dev command, another mod).
			Downed.unrestrict(player);
		}

		if (wasActive && reason != Reason.DISCONNECT) {
			// A disconnected client cannot receive anything; the next join sends its
			// own snapshot from G2Events.
			CombatSyncPayload.send(player);
		}
		return wasActive;
	}
}
