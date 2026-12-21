package dev.g2xmc.equipment;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Server-authoritative shield-generator gate: only the dedicated slot 7 counts. */
public final class ShieldGenerator {
	private ShieldGenerator() {
	}

	public static boolean isActive(Player player) {
		if (player == null) {
			return false;
		}
		ItemStack stack = GearSlots.get(player).stack(GearSlots.GENERATOR);
		return GearSlots.accepts(GearSlots.GENERATOR, stack);
	}
}
