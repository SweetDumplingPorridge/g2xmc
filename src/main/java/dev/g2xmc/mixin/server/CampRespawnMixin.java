package dev.g2xmc.mixin.server;

import dev.g2xmc.world.camp.CampRecall;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class CampRespawnMixin {
	// Fabric exposes bed permission, but no resolver for a third non-forced spawn block.
	// Vanilla still handles beds, anchors, invalid terminals and forced command spawns.
	@Inject(method = "findRespawnPositionAndUseSpawnBlock(ZLnet/minecraft/world/level/portal/TeleportTransition$PostTeleportTransition;)Lnet/minecraft/world/level/portal/TeleportTransition;",
			at = @At("HEAD"), cancellable = true)
	private void g2xmc$respawn(boolean consume, TeleportTransition.PostTeleportTransition after,
			CallbackInfoReturnable<TeleportTransition> result) {
		var transition = CampRecall.respawn((ServerPlayer) (Object) this, after);
		if (transition != null) result.setReturnValue(transition);
	}
}
