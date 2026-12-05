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
		int slot = payload.slot();
		switch (payload.action()) {
			case CombatActionPayload.TOGGLE -> WeaponSlots.toggleCombat(player);
			case CombatActionPayload.FIRE -> WeaponSlots.fire(player, slot);
			case CombatActionPayload.RELOAD -> WeaponSlots.reload(player, slot);
			case CombatActionPayload.ASSIGN_HELD -> WeaponSlots.assignHeld(player, slot);
			// "Select" is purely a client HUD hint today; the server fires whatever
			// slot the client names and re-validates it, so there is no state to set.
			case CombatActionPayload.SELECT -> { }
			default -> { }
		}
	}
}
