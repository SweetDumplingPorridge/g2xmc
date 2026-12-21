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
 * <p>The container packet gate lives in {@link ContainerClickGuardMixin} in the
 * common mixin config. This class stays in the server-only config as pinned by
 * {@code MixinEnvironmentTest}; keeping the container block here as well would
 * inject the same authoritative gate twice on a dedicated server.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {
	@Shadow
	public ServerPlayer player;

	@Inject(method = "handleSetCarriedItem", at = @At("HEAD"), cancellable = true)
	private void g2xmc$refuseHotbarSwitchInCombat(ServerboundSetCarriedItemPacket packet, CallbackInfo info) {
		if (!CombatHandPolicy.isManagedPlayer(this.player)
				|| CombatHandPolicy.allowsHotbarSwitch(CombatInteractionLock.stanceOf(this.player))) {
			return;
		}
		this.player.connection.send(new ClientboundSetHeldSlotPacket(
				this.player.getInventory().getSelectedSlot()));
		info.cancel();
	}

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
