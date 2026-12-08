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

	public static void handle(ServerPlayer player, CombatActionPayload payload) {
		if (player == null) {
			return;
		}
		// Issue #25: the rule for a downed / dead / spectator player is the same for
		// every action, so it lives in ActionGate instead of being repeated per case
		// (and instead of being forgotten, which is what had happened).
		if (!ActionGate.canAct(player)) {
			return;
		}
		int slot = payload.slot();
		switch (payload.action()) {
			case CombatActionPayload.TOGGLE -> WeaponSlots.toggleCombat(player);
			case CombatActionPayload.FIRE -> WeaponSlots.fire(player, slot);
			case CombatActionPayload.RELOAD -> WeaponSlots.reload(player, slot);
			case CombatActionPayload.ASSIGN_HELD -> WeaponSlots.assignHeld(player, slot);
			case CombatActionPayload.SELECT -> WeaponSlots.select(player, slot);
			case CombatActionPayload.AIM -> WeaponSlots.aim(player, slot != 0);
			case CombatActionPayload.MELEE -> QuickMelee.attack(player);
			case CombatActionPayload.CYCLE -> WeaponSwap.cycle(player);
			default -> { }
		}
	}
}
