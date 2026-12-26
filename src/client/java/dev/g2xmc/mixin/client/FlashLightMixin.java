package dev.g2xmc.mixin.client;

import dev.g2xmc.client.CameraFlash;
import dev.g2xmc.client.Flashlight;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
abstract class FlashLightMixin {
	// Fabric has no event for transient per-entity light. Preserve skylight and all brighter emitters.
	@Inject(method = "getPackedLightCoords(Lnet/minecraft/world/entity/Entity;F)I", at = @At("RETURN"), cancellable = true)
	private void g2xmc$flash(Entity entity, float partial, CallbackInfoReturnable<Integer> ci) {
		int light = Math.max(CameraFlash.emittedLight(entity), Flashlight.emittedLight(entity));
		if (light > 0 && light > LightCoordsUtil.block(ci.getReturnValueI())) {
			ci.setReturnValue(LightCoordsUtil.withBlock(ci.getReturnValueI(), light));
		}
	}
}
