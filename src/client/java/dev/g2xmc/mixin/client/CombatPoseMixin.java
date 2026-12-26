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
		if (frame.photo()) {
			float rise = Math.clamp((frame.age() - 16) / 12, 0f, 1f);
			model.rightArm.xRot = -1.22f - rise * 1.87f;
			model.leftArm.zRot = .65f * rise;
			model.leftArm.xRot = .55f * rise;
			model.body.xRot = .39f * (1 - rise);
			model.rightLeg.xRot = -.34f;
			model.leftLeg.xRot = .32f;
			return;
		}
		if (frame.finishing()) {
			float brake = Math.clamp(1 - frame.age() / Math.max(1, frame.sceneTicks()), 0f, 1f);
			model.body.xRot = .57f * brake;
			model.head.xRot = .38f * brake;
			model.rightArm.xRot = -.55f;
			model.leftArm.xRot = -.72f;
			model.rightArm.zRot = .6f * brake;
			model.leftArm.zRot = -.6f * brake;
			model.rightLeg.xRot = -1.06f * brake;
			model.leftLeg.xRot = .67f * brake;
			return;
		}
		if (frame.sweep()) {
			float step = (float) Math.sin(frame.age() * .82);
			model.head.yRot = -.53f;
			model.head.xRot = .12f;
			model.rightArm.xRot = -1.57f + .38f * step;
			model.leftArm.xRot = -1.57f - .38f * step;
			model.rightArm.yRot = 1.42f;
			model.leftArm.yRot = -1.42f;
			model.rightArm.zRot = model.leftArm.zRot = -.32f;
			model.rightLeg.xRot = -.52f + .42f * step;
			model.leftLeg.xRot = .49f + .24f * step;
			model.leftLeg.zRot = -.27f;
			return;
		}
		if (frame.laser() || frame.suit()) {
			float reach = frame.power();
			float pitch = model.head.xRot - .38f - 1.16f * reach;
			float offset = frame.suit() ? -.09f : .54f;
			model.rightArm.xRot = pitch - .28f * frame.kick();
			model.leftArm.xRot = frame.suit() ? pitch - .28f * frame.kick() : .68f * reach;
			model.rightArm.yRot = model.head.yRot - offset;
			model.leftArm.yRot = model.head.yRot + offset;
			model.leftArm.zRot = .19f;
			if (frame.laser()) {
				model.body.xRot = -.14f * reach;
				model.rightLeg.xRot = -.30f;
				model.leftLeg.xRot = .43f;
				model.leftLeg.zRot = -.22f;
			}
			return;
		}
		if (frame.spinning()) {
			model.head.yRot = 0;
			model.head.xRot = -.24f;
			model.body.xRot = .23f;
			model.rightArm.xRot = -1.92f;
			model.leftArm.xRot = .72f;
			model.leftArm.zRot = .54f;
			model.rightLeg.xRot = -.64f;
			model.leftLeg.xRot = .55f;
			return;
		}
		float tuck = (float) Math.sin(frame.roll() * Math.PI);
		float slide = frame.slide();
		float reload = frame.reload();
		if (!state.rightHandItemStack.isEmpty()) {
			float pitch = -1.26f - .23f * frame.aim() + model.head.xRot + tuck * .65f;
			model.rightArm.xRot = pitch - .36f * frame.rightKick() - .28f * reload - .19f * frame.rack();
			model.rightArm.yRot = model.head.yRot - .22f - .37f * reload;
			model.rightArm.zRot = -.55f * reload;
			boolean paired = frame.paired();
			model.leftArm.xRot = paired ? pitch - .36f * frame.leftKick() : pitch + .15f + .8f * reload - .65f * frame.rack();
			model.leftArm.yRot = model.head.yRot + (paired ? .22f : .57f);
			model.leftArm.zRot = paired ? 0 : .12f;
		} else if (tuck > .001f || slide > 0) {
			model.leftArm.xRot = model.rightArm.xRot = -2.1f * tuck + .5f * slide;
		}
		if (!frame.strike().isEmpty()) {
			float hit = (float) Math.sin(frame.swing() * Math.PI);
			float sweep = (float) Math.sin((frame.swing() - .5) * Math.PI);
			boolean thrust = frame.strike().equals("trident");
			model.body.yRot += hit * (thrust ? .38f : -.54f * sweep);
			model.rightArm.xRot = -1.1f - (thrust ? .55f : .95f) * hit;
			model.rightArm.yRot = thrust ? -.25f : sweep * 1.53f;
			model.rightArm.zRot = -.48f * hit;
			model.leftArm.xRot = -.48f + .4f * sweep;
			if (frame.paired()) {
				model.leftArm.xRot = -1.33f + .63f * sweep;
				model.leftArm.yRot = -sweep * 1.1f;
				model.leftArm.zRot = .5f * hit;
			}
		}
		if (frame.intro() < 1) {
			float rise = (float) Math.sin(Math.PI * frame.intro());
			model.leftArm.xRot = model.rightArm.xRot = -1.45f - rise * 1.28f;
			model.leftArm.zRot = rise * .88f;
			model.rightArm.zRot = -rise * .88f;
			model.head.xRot -= rise * .45f;
			model.leftLeg.xRot = -rise * .6f;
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
