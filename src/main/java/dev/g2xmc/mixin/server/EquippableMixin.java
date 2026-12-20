package dev.g2xmc.mixin.server;

import dev.g2xmc.equipment.VanillaArmorEntryGate;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Equippable.class)
public abstract class EquippableMixin {
	@Inject(
			method = "swapWithEquipmentSlot(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/InteractionResult;",
			at = @At("HEAD"),
			cancellable = true
	)
	private void g2xmc$blockDirectEquip(
			ItemStack stack,
			Player player,
			CallbackInfoReturnable<InteractionResult> cir
	) {
		// Fabric has no veto for Equippable's direct swap. Do not touch the offhand.
		if (((Equippable) (Object) this).slot().getType() == net.minecraft.world.entity.EquipmentSlot.Type.HUMANOID_ARMOR
				&& VanillaArmorEntryGate.blocks(player)) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}
}
