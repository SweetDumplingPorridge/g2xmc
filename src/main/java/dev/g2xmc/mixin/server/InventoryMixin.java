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
 * <h2>Why these ten injectors and not "the one funnel"</h2>
 * 26.2 {@code Inventory} has no single write funnel. {@code items} is a
 * {@code NonNullList} written directly by {@code setItem}, {@code removeItem},
 * {@code removeItemNoUpdate}, {@code removeItem(ItemStack)}, {@code setSelectedItem},
 * {@code pickSlot}, {@code addAndPickItem}, {@code dropAll} and {@code clearContent};
 * {@code add} additionally has a branch that writes one slot directly, while its other
 * branch grows a live stack in place. The injectors below cover those entry points and
 * the wholesale replacements. This is <b>not</b> every conceivable slot mutation and is
 * not claimed to be - the residual list below says what it is not. What it does cover
 * is every entry point a client can reach, because a client only sends packets and those
 * land in these methods. {@code replaceWith} and {@code load} need no hook of their own:
 * both call {@code setItem} for each slot.
 *
 * <h2>What this deliberately does not cover</h2>
 * 1. In-place edits of a live stack made by code that does not go through one of these
 *    methods (e.g. {@code player.getInventory().getItem(i).shrink(1)}). A stack does not
 *    know which slot holds it, so no {@code ItemStack}-level hook could attribute the
 *    write without also instrumenting every stack in the game. The existing
 *    identity/content comparison in {@code CombatEating#tick} still catches those at the
 *    next tick unless the same code reverts them inside one tick, and the client cannot
 *    reach that path: a client only sends packets, and those land in the hooked methods.
 * 2. {@code add(-1, undamagedStack)} - "find a slot with room". It resolves a slot and
 *    then either calls {@code setItem} (already hooked) or grows an existing stack in
 *    place (residual 1). It never writes a slot directly, so the slot it merges into is
 *    only marked when {@code setItem} runs. The damaged variant of {@code add(-1, ...)}
 *    is different and <b>is</b> covered exactly: it resolves {@code getFreeSlot()} and
 *    writes that slot with {@code items.set}, bypassing {@code setItem}, so the
 *    {@code add} injector computes the same {@code getFreeSlot()} at HEAD and bumps it.
 *    Bumping all 36 slots there instead would cancel an eat on any unrelated damaged-item
 *    pickup, so the exact slot is used rather than the wholesale bump.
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

	@Inject(method = "pickSlot(I)V", at = @At("TAIL"))
	private void g2$bumpPickSlot(int slot, CallbackInfo ci) {
		// pickSlot first calls setSelectedSlot(getSuitableHotbarSlot()) and only then swaps
		// items[selected] with items[slot]. The selection it replaces is never written, so
		// the two slots that really change are the argument and the *new* selected.
		// At TAIL `selected` is the slot getSuitableHotbarSlot() returned; at HEAD it would
		// still be the old selection, which marks a slot nothing wrote and misses the one
		// that was swapped.
		g2$bump(slot);
		g2$bump(this.selected);
	}

	@Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"))
	private void g2$bumpAddAtSlot(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		// An empty stack returns false before touching items; nothing is written.
		if (stack.isEmpty()) {
			return;
		}
		if (slot >= 0) {
			g2$bump(slot);
			return;
		}
		if (!stack.isDamaged()) {
			// add(-1, undamaged) goes through addResource: a free slot is filled with
			// setItem (hooked) and an existing stack is grown in place (residual 1). It
			// never writes a slot directly, so there is no slot for this hook to name.
			return;
		}
		// add(-1, damaged) resolves slot = getFreeSlot() and then writes it with items.set,
		// bypassing setItem. Nothing has been written yet at HEAD, so getFreeSlot() here
		// returns exactly the slot the method is about to use. A full inventory makes it
		// return -1, which bumped() ignores - correct, because then nothing is written.
		g2$bump(self().getFreeSlot());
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
		// AFTER_DEATH is too late to retain the original stacks. Use the existing vanilla drop hook.
		if (self().player instanceof ServerPlayer player && player.isDeadOrDying()) {
			dev.g2xmc.talent.TalentInventory.protect(player);
		}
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
