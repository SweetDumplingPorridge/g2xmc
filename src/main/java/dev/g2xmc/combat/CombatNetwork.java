package dev.g2xmc.combat;

import dev.g2xmc.net.CombatActionPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Dispatches client combat intents to the authoritative server code.
 *
 * <p>Kept separate from the payload record so the network layer stays a pure
 * data envelope and every state change lives with the rest of the combat code.
 */
public final class CombatNetwork {
	private CombatNetwork() {
	}

	/**
	 * Applies every combat action, deciding per action who may take it.
	 *
	 * <p>Issue #25: the first version of this method refused every action for a
	 * downed player, which removed the last-stand sidearm the design keeps
	 * (PLAN §8.1: downed "cannot ADS, may fire the secondary weapon"). The rule is
	 * therefore per verb, not per player, and the main/secondary split stays in
	 * {@link WeaponSlots#fire} where the slot is known.
	 */
	public static void handle(ServerPlayer player, CombatActionPayload payload) {
		if (player == null) {
			return;
		}
		int slot = payload.slot();
		switch (payload.action()) {
			// Firing: allowed while downed; WeaponSlots#fire refuses a main weapon.
			case CombatActionPayload.FIRE -> {
				if (!ActionGate.canFire(player)) {
					return;
				}
				WeaponSlots.fire(player, slot);
			}
			// Reloading: allowed while downed, or the sidearm runs dry for good.
			case CombatActionPayload.RELOAD -> {
				if (!ActionGate.canReload(player)) {
					return;
				}
				WeaponSlots.reload(player, slot);
			}
			// ADS is the one part of firing the design denies while downed.
			case CombatActionPayload.AIM -> {
				if (!ActionGate.canAim(player)) {
					return;
				}
				WeaponSlots.aim(player, slot != 0);
			}
			// Everything else is a normal-mode action: a downed or dead player
			// cannot do it.
			case CombatActionPayload.TOGGLE -> {
				if (ActionGate.canAct(player)) {
					WeaponSlots.toggleCombat(player);
				}
			}
			case CombatActionPayload.ASSIGN_HELD -> {
				if (ActionGate.canAct(player)) {
					WeaponSlots.assignHeld(player, slot);
				}
			}
			case CombatActionPayload.SELECT -> {
				if (ActionGate.canAct(player)) {
					WeaponSlots.select(player, slot);
				}
			}
			case CombatActionPayload.MELEE -> {
				if (ActionGate.canAct(player)) {
					QuickMelee.attack(player);
				}
			}
			case CombatActionPayload.CYCLE -> {
				if (ActionGate.canAct(player)) {
					WeaponSwap.cycle(player);
				}
			}
			default -> { }
		}
	}
}
