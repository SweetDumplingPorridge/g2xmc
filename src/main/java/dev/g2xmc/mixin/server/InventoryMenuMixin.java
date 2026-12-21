package dev.g2xmc.mixin.server;

import dev.g2xmc.equipment.VanillaInventoryArmorSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin {
	@Inject(
			method = "<init>(Lnet/minecraft/world/entity/player/Inventory;ZLnet/minecraft/world/entity/player/Player;)V",
			at = @At("RETURN")
	)
	private void g2xmc$markVanillaArmorSlots(
			Inventory inventory,
			boolean active,
			Player owner,
			CallbackInfo ci
	) {
		InventoryMenu self = (InventoryMenu) (Object) this;
		for (Slot slot : self.slots) {
			if (slot instanceof VanillaInventoryArmorSlot armorSlot) {
				armorSlot.g2xmc$bindVanillaInventoryOwner(owner);
			}
		}
	}
}
