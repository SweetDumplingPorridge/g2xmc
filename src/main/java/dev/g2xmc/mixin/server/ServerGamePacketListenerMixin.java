package dev.g2xmc.mixin.server;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.g2xmc.combat.CombatContainerPolicy;
import dev.g2xmc.combat.CombatBackpackMenu;
import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.combat.CombatInteractionLock;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * Refuses hotbar slot changes and hand actions while combat mode owns the hands
 * (PLAN §8.1, D67).
 *
 * <h2>Why a Mixin (AGENTS §4)</h2>
 * {@code handleSetCarriedItem} is the authoritative mutation point and Fabric
 * exposes no event for it. The client is blocked separately, but a client that
 * ignores that (or a future one that does not implement the check) must still be
 * refused here — the server is the authority, so this is not optional.
 *
 * <p>Both handlers ask {@link CombatHandPolicy#isManagedPlayer} first, the same
 * exemption the interaction callbacks use, so creative and spectator are exempt
 * in every path rather than in most of them.
 *
 * <p>Vanilla never replies to {@code handleSetCarriedItem}, so a plain cancel
 * would leave the client believing it moved. The held-slot packet is sent back
 * explicitly, which is what {@code tryPickItem} already does elsewhere.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {
	@Shadow
	@Final
	public ServerPlayer player;

	@Inject(method = "handleSetCarriedItem", at = @At("HEAD"), cancellable = true)
	private void g2xmc$refuseHotbarSwitchInCombat(ServerboundSetCarriedItemPacket packet, CallbackInfo info) {
		if (!CombatHandPolicy.isManagedPlayer(this.player)
				|| CombatHandPolicy.allowsHotbarSwitch(CombatInteractionLock.stanceOf(this.player))) {
			return;
		}
		// Put the client back on the slot the server still believes in.
		this.player.connection.send(new ClientboundSetHeldSlotPacket(
				this.player.getInventory().getSelectedSlot()));
		info.cancel();
	}

	/**
	 * Refuses vanilla container clicks and container bypasses during combat.
	 * Fabric has no cancellable server click event. Inject after thread dispatch.
	 * The combat backpack is the only server menu click allowed while active.
	 */
	@Inject(method = {"handleContainerClick", "handlePlaceRecipe", "handleContainerButtonClick"}, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"), cancellable = true)
	private void g2xmc$refuseContainerClickInCombat(CallbackInfo info) {
		boolean managed = CombatHandPolicy.isManagedPlayer(this.player);
		CombatHandPolicy.Stance stance = CombatInteractionLock.stanceOf(this.player);
		if (CombatContainerPolicy.allowsServerMenu(managed, stance,
				this.player.containerMenu instanceof CombatBackpackMenu)) {
			return;
		}
		this.player.containerMenu.sendAllDataToRemote();
		info.cancel();
	}

	/**
	 * Refuses dropping and offhand swapping, and re-syncs the stack the client
	 * optimistically removed.
	 *
	 * <p>{@code LocalPlayer#drop} removes the stack locally before sending, so a
	 * bare refusal would leave a ghost: the client shows an empty slot the server
	 * still considers full. Vanilla only refreshes that record inside
	 * {@code ServerPlayer#drop}, which never runs here, so the slot is re-sent
	 * explicitly.
	 */
	@Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
	private void g2xmc$refuseHandActionsInCombat(ServerboundPlayerActionPacket packet, CallbackInfo info) {
		switch (packet.getAction()) {
			case DROP_ITEM, DROP_ALL_ITEMS, SWAP_ITEM_WITH_OFFHAND -> {
				if (!CombatHandPolicy.isManagedPlayer(this.player)
						|| CombatHandPolicy.allowsDrop(CombatInteractionLock.stanceOf(this.player))) {
					return;
				}
				this.player.connection.send(this.player.getInventory()
						.createInventoryUpdatePacket(this.player.getInventory().getSelectedSlot()));
				info.cancel();
			}
			default -> {
			}
		}
	}
}
