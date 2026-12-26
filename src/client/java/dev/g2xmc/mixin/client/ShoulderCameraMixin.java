package dev.g2xmc.mixin.client;

import dev.g2xmc.client.ShoulderCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class ShoulderCameraMixin {
	@Shadow private Entity entity;
	@Shadow private boolean detached;
	@Shadow protected abstract void setPosition(Vec3 pos);
	@Shadow protected abstract void setRotation(float yaw, float pitch);

	// No Fabric camera hook exposes the point between eye interpolation and vanilla zoom.
	@Inject(method = "alignWithEntity(F)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/Camera;move(FFF)V", ordinal = 0), cancellable = true)
	private void shoulder(float partial, CallbackInfo ci) {
		var pose = ShoulderCamera.resolve((Camera) (Object) this, entity);
		if (pose == null) return;
		detached = !ShoulderCamera.tight();
		setPosition(pose.position());
		setRotation(pose.yaw(), pose.pitch());
		ci.cancel();
	}

	@Inject(method = "alignWithEntity(F)V", at = @At("HEAD"))
	private void resetView(float partial, CallbackInfo ci) {
		if (net.minecraft.client.Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			ShoulderCamera.clear();
		}
	}
}
