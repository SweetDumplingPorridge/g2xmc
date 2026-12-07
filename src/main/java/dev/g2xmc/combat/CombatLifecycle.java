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
 *   <li>{@link Reason#MANUAL} — leaving combat while downed is a death (the
 *       downed state only exists inside combat mode, plan v5 §1);</li>
 *   <li>{@link Reason#DISCONNECT} / {@link Reason#RESPAWN} — drop the session
 *       without killing anyone, and do not re-send a snapshot to a client that
 *       is gone;</li>
 *   <li>{@link Reason#SERVER_STOP} — the entity is about to be discarded, so only
 *       the static tables matter (handled by {@code ServerState}).</li>
 * </ul>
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
		/** The player respawned after a real death. */
		RESPAWN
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
		UUID id = player.getUUID();
		boolean wasActive = CombatState.isActive(id);
		CombatState.set(id, false);

		// Session state: hunger snapshot, pools (which also removes the stagger
		// modifier from the entity), plate capacity, and the handling records.
		// CombatSession.exit runs first: it records the leave time, which the plate
		// clear reads to decide whether a quick re-entry may refill (SEC-02).
		// Only a manual leave arms the re-entry cooldown; a disconnect or respawn
		// starts full (review of SEC-02, see the lifecycle table in CombatResources).
		CombatSession.exit(player, reason == Reason.MANUAL);
		CombatResources.exit(player, reason == Reason.MANUAL);
		G2Armor.clearForExit(player);
		FireRateGate.clear(id);
		WeaponSwap.clear(id);
		AimState.clear(id);
		Recoil.clear(id);
		QuickMelee.clear(id);
		// Drop the throttle record too: the next entry must not be compared against
		// the numbers this session ended with.
		BarSync.clear(id);

		if (Downed.isDowned(player)) {
			if (reason == Reason.MANUAL) {
				Downed.kill(player);
			} else {
				// A disconnect/respawn is not a death: drop the state, not the player.
				Downed.clear(id);
				Downed.unrestrict(player);
			}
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
			// B7 HUD: leaving combat zeroes the bars, and the client must see that
			// immediately rather than after the next throttled push.
			BarSync.force(player, player.level().getGameTime());
		}
		return wasActive;
	}
}
