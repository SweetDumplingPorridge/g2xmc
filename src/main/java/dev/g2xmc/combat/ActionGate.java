package dev.g2xmc.combat;

import dev.g2xmc.skill.KitRuntime;
import net.minecraft.server.level.ServerPlayer;

/**
 * One place that answers "may this player take this action right now?", so every
 * server entry point applies the same rule to the same verb.
 *
 * <p>Why this exists (issue #25, corrected after review): the first version
 * refused <em>every</em> action for a downed player, which removed something the
 * design keeps on purpose — PLAN §8.1 says a downed player "cannot ADS, may fire
 * the secondary weapon". That is a last-stand mechanic, not a hole, and
 * {@link WeaponSlots#fire} already enforced it. A blanket gate at the entry
 * overwrote that rule, so this now decides per action.
 *
 * <h2>The rules</h2>
 *
 * <table>
 *   <caption>Who may do what</caption>
 *   <tr><th>State</th><th>fire (secondary)</th><th>fire (main)</th><th>reload</th>
 *       <th>aim</th><th>select / cycle to the sidearm</th><th>select / cycle to a main</th>
 *       <th>melee / skill / dodge</th><th>equip / inventory</th></tr>
 *   <tr><td>alive, normal</td><td>yes</td><td>yes</td><td>yes</td><td>yes</td>
 *       <td>yes</td><td>yes</td><td>yes</td><td>yes</td></tr>
 *   <tr><td>alive but downed</td><td><b>yes</b></td><td>no</td><td>yes</td>
 *       <td>no (cannot ADS)</td><td><b>yes</b></td><td>no</td>
 *       <td>no</td><td>yes</td></tr>
 *   <tr><td>dead</td><td>no</td><td>no</td><td>no</td><td>no</td><td>no</td><td>no</td>
 *       <td>no</td><td>no</td></tr>
 *   <tr><td>spectator</td><td>no</td><td>no</td><td>no</td><td>no</td><td>no</td><td>no</td>
 *       <td>no</td><td>no</td></tr>
 * </table>
 *
 * <p>Slot <em>selection</em> while downed is the half this class missed first
 * time. Allowing the sidearm to fire is useless if the player cannot switch to
 * it: with a main weapon in hand, the only way to reach the sidearm is select or
 * cycle, so refusing both turned the last stand into a gun you could never
 * reach. Switching to a <b>main</b> slot while downed stays refused.
 *
 * <p>Two deliberate exclusions, because the review warned against over-reading
 * this:
 *
 * <ul>
 *   <li>Equipment and inventory management are <b>not</b> combat actions and are
 *       not gated here. Being downed does not take your inventory away.</li>
 *   <li>Nothing here is anti-cheat. It stops a packet from doing something the
 *       player's own state forbids; it does not try to detect a modified client
 *       beyond that.</li>
 * </ul>
 *
 * <p>The main/secondary distinction is not duplicated here: {@code
 * WeaponSlots#fire} owns it, because that is where the slot is known. This class
 * only says "a downed player may still fire", and lets that method apply its own
 * main-weapon refusal.
 */
public final class ActionGate {
	private ActionGate() {
	}

	/** Alive, not downed, not a spectator: the normal case. */
	public static boolean canAct(ServerPlayer player) {
		return alive(player) && !Downed.isDowned(player) && !TacticalVault.busy(player)
				&& !actionsLocked(player);
	}

	/**
	 * Whether the player may fire.
	 *
	 * <p>A downed player survives this check on purpose; {@code WeaponSlots#fire}
	 * then refuses a main weapon and allows the sidearm (PLAN §8.1).
	 */
	public static boolean canFire(ServerPlayer player) {
		// Firing needs to be alive; the downed flag is deliberately not consulted.
		return alive(player) && !TacticalVault.busy(player) && !actionsLocked(player);
	}

	/**
	 * Whether the player may raise the sights. ADS is explicitly denied while
	 * downed, which is the one part of firing the design does forbid.
	 */
	public static boolean canAim(ServerPlayer player) {
		return canAct(player);
	}

	/** Reloading: allowed while downed, since the sidearm needs it to be useful. */
	public static boolean canReload(ServerPlayer player) {
		return alive(player) && !TacticalVault.busy(player) && !actionsLocked(player);
	}

	/**
	 * Whether the player may switch the active slot to {@code slot}.
	 *
	 * <p>While downed only the sidearm slot is reachable (PLAN §8.1 keeps the
	 * sidearm and nothing else). A player who was holding a main weapon when they
	 * went down must still be able to select or cycle onto the sidearm, or the
	 * last-stand shot is unreachable in practice.
	 */
	public static boolean canSelectSlot(ServerPlayer player, int slot) {
		if (!alive(player) || TacticalVault.busy(player) || actionsLocked(player)) {
			return false;
		}
		if (!Downed.isDowned(player)) {
			return true;
		}
		return slot == WeaponLoadout.SIDEARM;
	}

	/** Same rule plus the stagger check, for the moves a stagger should forbid. */
	public static boolean canActWhileNotStunned(ServerPlayer player) {
		return canAct(player) && !CombatResources.isStunned(player);
	}

	public static boolean actionsLocked(ServerPlayer player) {
		return player != null && KitRuntime.actionLocked(player);
	}

	/** Alive and not a spectator. */
	private static boolean alive(ServerPlayer player) {
		return !player.isSpectator() && player.isAlive();
	}
}
