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
		if (dev.g2xmc.skill.YukKit.restricted(player)
				&& !(payload.action() == CombatActionPayload.AIM && payload.slot() == 0)
				&& payload.action() != CombatActionPayload.TOGGLE
				&& payload.action() != CombatActionPayload.FIRE && payload.action() != CombatActionPayload.MELEE) {
			return;
		}
		int slot = payload.slot();
		switch (payload.action()) {
			// Firing: allowed while downed; WeaponSlots#fire refuses a main weapon.
			case CombatActionPayload.SHOULDER -> WeaponAimState.shoulder(player, slot, payload.shoulder());
			case CombatActionPayload.FIRE -> {
				if (!ActionGate.canFire(player)) {
					return;
				}
				WeaponSlots.fire(player, slot, payload.shoulder());
			}
			// Reloading: allowed while downed, or the sidearm runs dry for good.
			case CombatActionPayload.RELOAD -> WeaponSwap.beginReload(player, slot);
			// ADS is the one part of firing the design denies while downed.
			case CombatActionPayload.AIM -> {
				// Ten's right click draws a sidearm. It never raises the sights.
				boolean draw = slot == 1 && ShootingPassives.selectsSidearmOnAim(player);
				if (slot == 0 || (draw ? ActionGate.canSelectSlot(player, WeaponLoadout.SIDEARM) : ActionGate.canAim(player))) {
					WeaponSlots.aim(player, slot != 0);
				}
			}
			// Everything else is a normal-mode action: a downed or dead player
			// cannot do it.
			case CombatActionPayload.TOGGLE -> {
				if (ActionGate.canAct(player)) {
					WeaponSlots.toggleCombat(player);
				}
			}
			// Sheathing is a stance change, so it belongs with the normal-mode
			// actions. The stance is what unlocks doors and levers; a downed player
			// must not be able to flip it either way (issue #24 final review, X key).
			case CombatActionPayload.HOLSTER -> {
				if (ActionGate.canAct(player)) {
					WeaponSlots.holster(player);
				}
			}
			// Switching slots is not a combat action: a downed player must still be
			// able to reach the sidearm they are allowed to fire (issue #25 review).
			// Only the sidearm slot is reachable while downed.
			case CombatActionPayload.SELECT -> {
				if (ActionGate.canSelectSlot(player, slot)) {
					WeaponSlots.select(player, slot);
				}
			}
			case CombatActionPayload.MELEE -> {
				if (ActionGate.canAct(player)) {
					if (slot == 0 || slot == 1) QuickMelee.attack(player, slot == 1);
				}
			}
			// Cycle itself decides which slots are reachable while downed, so the
			// rule lives in WeaponSwap and both entries get it (issue #25 review).
			case CombatActionPayload.CYCLE -> WeaponSwap.cycle(player, slot < 0);
			case CombatActionPayload.MEDICINE -> {
				if (slot == 0 && CombatHandPolicy.isManagedPlayer(player)) EmergencyTreatment.start(player);
			}
			case CombatActionPayload.VAULT -> {
				if (slot == 0 && CombatHandPolicy.isManagedPlayer(player)) TacticalVault.request(player);
			}
			case CombatActionPayload.SEARCH -> {
				if (slot == 0) CombatContainerPolicy.search(player);
			}
			case CombatActionPayload.FOOD -> {
				if (slot == 0 && CombatHandPolicy.isManagedPlayer(player)) CombatEating.startFood(player);
			}
			default -> { }
		}
	}
}
