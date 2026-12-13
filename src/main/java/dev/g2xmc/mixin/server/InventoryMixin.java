package dev.g2xmc.mixin.server;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.g2xmc.combat.CombatSlotVersions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Bumps {@link CombatSlotVersions} whenever the logical server writes a main-inventory
 * slot, so the backpack eat session can tell "untouched" from "written and written back"
 * (D91, closes the D80 gap recorded on {@link dev.g2xmc.combat.CombatEating}).
 *
 * <h2>Why a mixin and not Fabric API</h2>
 * 26.2 has no inventory-mutation callback: {@code fabric-item-api-v1} covers component
 * defaults, enchanting, tooltips and item click behaviour, {@code fabric-transfer-api-v1}
 * is an opt-in {@code Storage} abstraction that vanilla {@code Inventory} does not
 * implement, and {@code fabric-menu-api-v1} is about menu types. Nothing observes a write
 * to {@code Inventory}. Vanilla's own {@code Inventory#setChanged}/{@code timesChanged}
 * (26.2 {@code Inventory.java:457-463}) is <b>not</b> usable either: it is only incremented
 * by {@code AbstractContainerMenu#broadcastChanges}, never by {@code setItem},
 * {@code removeItem}, {@code add} or {@code pickSlot}, so it does not fire on the writes
 * this guard exists for.
 *
 * <h2>Why these ten methods and not "the one funnel"</h2>
 * 26.2 {@code Inventory} has no single write funnel. {@code items} is a
 * {@code NonNullList} written directly by {@code setItem}, {@code removeItem},
 * {@code removeItemNoUpdate}, {@code removeItem(ItemStack)}, {@code setSelectedItem},
 * {@code pickSlot}, {@code addAndPickItem}, {@code dropAll} and {@code clearContent},
 * while {@code add} grows a live stack in place. The hooks below are the writes that a
 * client can actually cause (the container API reached from
 * {@code ServerboundContainerClickPacket}, plus the pick-block, creative-slot and drop
 * packet paths) and every wholesale replacement. {@code replaceWith} and {@code load}
 * need no hook of their own: both call {@code setItem} for each slot.
 *
 * <h2>What this deliberately does not cover</h2>
 * 1. In-place edits of a live stack made by code that does not go through one of these
 *    methods (e.g. {@code player.getInventory().getItem(i).shrink(1)}). A stack does not
 *    know which slot holds it, so no {@code ItemStack}-level hook could attribute the
 *    write without also instrumenting every stack in the game. The existing
 *    identity/content comparison in {@code CombatEating#tick} still catches those at the
 *    next tick unless the same code reverts them inside one tick, and the client cannot
 *    reach that path: a client only sends packets, and those land in the hooked methods.
 * 2. {@code add(-1, stack)} - "find a slot with room". The target slot is only known
 *    inside the method, and bumping every slot there would cancel an eat on any unrelated
 *    item pickup, which is a worse bug than the one being fixed. A persistent pickup into
 *    the eaten slot is still caught by the content comparison; a pickup that lands and is
 *    reverted inside one tick is not client-driven.
 * 3. Client-side prediction. The hook is inert unless the inventory belongs to a
 *    {@link ServerPlayer}: an integrated server and the physical client share a player
 *    UUID, so gating on the UUID alone would let the local player's predicted writes
 *    cancel the authoritative session. Only the logical server's copy of the inventory
 *    bumps a version, which matches the "server owns the state" rule and leaves D90's
 *    client-side prediction handling untouched.
 */
@Mixin(Inventory.class)
public abstract class InventoryMixin {
	@Shadow private int selected;

	@Inject(method = "setItem(ILnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"))
	private void g2$bumpSetItem(int slot, ItemStack stack, CallbackInfo ci) {
		g2$bump(slot);
	}

	@Inject(method = "removeItem(II)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"))
	private void g2$bumpRemoveItem(int slot, int count, CallbackInfoReturnable<ItemStack> cir) {
		g2$bump(slot);
	}

	@Inject(method = "removeItemNoUpdate(I)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"))
	private void g2$bumpRemoveItemNoUpdate(int slot, CallbackInfoReturnable<ItemStack> cir) {
		g2$bump(slot);
	}

	@Inject(method = "setSelectedItem(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;",
			at = @At("HEAD"))
	private void g2$bumpSetSelectedItem(ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
		g2$bump(this.selected);
	}

	@Inject(method = "pickSlot(I)V", at = @At("HEAD"))
	private void g2$bumpPickSlot(int slot, CallbackInfo ci) {
		// pickSlot swaps the pressed hotbar slot with the selected one; both contents change.
		g2$bump(slot);
		g2$bump(this.selected);
	}

	@Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"))
	private void g2$bumpAddAtSlot(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		// slot < 0 means "any slot with room"; see the class javadoc for why that is skipped.
		if (slot >= 0) {
			g2$bump(slot);
		}
	}

	@Inject(method = "addAndPickItem(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"))
	private void g2$bumpAddAndPickItem(ItemStack stack, CallbackInfo ci) {
		g2$bumpAll();
	}

	@Inject(method = "removeItem(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"))
	private void g2$bumpRemoveItemByStack(ItemStack stack, CallbackInfo ci) {
		// The method searches for the slot by identity; the caller cannot name it.
		g2$bumpAll();
	}

	@Inject(method = "dropAll()V", at = @At("HEAD"))
	private void g2$bumpDropAll(CallbackInfo ci) {
		g2$bumpAll();
	}

	@Inject(method = "clearContent()V", at = @At("HEAD"))
	private void g2$bumpClearContent(CallbackInfo ci) {
		g2$bumpAll();
	}

	private void g2$bump(int slot) {
		if (!(self().player instanceof ServerPlayer player)) {
			return;
		}
		CombatSlotVersions.bumped(player.getUUID(), slot);
	}

	private void g2$bumpAll() {
		if (!(self().player instanceof ServerPlayer player)) {
			return;
		}
		CombatSlotVersions.bumpedAll(player.getUUID());
	}

	/** The merged {@code Inventory} instance; the mixin class itself is not one. */
	private Inventory self() {
		return (Inventory) (Object) this;
	}
}
