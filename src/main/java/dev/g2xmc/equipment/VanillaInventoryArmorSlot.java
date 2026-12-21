package dev.g2xmc.equipment;

import net.minecraft.world.entity.player.Player;

/** Duck interface for the four armor slots constructed by InventoryMenu. */
public interface VanillaInventoryArmorSlot {
	void g2xmc$bindVanillaInventoryOwner(Player owner);

	Player g2xmc$vanillaInventoryOwner();
}
