package dev.g2xmc.mixin.server;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.g2xmc.combat.CombatManualPickup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Stops vanilla instant pickup only while the server-side manual pickup path is
 * open (combat backpack session). Ordinary players and closed/expired sessions
 * keep vanilla pickup; the injector cancels at HEAD before any inventory add
 * or item discard.
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void g2xmc$blockCombatAutoPickup(Player player, CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		if (!self.level().isClientSide()
				&& player instanceof ServerPlayer serverPlayer
				&& CombatManualPickup.blocksAutoPickup(serverPlayer)) {
			ci.cancel();
		}
	}
}
