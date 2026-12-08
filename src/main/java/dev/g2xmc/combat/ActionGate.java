package dev.g2xmc.combat;

import net.minecraft.server.level.ServerPlayer;

/**
 * One place that answers "may this player take a combat or skill action right
 * now?", so every server entry point applies the same rule.
 *
 * <p>Why this exists (issue #25, defensive hardening): the review asked for the
 * downed / dead / spectator rules to be written down and then enforced at the
 * shared entry rather than case by case. Before this, dodge checked the downed
 * flag but skill casting and the combat actions did not, so the answer depended
 * on which packet a client sent.
 *
 * <p>The rules, stated explicitly:
 *
 * <table>
 *   <caption>Who may act</caption>
 *   <tr><th>State</th><th>Skill</th><th>Combat action</th><th>Dodge</th></tr>
 *   <tr><td>alive, normal play</td><td>yes</td><td>yes</td><td>yes</td></tr>
 *   <tr><td>alive but downed (bleeding out)</td><td>no</td><td>no</td><td>no</td></tr>
 *   <tr><td>dead (awaiting respawn)</td><td>no</td><td>no</td><td>no</td></tr>
 *   <tr><td>spectator</td><td>no</td><td>no</td><td>no</td></tr>
 *   <tr><td>creative / survival / adventure, alive</td><td>yes</td><td>yes</td><td>yes</td></tr>
 * </table>
 *
 * <p>Two deliberate exclusions, because the review warned against over-reading
 * this:
 *
 * <ul>
 *   <li>Equipment and inventory management are <b>not</b> gated here. They are
 *       not combat actions, and a downed players' gear is handled by the downed
 *       state itself, not by refusing inventory access.</li>
 *   <li>Nothing here is anti-cheat. It stops a packet from doing something the
 *       player's own state says they cannot do; it does not try to detect a
 *       modified client beyond that.</li>
 * </ul>
 */
public final class ActionGate {
	private ActionGate() {
	}

	/**
	 * @return {@code true} when the player may cast a skill or take a combat
	 *         action (including a dodge) in their current state
	 */
	public static boolean canAct(ServerPlayer player) {
		// Order matters only for cost: these are cheap field reads.
		if (player.isSpectator()) {
			return false;
		}
		if (!player.isAlive()) {
			return false;
		}
		// Downed is not the same as dead: the player is alive with health held at a
		// floor, which is exactly the window where an action must be refused.
		return !Downed.isDowned(player);
	}

	/**
	 * Same rule plus the stagger check, for the actions where being stunned also
	 * forbids the move. Dodge is the only current caller that needs this, but it
	 * lives here so the two conditions cannot drift apart.
	 */
	public static boolean canActWhileNotStunned(ServerPlayer player) {
		return canAct(player) && !CombatResources.isStunned(player);
	}
}
