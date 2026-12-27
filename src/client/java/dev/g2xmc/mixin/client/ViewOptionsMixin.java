package dev.g2xmc.mixin.client;

import dev.g2xmc.client.ShoulderCamera;
import net.minecraft.client.CameraType;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class ViewOptionsMixin {
	// Only change this frame's render snapshot, never the stored perspective or user settings.
	@Inject(method = "extractOptions()V", at = @At("TAIL"))
	private void crampedView(CallbackInfo ci) {
		var options = ((GameRenderer) (Object) this).gameRenderState().optionsRenderState;
		if (ShoulderCamera.tight()) {
			options.cameraType = CameraType.FIRST_PERSON;
		} else if (options.cameraType.isFirstPerson() && !ShoulderCamera.firstPerson()) {
			options.cameraType = CameraType.THIRD_PERSON_BACK;
		}
	}
}
