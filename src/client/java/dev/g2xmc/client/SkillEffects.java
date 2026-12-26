package dev.g2xmc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.net.MotionCuePayload;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.ClipContext;

/** Transient geometry follows the accepted skill scene. No shots or hit testing originate here. */
final class SkillEffects {
	private SkillEffects() {}

	static void init() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			var mc = Minecraft.getInstance();
			if (mc.level == null || mc.player == null) return;
			var camera = mc.gameRenderer.mainCamera();
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
			for (var player : mc.level.players()) {
				if (player.isInvisibleTo(mc.player) || !player.isAlive()) continue;
				var frame = MotionView.frame(player.getId(), partial);
				if (frame == null) continue;
				var pose = context.poseStack();
				long now = mc.level.getGameTime();
				for (var vine : MotionView.vines(player.getId(), now)) {
					var offset = vine.center().subtract(camera.position());
					float age = now - vine.start() + partial;
					float size = (float) dev.g2xmc.skill.YukKit.vineRadius()
							* Math.clamp(Math.min(age / 5, (vine.ticks() - age) / 7), 0f, 1f);
					pose.pushPose();
					pose.translate(offset.x, offset.y, offset.z);
					context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.debugQuads(),
							(p, out) -> thicket(p, out, size));
					pose.popPose();
				}
				if (frame.photo() || frame.boosted() || frame.finishing() || frame.intro() < 1) {
					var center = player.getPosition(partial).subtract(camera.position());
					pose.pushPose();
					pose.translate(center.x, center.y, center.z);
					pose.mulPose(Axis.YP.rotationDegrees(-player.yBodyRot));
					context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.debugQuads(),
							(p, out) -> aura(p, out, frame));
					if (frame.photo() && frame.age() >= 18 && (player != mc.player || camera.isDetached())) {
						// The camera rises on its own next to the user's raised hand.
						var floating = new ItemStackRenderState();
						mc.getItemModelResolver().updateForLiving(floating, CombatHands.model("camera"),
								ItemDisplayContext.NONE, player);
						double lift = Math.clamp((frame.age() - 18) / 10, 0f, 1f);
						pose.translate(.89, .79 + lift * .71 + Math.sin(frame.age() * .25) * .07, .4 - frame.kick() * .12);
						pose.mulPose(Axis.YP.rotationDegrees(180));
						pose.scale(.42f, .42f, .42f);
						floating.submit(pose, context.submitNodeCollector(), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
					}
					pose.popPose();
				}
				if (!(frame.laser() || frame.sweep() || frame.suit())) continue;
				var origin = player.getPosition(partial).subtract(camera.position());
				if (frame.sweep() || (frame.suit() && (player != mc.player || camera.isDetached()))) {
					pose.pushPose();
					pose.translate(origin.x, origin.y + 1.32, origin.z);
					pose.mulPose(Axis.YP.rotationDegrees(-player.yBodyRot));
					if (frame.sweep()) {
						float radius = (float) GameplayData.skillSetting("ten.q.radius", 6);
						pose.mulPose(Axis.YP.rotationDegrees(frame.turn()));
						context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.debugQuads(),
								(p, out) -> sweep(p, out, frame.age(), radius));
					} else {
						context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.debugQuads(),
								(p, out) -> rig(p, out, frame.age()));
					}
					pose.popPose();
				}
				if (!frame.laser() && !(frame.suit() && frame.kick() > .08f)) continue;
				var eye = player.getEyePosition(partial);
				var look = player.getViewVector(partial);
				double range = frame.suit() ? GameplayData.skillSetting("yuk.ultimate.range", 100)
						: GameplayData.skillSetting("yuk.laser.range", 40);
				var end = mc.level.clip(new ClipContext(eye, eye.add(look.scale(range)),
						ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
				float length = (float) eye.distanceTo(end.getLocation());
				var start = eye.subtract(camera.position());
				pose.pushPose();
				pose.translate(start.x, start.y, start.z);
				pose.mulPose(Axis.YP.rotationDegrees(-player.getViewYRot(partial)));
				pose.mulPose(Axis.XP.rotationDegrees(player.getViewXRot(partial)));
				context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.debugQuads(),
						(p, out) -> cannon(p, out, frame, length));
				pose.popPose();
			}
		});
	}

	// Opposing muzzle flashes with a short fan of tapering white afterimages.
	private static final float[] RIB = {0, .69f, 1, .69f, 0, -.69f, -1, -.69f};
	private static final int[] STEM = {0xff568331, 0xff365b25, 0xff244521, 0xff142e18,
			0xff18371a, 0xff24441c, 0xff396927, 0xff4f7830};

	private static void thicket(PoseStack.Pose p, VertexConsumer out, float size) {
		for (int branch = 0; branch < 5; branch++) {
			double a = branch * Math.PI / 5;
			float dx = (float) Math.cos(a), dz = (float) Math.sin(a);
			float x = -dx * size, z = -dz * size, y = 0;
			for (int i = 1; i <= 10; i++) {
				float along = (i * .2f - 1) * size;
				float bend = (float) Math.sin(i * 1.25 + branch) * .2f * size;
				float u = dx * along + dz * bend, v = dz * along - dx * bend;
				float h = (float) Math.sin(i * Math.PI / 10) * (.43f + bend * .66f) * size;
				// Cross sections share vertices at each bend, like a ribbed cactus stem.
				float w = .092f * size;
				for (int face = 0; face < 8; face++) {
					int tint = STEM[face];
					float a0 = RIB[face] * w, b0 = RIB[(face + 2) % 8] * w;
					float a1 = RIB[(face + 1) % 8] * w, b1 = RIB[(face + 3) % 8] * w;
					out.addVertex(p, x + dz * a0, y + b0, z - dx * a0).setColor(tint);
					out.addVertex(p, u + dz * a0, h + b0, v - dx * a0).setColor(tint);
					out.addVertex(p, u + dz * a1, h + b1, v - dx * a1).setColor(tint);
					out.addVertex(p, x + dz * a1, y + b1, z - dx * a1).setColor(tint);
				}
				float spur = (i % 2 == 1 ? .16f : -.16f) * size;
				line(p, out, u, h + w * .69f, v, u + spur * dz, h + .21f * size, v - spur * dx,
						.035f * size, 0xebc977, 1);
				line(p, out, x, y + w, z, u, h + w, v, .018f * size, 0x86a848, 1);
				x = u;
				z = v;
				y = h;
			}
		}
	}

	private static void aura(PoseStack.Pose p, VertexConsumer out, MotionView.Frame f) {
		if (f.photo()) {
			float up = Math.clamp((f.age() - 16) / 12, 0f, 1f);
			if (up <= 0) return;
			for (int i = -3; i <= 3; i++) {
				float x = (float) Math.sin(i * .52) * .29f;
				float y = (float) Math.cos(i * .52) * .36f;
				line(p, out, -.36f, 2.12f, 0, -.36f + x * up, 2.12f + y * up, .05f, .065f, 0xff923f, up);
			}
			return;
		}
		boolean slam = f.finishing();
		float progress = Math.clamp(f.age() / Math.max(1, f.sceneTicks()), 0f, 1f);
		float r = slam ? .5f + 3.4f * progress : .92f;
		float fade = slam ? 1 - progress : .74f;
		for (int i = 0; i < 36; i++) {
			double a = i * Math.PI / 18 + (slam ? 0 : .07 * f.age());
			float x = (float) Math.cos(a), z = (float) Math.sin(a);
			float x1 = (float) Math.cos(a + .17), z1 = (float) Math.sin(a + .17);
			line(p, out, r * x, .05f, r * z, r * x1, .05f, r * z1, .04f, slam ? 0xe2efff : 0xffad39, fade);
			if (slam && i % 3 == 0) {
				line(p, out, 0, .09f, 0, x * r, .22f, z * r, .105f, 0xffffff, fade);
				float height = (i % 6 == 0 ? 2.7f : .8f) * fade;
				line(p, out, x * .76f, 0, z * .76f, x * 1.32f, height, z * 1.32f, .055f, 0xd5f6ff, .72f * fade);
			} else if (f.intro() < 1) {
				line(p, out, x, 1.25f + z, -.7f, x1, 1.25f + z1, -.7f, .068f, 0xffcf51, .94f);
				if (i % 6 == 0) line(p, out, x, 1.25f + z, -.7f, -x, 1.25f - z, -.7f, .03f, 0xff8c2e, .76f);
			}
		}
	}

	private static void sweep(PoseStack.Pose p, VertexConsumer out, float age, float radius) {
		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < 12; i++) {
				float a = .105f * i, c = (float) Math.cos(a) * side, s = (float) Math.sin(a) * side;
				float fade = 1 - i / 12f, reach = 1 + (radius - 1) * fade;
				float lift = side * .23f * (float) Math.sin(age * .82f - a);
				line(p, out, c * .96f, lift, s * .96f, c * reach, lift * reach, s * reach,
						.104f * fade, 0x9abaff, .23f * fade);
				line(p, out, c, lift, s, c * reach, lift * reach, s * reach,
						.042f * fade, 0xffffff, .98f * fade);
			}
		}
	}

	private static void cannon(PoseStack.Pose p, VertexConsumer out, MotionView.Frame frame, float length) {
		float power = frame.suit() ? frame.kick() : frame.power();
		float z = Math.min(1.13f, length);
		if (z < .16f) return;
		float pulse = power * (1 + .075f * (float) Math.sin(frame.age() * 2.8));
		int glow = frame.suit() ? 0xffae2e : 0xff251b;
		if (frame.suit() || frame.scene().equals(MotionCuePayload.BEAM)) {
			line(p, out, 0, -.2f, z, 0, 0, length, pulse * .47f, glow, .35f);
			line(p, out, 0, -.2f, z, 0, 0, length, pulse * .29f, 0xff6637, .78f);
			line(p, out, 0, -.2f, z, 0, 0, length, pulse * .185f, 0xfff3ce, 1);
		}
		for (int i = 0; i < 24; i++) {
			double a = i * Math.PI / 12 + Math.PI / 4 + (frame.scene().equals(MotionCuePayload.CHARGE)
					? (1 - power) * 4 : .06 * Math.sin(frame.age() * .18));
			float c = (float) Math.cos(a), s = (float) Math.sin(a);
			float r = pulse * (i % 6 == 0 ? 1.32f : .38f + (i % 4) * .064f);
			if (!frame.suit() && frame.scene().equals(MotionCuePayload.CHARGE)) {
				// Two spirals draw inward while the character braces.
				for (int side = -1; side <= 1; side += 2) {
					double b = a + i * .27;
					float r0 = (1.68f - i * .048f) * (1.1f - .46f * power);
					float y = -1.31f + i * .084f;
					line(p, out, side * r0 * (float) Math.cos(b), y, .15f + r0 * (float) Math.sin(b),
							side * r0 * (float) Math.cos(b + .54), y + .09f, .15f + r0 * (float) Math.sin(b + .54),
							.08f, 0xff5129, .83f);
				}
			}
			line(p, out, 0, -.2f, z, c * r, s * r - .2f, z, .12f * pulse, glow, .55f);
			line(p, out, 0, -.2f, z, c * r, s * r - .2f, z, .045f * pulse, 0xffefc4, .95f);
		}
	}

	private static void rig(PoseStack.Pose p, VertexConsumer out, float age) {
		float open = Math.min(age / 7, 1);
		for (int side = -1; side <= 1; side += 2) {
			float x = side * .23f, tip = side * (.24f + open * .47f);
			line(p, out, x, -.56f, -.22f, x, .34f, -.29f, .175f, 0x283141, 1);
			line(p, out, x, -.53f, -.24f, tip, .48f, -.41f, .145f, 0xa9b6ba, 1);
			line(p, out, x, -.46f, -.27f, tip, .42f, -.44f, .052f, 0x9af84e, 1);
			line(p, out, tip, .38f, -.39f, tip, .35f, .56f, .13f, 0x343745, 1);
		}
	}

	// Intersecting ribbons keep the line readable from above and from the side.
	private static void line(PoseStack.Pose p, VertexConsumer out, float x, float y, float z,
			float x1, float y1, float z1, float w, int rgb, float alpha) {
		int tint = (Math.round(255 * alpha) << 24) | rgb;
		for (int i = 0; i < 3; i++) {
			float a = i == 0 ? w : 0, b = i == 1 ? w : 0, c = i == 2 ? w : 0;
			out.addVertex(p, x - a, y - b, z - c).setColor(tint);
			out.addVertex(p, x + a, y + b, z + c).setColor(tint);
			out.addVertex(p, x1 + a * .52f, y1 + b * .52f, z1 + c * .52f).setColor(tint);
			out.addVertex(p, x1 - a * .52f, y1 - b * .52f, z1 - c * .52f).setColor(tint);
		}
	}
}
