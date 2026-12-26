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
		CombatHands.submit((ItemInHandRenderer) (Object) this, frame, player, pose, collector, light);
		ci.cancel();
	}
}
