package dev.g2xmc.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.g2xmc.client.CombatHands;
import dev.g2xmc.client.MotionView;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class CombatHandsMixin {
	// No Fabric event replaces both first-person hands including vanilla item animations.
	@Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void g2xmc$hands(float partial, PoseStack pose, SubmitNodeCollector collector, LocalPlayer player,
			int light, CallbackInfo ci) {
		var frame = MotionView.frame(player.getId(), partial);
		if (frame == null) return;
		var window = player.getAttached(dev.g2xmc.combat.Downed.WINDOW);
		if (window != null) {
			pose.pushPose();
			float age = player.level().getGameTime() - window.fallen() + partial;
			float fall = Math.clamp(age / 9, 0f, 1f);
			pose.translate(-.04 * fall, -.06 * fall - .12 * Math.sin(Math.PI * fall), 0);
			pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(fall * (11 + 2 * (float) Math.sin(age * .22))));
		}
		CombatHands.submit((ItemInHandRenderer) (Object) this, frame, player, pose, collector, light);
		if (window != null) pose.popPose();
		ci.cancel();
	}
}
