package dev.g2xmc.mixin.server;

import dev.g2xmc.equipment.VanillaArmorEntryGate;
import dev.g2xmc.equipment.VanillaInventoryArmorSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Fabric exposes no per-slot veto. Only InventoryMenu marks its own four slots.
@Mixin(ArmorSlot.class)
public abstract class ArmorSlotMixin implements VanillaInventoryArmorSlot {
	@Unique
	private Player g2xmc$vanillaPlayer;

	@Override
	public void g2xmc$bindVanillaInventoryOwner(Player owner) {
		this.g2xmc$vanillaPlayer = owner;
	}

	@Override
	public Player g2xmc$vanillaInventoryOwner() {
		return this.g2xmc$vanillaPlayer;
	}

	@Unique
	private boolean g2xmc$blocked() {
		return this.g2xmc$vanillaPlayer != null
				&& VanillaArmorEntryGate.blocks(this.g2xmc$vanillaPlayer);
	}

	// The creative packet handler uses setByPlayer directly, without mayPlace.
	// Slot.set is deliberately left alone for authoritative inventory sync.
	@Inject(method = "setByPlayer(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At("HEAD"), cancellable = true)
	private void g2xmc$blockCreativeWrite(ItemStack next, ItemStack previous, CallbackInfo ci) {
		if (this.g2xmc$blocked()) {
			ci.cancel();
		}
	}

	@Inject(method = "isActive()Z", at = @At("HEAD"), cancellable = true)
	private void g2xmc$blockIsActive(CallbackInfoReturnable<Boolean> cir) {
		if (this.g2xmc$blocked()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "mayPickup(Lnet/minecraft/world/entity/player/Player;)Z",
			at = @At("HEAD"), cancellable = true)
	private void g2xmc$blockPickup(Player player, CallbackInfoReturnable<Boolean> cir) {
		if (this.g2xmc$blocked()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "mayPlace(Lnet/minecraft/world/item/ItemStack;)Z",
			at = @At("HEAD"), cancellable = true)
	private void g2xmc$blockPlace(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (this.g2xmc$blocked()) {
			cir.setReturnValue(false);
		}
	}
}
