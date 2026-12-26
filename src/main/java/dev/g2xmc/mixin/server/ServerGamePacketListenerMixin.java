package dev.g2xmc.mixin.server;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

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
 * ignores that, or a future one that does not implement the check, must still be
 * refused here. The server is the authority, so this is not optional.
 *
 * <p>Both handlers ask {@link CombatHandPolicy#isManagedPlayer} first, the same
 * exemption the interaction callbacks use, so creative and spectator are exempt
 * in every path rather than in most of them.
 *
 * <p>Vanilla never replies to {@code handleSetCarriedItem}, so a plain cancel
 * would leave the client believing it moved. The held-slot packet is sent back
 * explicitly, which is what {@code tryPickItem} already does elsewhere.
 *
 * Both integrated and dedicated servers receive these packets. Inject after
 * the vanilla thread handoff, before reading the player's inventory.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {
	@Shadow
	public ServerPlayer player;

	// No Fabric event exposes each vanilla input transition. Run after the thread
	// handoff and before the previous snapshot is replaced, without mutating it.
	@Inject(method = "handlePlayerInput(Lnet/minecraft/network/protocol/game/ServerboundPlayerInputPacket;)V",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/server/level/ServerPlayer;setLastClientInput(Lnet/minecraft/world/entity/player/Input;)V"))
	private void g2xmc$rememberVaultPress(net.minecraft.network.protocol.game.ServerboundPlayerInputPacket packet,
			CallbackInfo info) {
		dev.g2xmc.combat.TacticalVault.rememberPress(player, packet.input());
	}

	// Fabric has no cancellable sprint-start event. Check after vanilla's server thread handoff.
	@Inject(method = "handlePlayerCommand(Lnet/minecraft/network/protocol/game/ServerboundPlayerCommandPacket;)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
			shift = At.Shift.AFTER), cancellable = true)
	private void g2xmc$guardPreventsSprint(net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket packet,
			CallbackInfo info) {
		if (packet.getAction() == net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_SPRINTING
				&& (dev.g2xmc.skill.MmjKit.guarding(player)
						|| dev.g2xmc.combat.CombatResources.refusesSprint(player))) {
			player.setSprinting(false);
			info.cancel();
		}
	}

	@Inject(method = "handleSetCarriedItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
			shift = At.Shift.AFTER), cancellable = true)
	private void g2xmc$refuseHotbarSwitchInCombat(ServerboundSetCarriedItemPacket packet, CallbackInfo info) {
		if (!CombatHandPolicy.isManagedPlayer(this.player)
				|| CombatHandPolicy.allowsHotbarSwitch(CombatInteractionLock.stanceOf(this.player))) {
			return;
		}
		this.player.connection.send(new ClientboundSetHeldSlotPacket(
				this.player.getInventory().getSelectedSlot()));
		info.cancel();
	}

	@Inject(method = "handlePlayerAction", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
			shift = At.Shift.AFTER), cancellable = true)
	private void g2xmc$refuseHandActionsInCombat(ServerboundPlayerActionPacket packet, CallbackInfo info) {
		switch (packet.getAction()) {
			case DROP_ITEM, DROP_ALL_ITEMS, SWAP_ITEM_WITH_OFFHAND, STAB -> {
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

	// Vanilla pick-block and pick-entity also change the hotbar without a
	// carried-item packet. Both callers have already switched to the server thread.
	@Inject(method = "tryPickItem(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
	private void g2xmc$refusePicking(CallbackInfo info) {
		if (CombatHandPolicy.refusesHotbarSwitch(CombatHandPolicy.isManagedPlayer(player),
				CombatInteractionLock.stanceOf(player))) {
			player.connection.send(new ClientboundSetHeldSlotPacket(player.getInventory().getSelectedSlot()));
			info.cancel();
		}
	}
}
