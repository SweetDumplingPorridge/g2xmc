package dev.g2xmc.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.combat.CombatHandPolicy;
import net.minecraft.client.player.LocalPlayer;

/**
 * Blocks the client's optimistic drop while combat mode owns the hands.
 *
 * <p>{@code LocalPlayer#drop} removes the stack from the inventory <em>before</em>
 * it sends the packet, so letting it run and refusing on the server would leave a
 * ghost stack on the client. Returning {@code false} here skips both the local
 * removal and the packet.
 *
 * <p>The same exemption rule as the interaction callbacks applies: a creative or
 * spectator player, or one whose game mode is not known yet, is not managed and
 * may drop normally. Without that, this mixin would be the one place where the
 * "exempt players are never refused" rule did not hold.
 *
 * <h2>Why not also intercept {@code Inventory#setSelectedSlot}</h2>
 * That method is also how the server's own {@code ClientboundSetHeldSlotPacket}
 * is applied, so a blanket refusal there would block the correction and leave the
 * client stuck on the refused slot. The scroll wheel is refused through
 * {@code ClientHotbarScrollEvents} and the number keys are swallowed by
 * {@link MinecraftMixin} before vanilla's {@code handleKeybinds} loop can act on
 * them (issue #55); the server's {@code handleSetCarriedItem} refusal stays as the
 * authority for clients that do not have that guard.
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
	@Inject(method = "drop", at = @At("HEAD"), cancellable = true)
	private void g2xmc$refuseDropInCombat(boolean all, CallbackInfoReturnable<Boolean> info) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		if (!CombatHandPolicy.isManagedPlayer(self)) {
			return;
		}
		if (!CombatHandPolicy.allowsDrop(
				CombatHandPolicy.stance(ClientCombat.isActive(), ClientCombat.activeSlot()))) {
			info.setReturnValue(false);
		}
	}
}
