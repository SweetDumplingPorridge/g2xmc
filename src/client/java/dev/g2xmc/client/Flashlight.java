package dev.g2xmc.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Client-only sustained flashlight. Samples the view cone on the client tick
 * (at most once per tick, when the view changes or every ten ticks) and renders
 * cached lit surface patches plus a translucent beam. No block, server light or
 * saved data is touched and no packet is sent.
 */
public final class Flashlight {
	private static final double RANGE = 16.0;
	private static final double HALF_ANGLE = Math.toRadians(13.0);
	private static final double MIN_COS = Math.cos(HALF_ANGLE);
	private static final int RESOLUTION = 12;
	private static final int CONE_SEGMENTS = 16;
	private static final long MAX_AGE_TICKS = 10L;
	private static final double MOVE_SQR = 0.04;
	private static final double TURN_COS = Math.cos(Math.toRadians(1.5));
	private static final float APEX_ALPHA = 0.10f;
	private static final float RIM_ALPHA = 0.012f;
	private static final float FACE_ALPHA = 0.72f;

	private record Snapshot(Level level, Vec3 apex, Vec3 axis, Vec3 right, Vec3 up, double reach,
			List<CameraFlash.Sample> faces, Map<Integer, Integer> lit) {
	}

	private static volatile Snapshot snapshot;
	private static volatile boolean enabled;
	private static boolean initialized;
	private static long lastSampleTick = Long.MIN_VALUE;

	private Flashlight() {
	}

	public static void init() {
		if (initialized) {
			return;
		}
		initialized = true;
		ClientTickEvents.END_CLIENT_TICK.register(Flashlight::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(context ->
				render(context.poseStack(), context.submitNodeCollector()));
	}

	public static void toggle(Player player) {
		if (player == null || !player.isAlive() || player.isSpectator()) {
			return;
		}
		setEnabled(!enabled);
	}

	public static void setEnabled(boolean value) {
		enabled = value;
		if (!value) {
			snapshot = null;
		}
	}

	public static boolean isEnabled() {
		return enabled;
	}

	public static void clear() {
		enabled = false;
		snapshot = null;
		lastSampleTick = Long.MIN_VALUE;
	}

	public static int emittedLight(Entity entity) {
		Snapshot current = snapshot;
		if (!enabled || current == null || entity == null || entity.level() != current.level()) {
			return 0;
		}
		return current.lit().getOrDefault(entity.getId(), 0);
	}

	private static void tick(Minecraft client) {
		if (!enabled) {
			snapshot = null;
			return;
		}
		Player player = client.player;
		Level level = client.level;
		if (player == null || level == null || !player.isAlive() || player.isSpectator() || !ClientCombat.isActive()) {
			clear();
			return;
		}
		Vec3 axis = player.getLookAngle();
		if (axis.lengthSqr() < 1.0E-8) {
			return;
		}
		axis = axis.normalize();
		Vec3 apex = player.getEyePosition();
		Snapshot current = snapshot;
		long now = level.getGameTime();
		if (current != null && current.level() == level && lastSampleTick == now) {
			return;
		}
		if (current != null && current.level() == level && now - lastSampleTick < MAX_AGE_TICKS
				&& current.apex().distanceToSqr(apex) < MOVE_SQR
				&& current.axis().dot(axis) > TURN_COS) {
			return;
		}
		lastSampleTick = now;
		snapshot = sample(player, level, apex, axis);
	}

	private static Snapshot sample(Player player, Level level, Vec3 apex, Vec3 axis) {
		Vec3 upHint = Math.abs(axis.y) > 0.999 ? new Vec3(0.0, 0.0, 1.0) : new Vec3(0.0, 1.0, 0.0);
		Vec3 right = axis.cross(upHint).normalize();
		Vec3 up = right.cross(axis).normalize();
		BlockHitResult centerHit = level.clip(new ClipContext(apex, apex.add(axis.scale(RANGE)),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		double reach = centerHit.getType() == HitResult.Type.BLOCK
				? Math.min(RANGE, centerHit.getLocation().distanceTo(apex)) : RANGE;
		List<CameraFlash.Sample> faces = CameraFlash.sampleFaces(level, player, apex, axis, right, up, RANGE,
				HALF_ANGLE, RESOLUTION);
		Map<Integer, Integer> lit = new HashMap<>();
		for (Entity entity : level.getEntities(player, player.getBoundingBox().inflate(RANGE))) {
			Vec3 to = entity.getEyePosition().subtract(apex);
			double distanceSqr = to.lengthSqr();
			if (distanceSqr > RANGE * RANGE || distanceSqr < 1.0E-6) {
				continue;
			}
			double distance = Math.sqrt(distanceSqr);
			if (to.scale(1.0 / distance).dot(axis) < MIN_COS || !player.hasLineOfSight(entity)) {
				continue;
			}
			lit.put(entity.getId(), (int) Math.clamp(Math.round(15.0 - 8.0 * distance / RANGE), 4, 15));
		}
		return new Snapshot(level, apex, axis, right, up, reach, faces, Map.copyOf(lit));
	}

	private static void render(PoseStack poseStack, SubmitNodeCollector collector) {
		Minecraft minecraft = Minecraft.getInstance();
		Level level = minecraft.level;
		Snapshot current = snapshot;
		if (!enabled || current == null || level == null || current.level() != level) {
			return;
		}
		Vec3 camera = minecraft.gameRenderer.mainCamera().position();
		poseStack.pushPose();
		poseStack.translate(current.apex().x - camera.x, current.apex().y - camera.y,
				current.apex().z - camera.z);
		collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(),
				(pose, buffer) -> draw(pose, buffer, current));
		poseStack.popPose();
	}

	private static void draw(PoseStack.Pose pose, VertexConsumer buffer, Snapshot light) {
		double sinHalf = Math.sin(HALF_ANGLE);
		Vec3[] rim = new Vec3[CONE_SEGMENTS];
		for (int i = 0; i < CONE_SEGMENTS; i++) {
			double azimuth = (Math.PI * 2.0) * i / CONE_SEGMENTS;
			Vec3 radial = light.right().scale(Math.cos(azimuth)).add(light.up().scale(Math.sin(azimuth)));
			Vec3 direction = light.axis().scale(MIN_COS).add(radial.scale(sinHalf));
			rim[i] = direction.scale(light.reach());
		}
		for (int i = 0; i < CONE_SEGMENTS; i++) {
			CameraFlash.coneTriangle(pose, buffer, rim[i], rim[(i + 1) % CONE_SEGMENTS], APEX_ALPHA, RIM_ALPHA);
		}
		for (CameraFlash.Sample face : light.faces()) {
			CameraFlash.vertex(pose, buffer, face.point(), FACE_ALPHA * face.alpha());
		}
	}
}
