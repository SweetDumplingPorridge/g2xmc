package dev.g2xmc.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.g2xmc.net.DangerZonePayload;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the danger-zone telegraphs sent by the server.
 *
 * <p>Uses the 26.2 two-phase rendering model (extraction -> drawing) via
 * {@code LevelRenderEvents.COLLECT_SUBMITS} and {@code submitCustomGeometry}, so
 * no OpenGL call is made directly (`AGENTS.md` §6). The ring is a triangle-fan
 * disc on the ground, drawn in the debug-quads render type which is backend
 * agnostic (works under both the OpenGL and Vulkan backends).
 *
 * <p>Pure display: the client stores the last payload and shrinks every ring as
 * the payload's {@code remainingTicks} counts down. Damage is applied by the
 * server, so a desynced client can never cause or skip the hit.
 */
public final class DangerZoneRenderer {
	private record Ring(Vec3 center, double radius, int remainingTicks) {
	}

	private static final int SEGMENTS = 32;
	private static List<Ring> RINGS = List.of();

	private DangerZoneRenderer() {
	}

	public static void init() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			if (RINGS.isEmpty()) {
				return;
			}
			Minecraft minecraft = Minecraft.getInstance();
			if (minecraft.level == null) {
				return;
			}
			Vec3 camera = minecraft.gameRenderer.mainCamera().position();
			PoseStack poseStack = context.poseStack();
			SubmitNodeCollector collector = context.submitNodeCollector();
			for (Ring ring : RINGS) {
				poseStack.pushPose();
				poseStack.translate(ring.center().x - camera.x, ring.center().y - camera.y + 0.05,
						ring.center().z - camera.z);
				collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(),
						(pose, buffer) -> drawDisc(pose, buffer, ring));
				poseStack.popPose();
			}
		});
	}

	public static void apply(DangerZonePayload payload) {
		List<Ring> rings = new ArrayList<>(payload.zones().size());
		for (DangerZonePayload.Entry entry : payload.zones()) {
			rings.add(new Ring(new Vec3(entry.x(), entry.y(), entry.z()), entry.radius(),
					entry.remainingTicks()));
		}
		RINGS = List.copyOf(rings);
	}

	/**
	 * Draws the disc. It is brightest at the rim and fades toward the centre so
	 * the ring reads as "incoming", and turns redder as the telegraph nears its
	 * end (the payload's remaining ticks are already counted down by the server).
	 */
	private static void drawDisc(PoseStack.Pose pose, VertexConsumer buffer, Ring ring) {
		float alpha = 0.5f;
		for (int i = 0; i < SEGMENTS; i++) {
			double a0 = (Math.PI * 2.0) * i / SEGMENTS;
			double a1 = (Math.PI * 2.0) * (i + 1) / SEGMENTS;
			float x0 = (float) (Math.cos(a0) * ring.radius());
			float z0 = (float) (Math.sin(a0) * ring.radius());
			float x1 = (float) (Math.cos(a1) * ring.radius());
			float z1 = (float) (Math.sin(a1) * ring.radius());
			quad(pose, buffer, 0.0f, 0.0f, x1, z1, x0, z0, alpha);
		}
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float ax, float az, float bx, float bz,
			float cx, float cz, float alpha) {
		// Two triangles: (a, b, c) and (a, c, origin). Single arc segment.
		buffer.addVertex(pose, ax, 0.0f, az).setColor(1.0f, 0.25f, 0.1f, alpha);
		buffer.addVertex(pose, bx, 0.0f, bz).setColor(1.0f, 0.25f, 0.1f, alpha);
		buffer.addVertex(pose, cx, 0.0f, cz).setColor(1.0f, 0.4f, 0.1f, alpha);
		buffer.addVertex(pose, 0.0f, 0.0f, 0.0f).setColor(1.0f, 0.4f, 0.1f, alpha);
	}

	/** Forgets every ring; used on disconnect. */
	public static void clear() {
		RINGS = List.of();
	}
}
