package dev.g2xmc.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.g2xmc.skill.AyaKit;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Client-only daylight flash cone for Aya's camera.
 *
 * <p>{@link #fire(Player, boolean)} samples the camera cone with client-side block
 * clipping and renders a short-lived translucent cone plus lit surface
 * patches. Nothing is placed, replaced, dropped or persisted, and no packet
 * is sent; the authoritative camera shot stays in {@code AyaKit} and
 * {@code WeaponActions}.
 */
public final class CameraFlash {
	private static final int DURATION_TICKS = 8;
	private static final int CONE_SEGMENTS = 24;
	private static final int RESOLUTION = 20;

	record Sample(Vec3 point, Direction face, float alpha) {
	}

	private record Flash(Level level, long startTick, long endTick, Vec3 apex, Vec3 axis, Vec3 right, Vec3 up,
			double range, double halfAngle, List<Sample> faces, Set<Integer> lit) {
	}

	private static final List<Flash> FLASHES = new ArrayList<>();
	private static boolean initialized;

	private CameraFlash() {
	}

	public static void init() {
		if (initialized) {
			return;
		}
		initialized = true;
		LevelRenderEvents.COLLECT_SUBMITS.register(context ->
				render(context.poseStack(), context.submitNodeCollector()));
	}

	public static void fire(Player shooter, boolean ultimate) {
		fire(shooter, ultimate, null);
	}

	static void fire(Player shooter, boolean ultimate, dev.g2xmc.net.AimPayload shot) {
		var lens = ultimate || shot == null ? null : shot.axes().muzzle(shooter.getEyePosition(),
				shooter.getYRot(), shooter.hasAttached(dev.g2xmc.combat.Downed.WINDOW), "camera", false);
		if (lens != null && !dev.g2xmc.combat.Hitscan.clearLens(shooter, lens)) return;
		fire(shooter, AyaKit.cameraRange(ultimate), AyaKit.cameraMinCos(), lens);
	}

	public static void fire(Player shooter, double range, double minCos) {
		fire(shooter, range, minCos, null);
	}

	private static void fire(Player shooter, double range, double minCos, dev.g2xmc.combat.HandheldAim.Muzzle lens) {
		if (shooter == null) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		Level level = minecraft.level;
		if (level == null || shooter.level() != level) {
			return;
		}
		if (!Double.isFinite(range) || range <= 0.0 || !Double.isFinite(minCos)) {
			return;
		}
		Vec3 axis = lens == null ? shooter.getLookAngle() : lens.forward();
		if (axis.lengthSqr() < 1.0E-8) {
			return;
		}
		axis = axis.normalize();
		Vec3 apex = lens == null ? shooter.getEyePosition() : lens.tip();
		Vec3 upHint = Math.abs(axis.y) > 0.999 ? new Vec3(0.0, 0.0, 1.0) : new Vec3(0.0, 1.0, 0.0);
		Vec3 right = axis.cross(upHint).normalize();
		Vec3 up = right.cross(axis).normalize();
		double halfAngle = Math.acos(Math.max(-1.0, Math.min(1.0, minCos)));
		List<Sample> faces = sampleFaces(level, shooter, apex, axis, right, up, range, halfAngle);
		Set<Integer> lit = new HashSet<>();
		for (Entity mob : level.getEntities(shooter, shooter.getBoundingBox().inflate(range))) {
			Vec3 to = mob.getEyePosition().subtract(apex);
			if (to.lengthSqr() <= range * range && to.normalize().dot(axis) >= minCos
					&& (lens == null ? shooter.hasLineOfSight(mob) : dev.g2xmc.combat.Hitscan.clear(shooter, apex, mob.getEyePosition()))) lit.add(mob.getId());
		}
		Vec3 centerEnd = apex.add(axis.scale(range));
		BlockHitResult centerHit = level.clip(new ClipContext(apex, centerEnd, ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, shooter));
		double reach = centerHit.getType() == HitResult.Type.BLOCK
				? Math.min(range, centerHit.getLocation().distanceTo(apex)) : range;
		long now = level.getGameTime();
		init();
		FLASHES.removeIf(flash -> flash.level() != level);
		FLASHES.add(new Flash(level, now, now + DURATION_TICKS, apex, axis, right, up, reach, halfAngle, faces, Set.copyOf(lit)));
	}

	public static int emittedLight(Entity entity) {
		int light = 0;
		for (Flash flash : FLASHES) {
			if (flash.level() == entity.level() && flash.lit().contains(entity.getId())) {
				long remaining = flash.endTick() - entity.level().getGameTime();
				light = Math.max(light, (int) Math.clamp(remaining * 3, 0, 15));
			}
		}
		return light;
	}

	/** Project a soft spot onto visible surfaces once per shutter, never across depth discontinuities. */
	static List<Sample> sampleFaces(Level level, Entity source, Vec3 apex, Vec3 axis, Vec3 right,
			Vec3 up, double range, double halfAngle) {
		return sampleFaces(level, source, apex, axis, right, up, range, halfAngle, RESOLUTION);
	}

	static List<Sample> sampleFaces(Level level, Entity source, Vec3 apex, Vec3 axis, Vec3 right,
			Vec3 up, double range, double halfAngle, int n) {
		Sample[][] grid = new Sample[n + 1][n + 1];
		double tangent = Math.tan(Math.min(1.5, halfAngle));
		List<Sample> faces = new ArrayList<>();
		for (int i = 0; i <= n; i++) {
			double u = 2.0 * i / n - 1;
			for (int j = 0; j <= n; j++) {
				double v = 2.0 * j / n - 1;
				double radial = u * u + v * v;
				if (radial > 1.15) continue;
				Vec3 ray = axis.add(right.scale(u * tangent)).add(up.scale(v * tangent)).normalize();
				BlockHitResult hit = level.clip(new ClipContext(apex, apex.add(ray.scale(range)),
						ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source));
				if (hit.getType() != HitResult.Type.BLOCK) continue;
				double d = hit.getLocation().distanceTo(apex);
				float alpha = (float) (.58 * Math.max(0, 1 - radial) * (1 - d / range));
				Sample a = new Sample(ray.scale(Math.max(0, d - .015)), hit.getDirection(), alpha);
				grid[i][j] = a;
				if (i == 0 || j == 0) continue;
				Sample b = grid[i - 1][j], c = grid[i - 1][j - 1], e = grid[i][j - 1];
				if (b == null || c == null || e == null || a.face != b.face || a.face != c.face || a.face != e.face) continue;
				var normal = a.face.getAxis();
				double plane = a.point.get(normal);
				if (Math.abs(plane - b.point.get(normal)) > .03 || Math.abs(plane - c.point.get(normal)) > .03
						|| Math.abs(plane - e.point.get(normal)) > .03) continue;
				faces.add(a);
				faces.add(b);
				faces.add(c);
				faces.add(e);
			}
		}
		return List.copyOf(faces);
	}

	public static void clear() {
		FLASHES.clear();
	}

	private static void render(PoseStack poseStack, SubmitNodeCollector collector) {
		Minecraft minecraft = Minecraft.getInstance();
		Level level = minecraft.level;
		if (level == null || FLASHES.isEmpty()) {
			return;
		}
		long now = level.getGameTime();
		FLASHES.removeIf(flash -> flash.level() != level || now >= flash.endTick());
		if (FLASHES.isEmpty()) {
			return;
		}
		Vec3 camera = minecraft.gameRenderer.mainCamera().position();
		for (Flash flash : FLASHES) {
			float life = (float) (flash.endTick() - flash.startTick());
			float fade = life <= 0.0f ? 0.0f
					: Math.max(0.0f, Math.min(1.0f, (float) (flash.endTick() - now) / life));
			if (fade <= 0.0f) {
				continue;
			}
			poseStack.pushPose();
			poseStack.translate(flash.apex().x - camera.x, flash.apex().y - camera.y,
					flash.apex().z - camera.z);
			collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(),
					(pose, buffer) -> draw(pose, buffer, flash, fade));
			poseStack.popPose();
		}
	}

	private static void draw(PoseStack.Pose pose, VertexConsumer buffer, Flash flash, float fade) {
		double cosHalf = Math.cos(flash.halfAngle());
		double sinHalf = Math.sin(flash.halfAngle());
		Vec3[] rim = new Vec3[CONE_SEGMENTS];
		for (int i = 0; i < CONE_SEGMENTS; i++) {
			double azimuth = (Math.PI * 2.0) * i / CONE_SEGMENTS;
			Vec3 radial = flash.right().scale(Math.cos(azimuth)).add(flash.up().scale(Math.sin(azimuth)));
			Vec3 direction = flash.axis().scale(cosHalf).add(radial.scale(sinHalf));
			rim[i] = direction.scale(flash.range());
		}
		float apexAlpha = 0.24f * fade;
		float rimAlpha = 0.03f * fade;
		for (int i = 0; i < CONE_SEGMENTS; i++) {
			coneTriangle(pose, buffer, rim[i], rim[(i + 1) % CONE_SEGMENTS], apexAlpha, rimAlpha);
		}
		for (Sample face : flash.faces()) {
			vertex(pose, buffer, face.point(), fade * face.alpha());
		}
	}

	static void coneTriangle(PoseStack.Pose pose, VertexConsumer buffer, Vec3 first, Vec3 second,
			float apexAlpha, float rimAlpha) {
		buffer.addVertex(pose, 0.0f, 0.0f, 0.0f).setColor(1.0f, 0.97f, 0.84f, apexAlpha);
		buffer.addVertex(pose, (float) first.x, (float) first.y, (float) first.z)
				.setColor(1.0f, 0.97f, 0.84f, rimAlpha);
		buffer.addVertex(pose, (float) second.x, (float) second.y, (float) second.z)
				.setColor(1.0f, 0.97f, 0.84f, rimAlpha);
		buffer.addVertex(pose, 0.0f, 0.0f, 0.0f).setColor(1.0f, 0.97f, 0.84f, apexAlpha);
	}

	static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 position, float alpha) {
		buffer.addVertex(pose, (float) position.x, (float) position.y, (float) position.z)
				.setColor(1.0f, 0.94f, 0.78f, alpha);
	}
}
