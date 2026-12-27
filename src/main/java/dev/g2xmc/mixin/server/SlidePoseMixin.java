package dev.g2xmc.mixin.server;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.g2xmc.combat.SlidePose;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

/**
 * Keeps the low slide/crawl pose applied during vanilla pose selection.
 * Fabric offers no event for the per-tick player pose selection.
 */
@Mixin(Player.class)
public abstract class SlidePoseMixin {
	@Inject(method = "getDesiredPose()Lnet/minecraft/world/entity/Pose;", at = @At("HEAD"), cancellable = true)
	private void g2xmc$slidePose(CallbackInfoReturnable<Pose> info) {
		Player player = (Player) (Object) this;
		if (player.hasAttached(SlidePose.LOW) && player.isAlive() && !player.isSleeping()) {
			info.setReturnValue(Pose.SWIMMING);
		}
	}
}
