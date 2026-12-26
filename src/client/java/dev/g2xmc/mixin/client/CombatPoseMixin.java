package dev.g2xmc.mixin.client;

import dev.g2xmc.client.CombatHands;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class CombatPoseMixin {
	// Apply after vanilla arm bob and gait. Sleeves and trousers are children of these parts.
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void g2xmc$pose(AvatarRenderState state, CallbackInfo ci) {
		var frame = state.getData(CombatHands.POSE);
		if (frame == null) return;
		var model = (PlayerModel) (Object) this;
		float tuck = (float) Math.sin(frame.roll() * Math.PI);
		float slide = frame.slide();
		float reload = frame.reload();
		if (!state.rightHandItemStack.isEmpty()) {
			float pitch = -1.45f + model.head.xRot - .21f * frame.kick() + tuck * .65f;
			model.rightArm.xRot = pitch - .28f * reload;
			model.rightArm.yRot = model.head.yRot - .22f - .37f * reload;
			model.rightArm.zRot = -.55f * reload;
			boolean paired = frame.weapon().equals("revolve");
			model.leftArm.xRot = paired ? pitch : pitch + .15f + .8f * reload;
			model.leftArm.yRot = model.head.yRot + (paired ? .22f : .57f);
			model.leftArm.zRot = paired ? 0 : .12f;
		} else if (tuck > .001f || slide > 0) {
			model.leftArm.xRot = model.rightArm.xRot = -2.1f * tuck + .5f * slide;
		}
		if (tuck > .001f || slide > 0) {
			model.head.xRot += tuck * .9f;
			model.body.xRot += tuck * .48f - slide * .43f;
			model.rightLeg.xRot = -1.95f * tuck - 1.4f * slide;
			model.leftLeg.xRot = -2.32f * tuck - 1.15f * slide;
			model.leftLeg.yRot = .31f * slide;
		}
	}
}
