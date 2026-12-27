package dev.g2xmc.equipment;

import dev.g2xmc.combat.CombatState;
import dev.g2xmc.registry.G2Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Server-authoritative shield-generator gate: only the dedicated slot 7 counts. */
public final class ShieldGenerator {
	private ShieldGenerator() {
	}

	public static boolean isInstalled(Player player) {
		if (player == null) {
			return false;
		}
		ItemStack stack = GearSlots.get(player).stack(GearSlots.GENERATOR);
		return GearSlots.accepts(GearSlots.GENERATOR, stack);
	}

	/** The shield absorbs, recharges and displays only in combat with a slot-7 generator. */
	public static boolean isActive(Player player) {
		return isInstalled(player) && CombatState.isActive(player.getUUID());
	}

	public static int installedModelId(Player player) {
		if (!isInstalled(player)) {
			return 0;
		}
		ItemStack stack = GearSlots.get(player).stack(GearSlots.GENERATOR);
		return G2Items.catalogueId(stack.getItem());
	}
}
