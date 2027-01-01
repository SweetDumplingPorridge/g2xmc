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
		var model = (PlayerModel) (Object) this;
		Float down = state.getData(CombatHands.DOWNED);
		if (down != null) {
			// Sink onto one hip, catch the fall with the left hand, keep the sidearm up.
			float t = Math.clamp(down / 9, 0f, 1f);
			t = t * t * (3 - 2 * t);
			float catchFall = (float) Math.sin(t * Math.PI);
			float breath = (float) Math.sin(down * .22f);
			model.body.xRot = t * (-.23f + .045f * breath) + .44f * catchFall;
			model.body.yRot = -.28f * t;
			model.head.xRot = .55f * model.head.xRot + .22f * t + .48f * catchFall;
			model.head.zRot = .13f * t;
			model.leftArm.xRot = .64f * t - .65f * catchFall;
			model.leftArm.zRot = -.48f * t;
			model.rightArm.xRot = t * (-.93f + .4f * model.head.xRot + .04f * breath)
					- (frame == null ? 0 : .62f * frame.kick() - .42f * frame.reload());
			model.rightArm.yRot = -.23f * t;
			if (frame != null && frame.muzzle() != null && t >= 1) {
				var direction = frame.muzzle().right().forward().rotation();
				model.rightArm.yRot = (float)Math.toRadians(direction.y - state.bodyRot);
				model.rightArm.xRot = -1.57f + (float)Math.toRadians(direction.x) - .62f * frame.rightKick() + .42f * frame.reload();
				if (frame.paired()) {
					var other = frame.muzzle().left().forward().rotation();
					model.leftArm.yRot = (float)Math.toRadians(other.y - state.bodyRot);
					model.leftArm.xRot = -1.57f + (float)Math.toRadians(other.x) - .62f * frame.leftKick() + .42f * frame.reload();
					model.leftArm.zRot = 0;
				}
			}
			model.rightLeg.xRot = -1.47f * t - .21f * catchFall;
			model.leftLeg.xRot = -1.52f * t;
			model.rightLeg.yRot = .22f * t;
			model.leftLeg.yRot = -.62f * t;
			return;
		}
		if (frame == null) return;
		if (frame.vault() < 1) {
			float t = frame.vault();
			float reach = (float) Math.sin(Math.PI * Math.min(1, t / .56));
			float tuck = (float) Math.sin(Math.PI * Math.clamp((t - .12) / .76, 0, 1));
			float land = (float) Math.sin(Math.PI * Math.max(0, (t - .62) / .38));
			model.head.yRot -= .83f * tuck;
			model.body.xRot = .32f * reach + .19f * land;
			model.rightArm.xRot = -1.48f * reach + .18f * tuck;
			model.rightArm.zRot = .58f * tuck;
			model.leftArm.xRot = -.75f * reach + .64f * tuck - .55f * land;
			model.leftArm.zRot = -1.25f * tuck;
			model.rightLeg.xRot = -1.74f * tuck + .46f * land;
			model.leftLeg.xRot = -.91f * tuck - .55f * land;
			model.rightLeg.zRot = -.32f * tuck;
			model.leftLeg.zRot = -.7f * tuck;
			return;
		}
		if (frame.escape()) {
			float curl = (float) Math.sin(frame.castPhase() * Math.PI);
			model.head.xRot += curl * .63f;
			model.body.xRot = curl * .6f;
			model.rightArm.xRot = model.leftArm.xRot = -1.72f * curl;
			model.rightLeg.xRot = -1.99f * curl;
			model.leftLeg.xRot = -1.47f * curl;
			return;
		}
		if (frame.rocket()) {
			float kick = (float) Math.sin(Math.PI * Math.sqrt(frame.castPhase()));
			model.head.xRot -= kick * .18f;
			model.body.xRot = -.40f * kick;
			model.body.yRot = .35f * kick;
			model.rightArm.xRot = -1.53f - .89f * kick;
			model.leftArm.xRot = -1.38f - .71f * kick;
			model.rightArm.yRot = -.30f;
			model.leftArm.yRot = .63f;
			model.leftLeg.xRot = .52f * kick;
			model.rightLeg.xRot = -.52f * kick;
			return;
		}
		if (frame.cleaving()) {
			float up = frame.overhead();
			model.body.xRot = .63f - .99f * up;
			model.head.xRot += .22f * (1 - up);
			model.rightArm.xRot = model.leftArm.xRot = -.96f - 2.38f * up;
			model.rightArm.yRot = -.23f;
			model.leftArm.yRot = .28f;
			model.leftLeg.xRot = -.78f * (1 - up);
			model.rightLeg.xRot = .58f * (1 - up);
			return;
		}
		if (frame.guard() || frame.counter()) {
			float up = frame.guard() ? Math.clamp(frame.age() / 5, 0f, 1f) : 1 - frame.stow();
			float reach = frame.bladeReach();
			float step = (float) Math.sin(Math.toRadians(frame.counterTurn())) * reach;
			model.body.xRot = .14f * up + .13f * reach;
			model.head.yRot -= .35f * reach;
			model.leftArm.xRot = -1.43f * up;
			model.leftArm.yRot = .43f * up - .78f * reach;
			model.leftArm.zRot = -.10f * reach;
			model.rightArm.xRot = -1.43f * up - .15f * reach;
			model.rightArm.yRot = -.43f * up + 1.69f * reach;
			model.rightArm.zRot = -.28f * reach;
			model.rightLeg.xRot += .27f * up + .53f * step;
			model.leftLeg.xRot -= .28f * up + .53f * step;
			model.rightLeg.zRot = .27f * reach;
			model.leftLeg.zRot = -.25f * reach;
			return;
		}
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
			model.leftArm.zRot = paired ? 0 : .12f + frame.rack() * .57f;
			model.leftArm.yRot += frame.rack() * .28f;
			// Use body-relative world axes rather than clamping gun rotation to the head.
			if (frame.muzzle() != null && tuck < .001f) {
				var right = frame.muzzle().right().forward().rotation();
				var left = frame.muzzle().left().forward().rotation();
				model.rightArm.yRot = (float)Math.toRadians(right.y - state.bodyRot) - .37f * reload;
				model.rightArm.xRot += -1.57f + (float)Math.toRadians(right.x) - pitch;
				model.leftArm.yRot = (float)Math.toRadians(left.y - state.bodyRot) + (paired ? 0 : .57f) + frame.rack() * .28f;
				model.leftArm.xRot += -1.57f + (float)Math.toRadians(left.x) - pitch;
			}
			if ("shotgun".equals(frame.weapon())) {
				model.leftArm.z += 3.5f * frame.pump() + 2 * reload;
				model.leftArm.xRot -= .55f * reload;
				model.rightArm.zRot -= .62f * reload;
			}
			model.leftArm.z += frame.rack() * (float) Math.clamp((frame.reloadProgress() - .8) * 26, 0, 3);
		} else if (tuck > .001f || slide > 0) {
			model.leftArm.xRot = model.rightArm.xRot = -2.1f * tuck + .5f * slide;
		}
		if (frame.plant()) {
			model.body.xRot = .65f * frame.weight();
			model.rightArm.xRot = model.leftArm.xRot = -1.25f - 1.15f * frame.windup() + .94f * frame.cut();
			model.rightArm.yRot = -.18f;
			model.leftArm.yRot = .18f;
			model.leftLeg.xRot = -.61f * frame.weight();
			return;
		}
		if (frame.jab() || frame.elbow()) {
			float prep = frame.windup();
			float hit = frame.weight() * (1 - .76f * prep);
			boolean elbow = frame.elbow();
			float side = elbow ? 1 : frame.direction();
			var lead = side > 0 ? model.rightArm : model.leftArm;
			var guard = side > 0 ? model.leftArm : model.rightArm;
			model.body.yRot = side * ((elbow ? .98f : .58f) * hit - .48f * prep);
			model.body.xRot = .26f * hit;
			lead.xRot = -1.09f - .49f * hit + model.head.xRot;
			lead.yRot = -side * (elbow ? .12f + 1.13f * frame.cut() : .35f - .28f * hit);
			lead.zRot = elbow ? -.74f * hit : 0;
			lead.z += 2.7f * prep - hit * (elbow ? 3.4f : 4.3f);
			guard.xRot = -1.2f + (elbow ? .46f : -.55f) * hit;
			guard.yRot = side * .48f;
			guard.z += hit * 2;
			model.leftLeg.xRot = side * .49f * hit;
			model.rightLeg.xRot = -model.leftLeg.xRot;
			return;
		}
		if (frame.kata()) {
			float side = frame.direction(), reach = frame.extension(), wind = frame.windup();
			var lead = side > 0 ? model.rightArm : model.leftArm;
			var trail = side > 0 ? model.leftArm : model.rightArm;
			model.body.xRot = .33f * reach;
			model.head.yRot = side * (.47f * reach - .96f * wind);
			lead.xRot = -.55f + wind * .7f - reach - .38f * frame.discharge();
			lead.yRot = side * (.57f * reach - 1.1f * wind);
			lead.z -= reach * 2.5f;
			trail.xRot = -.4f - wind * .5f + reach * 1.4f;
			trail.yRot = side * .77f * frame.weight();
			trail.zRot = side * .66f * reach;
			model.rightLeg.xRot = side * (.95f * reach - .33f * wind);
			model.leftLeg.xRot = -model.rightLeg.xRot;
			model.leftLeg.zRot = -.31f * frame.weight();
			model.rightLeg.zRot = .31f * frame.weight();
			return;
		}
		if (!frame.strike().isEmpty()) {
			float hit = frame.weight(), side = frame.direction();
			float sweep = (frame.cut() * 2 - 1) * side;
			boolean pole = frame.strike().equals("trident"), heavy = frame.strike().equals("sword");
			float twist = hit * sweep * (pole ? 1.05f : .74f);
			model.body.yRot = twist;
			model.body.xRot = hit * (pole ? .46f : .31f);
			model.head.yRot -= twist * .53f;
			model.rightArm.z += 4.6f * (float) Math.sin(twist);
			model.leftArm.z -= 4.6f * (float) Math.sin(twist);
			model.rightArm.xRot = -1.2f - .56f * frame.windup() + (frame.combo() == 2 ? 0 : sweep * .78f) - .48f * hit;
			model.rightArm.yRot = sweep * 1.36f - .15f;
			model.rightArm.zRot = -.39f * hit;
			model.leftArm.xRot = heavy || pole ? model.rightArm.xRot + .22f : -.48f + .4f * sweep;
			model.leftArm.yRot = heavy || pole ? model.rightArm.yRot + .92f : -.55f;
			if (frame.roll() >= 1) {
				float knee = pole ? (float) Math.sin(Math.PI * Math.min(frame.swing() * 2.35, 1)) : 0;
				model.leftLeg.xRot = -.68f * hit - knee * .9f;
				model.rightLeg.xRot = .78f * hit;
				model.leftLeg.zRot = -.22f * hit;
				model.rightLeg.zRot = .28f * hit;
			}
			if (frame.paired()) {
				model.leftArm.xRot = -1.33f + .63f * sweep;
				model.leftArm.yRot = -sweep * 1.1f;
				model.leftArm.zRot = .5f * hit;
			}
		}
		if (frame.drawBlade() > 0) {
			float t = frame.drawBlade();
			// Reach behind the right shoulder, then pull the blade forward into the cut.
			model.rightArm.xRot += ((frame.strike().equals("sword") ? -3.65f : .52f) - model.rightArm.xRot) * t;
			model.rightArm.yRot *= 1 - t;
			model.rightArm.zRot -= t * .62f;
			model.body.yRot += t * .38f;
		}
		if (frame.draw() > 0) {
			model.rightArm.xRot += 1.42f * frame.draw();
			model.leftArm.xRot += 1.33f * frame.draw();
			model.rightArm.zRot -= .42f * frame.draw();
			model.leftArm.zRot += .42f * frame.draw();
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
