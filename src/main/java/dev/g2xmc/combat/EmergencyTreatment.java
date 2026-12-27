package dev.g2xmc.combat;

import dev.g2xmc.player.EmergencySlot;
import dev.g2xmc.skill.EmergencyBonuses;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** T uses the shared combat consumption channel without needing a pilot backpack. */
public final class EmergencyTreatment {
	private EmergencyTreatment() {}

	public static boolean start(ServerPlayer player) {
		if (player == null || !CombatState.isActive(player.getUUID()) || !player.isAlive()
				|| dev.g2xmc.skill.YukKit.restricted(player)
				|| ActionGate.actionsLocked(player)
				|| player.isSpectator() || busy(player) || CombatEating.isEating(player)) return false;
		ItemStack stack = EmergencySlot.get(player);
		long version = EmergencySlot.version(player);
		if (!valid(player, stack, version)) return false;
		int duration = stack.getUseDuration(player);
		return duration > 0 && CombatEating.beginTreatment(player, stack, duration, version);
	}

	static boolean valid(ServerPlayer player, ItemStack current, long version) {
		return !player.isUsingItem() && EmergencyBonuses.mayUse(player)
				&& version == EmergencySlot.version(player) && EmergencySlot.eligible(current)
				&& !player.getCooldowns().isOnCooldown(current);
	}

	static void finish(ServerPlayer player, ItemStack current, ItemStack snapshot) {
		// The slot exposes copies. Vanilla returns a bottle only after the actual
		// drink. Keep it aside until refill frees a possible inventory destination.
		ItemStack next = current.finishUsingItem(player.level(), player);
		if (ItemStack.matches(snapshot, next)) return;
		boolean remainder = EmergencySlot.eligible(next);
		if (!EmergencySlot.replace(player, snapshot, remainder ? next : ItemStack.EMPTY)) {
			throw new IllegalStateException("Emergency slot changed during finish");
		}
		if (!remainder) {
			EmergencySlot.refill(player);
			if (!next.isEmpty() && !player.getInventory().add(next)) player.drop(next, false);
		}
	}

	public static void cancel(ServerPlayer player) {
		if (busy(player)) CombatEating.cancel(player, CombatEating.Cancel.SESSION_ENDED);
	}

	public static boolean busy(ServerPlayer player) {
		return CombatEating.treating(player);
	}

	public static int remaining(ServerPlayer player) {
		return busy(player) ? CombatEating.remainingTicks(player) : 0;
	}

	public static int cooldown(ServerPlayer player) {
		return EmergencyBonuses.cooldown(player);
	}
}
