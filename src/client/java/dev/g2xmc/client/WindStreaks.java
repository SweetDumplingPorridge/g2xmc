package dev.g2xmc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** The shoulder camera overtakes the world-space gusts in under two ticks.
 * Keep a few tapered streaks around the local avatar while the dash is moving. */
final class WindStreaks {
	private WindStreaks() {}

	static void init() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			if (!MotionView.skillCamera()) return;
			var mc = Minecraft.getInstance();
			var camera = mc.gameRenderer.mainCamera();
			if (mc.player == null || !camera.isDetached()) return;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
			var frame = MotionView.frame(mc.player.getId(), partial);
			if (frame == null || !frame.spinning()) return;
			var origin = mc.player.getPosition(partial).subtract(camera.position());
			var pose = context.poseStack();
			pose.pushPose();
			pose.translate(origin.x, origin.y + .94, origin.z);
			pose.mulPose(Axis.YP.rotationDegrees(-frame.dashYaw()));
			pose.mulPose(Axis.ZP.rotationDegrees(frame.spin()));
			context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.debugQuads(), WindStreaks::draw);
			pose.popPose();
		});
	}

	private static void draw(PoseStack.Pose pose, VertexConsumer buffer) {
		for (int strand = 0; strand < 7; strand++) {
			float phase = (float) (strand * Math.PI * 2 / 7);
			float length = 1.45f + .32f * (strand % 3);
			float thickness = strand % 2 == 0 ? .043f : .022f;
			for (int i = 0; i < 16; i++) {
				float t = i / 16f, next = (i + 1) / 16f;
				point(pose, buffer, phase, length, t, -thickness);
				point(pose, buffer, phase, length, t, thickness);
				point(pose, buffer, phase, length, next, thickness);
				point(pose, buffer, phase, length, next, -thickness);
			}
		}
	}

	private static void point(PoseStack.Pose pose, VertexConsumer out, float phase, float length, float t, float edge) {
		float taper = (float) Math.sin(t * Math.PI);
		float radius = .62f + t * .42f + edge * taper;
		float angle = phase - t * 1.95f;
		out.addVertex(pose, radius * (float) Math.cos(angle), radius * (float) Math.sin(angle), .36f - t * length)
				.setColor(.77f, .96f, 1f, .68f * taper);
	}
}
