package dev.g2xmc.client;

import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The requested perspective stays unchanged when a wall forces a temporary eye view. */
public final class ShoulderCamera {
	private static boolean left;
	private static boolean tight;
	private static double distance;
	private static double offset;
	private static double convergence;
	private static long lastFrame;
	private static Entity owner;

	private ShoulderCamera() {}

	public static void swap() { left = !left; }
	public static boolean left() { return left; }
	public static boolean tight() { return tight && ClientCombat.isActive(); }
	public static boolean firstPerson() {
		return tight() || (Minecraft.getInstance().options.getCameraType().isFirstPerson()
				&& !MotionView.skillCamera());
	}

	public static void clear() {
		tight = false;
		owner = null;
		lastFrame = 0;
		distance = 0;
		offset = 0;
		convergence = 0;
	}

	// Clip the full diagonal (including shoulder offset), not just the vanilla rear ray.
	// Sample a small cube around the near plane to keep its corners out of thin walls.
	private static double clearFraction(Entity e, Vec3 eye, Vec3 delta) {
		double length = delta.length();
		if (length < 0.001) return 0;
		double free = length;
		for (int i = 0; i <= 8; i++) {
			Vec3 from = i == 8 ? eye : eye.add((i & 1) == 0 ? -.15 : .15,
					(i & 2) == 0 ? -.15 : .15, (i & 4) == 0 ? -.15 : .15);
			var hit = e.level().clip(new ClipContext(from, from.add(delta), ClipContext.Block.VISUAL,
					ClipContext.Fluid.NONE, e));
			if (hit.getType() != HitResult.Type.MISS) {
				free = Math.min(free, Math.max(0, hit.getLocation().distanceTo(from) - .05));
			}
		}
		return free / length;
	}

	public record Pose(Vec3 position, float yaw, float pitch) {}

	public static Pose resolve(Camera camera, Entity player) {
		Minecraft mc = Minecraft.getInstance();
		CameraType requested = mc.options.getCameraType();
		boolean skill = requested.isFirstPerson() && MotionView.skillCamera();
		if (player == null || player != mc.player || !CombatInput.managed(mc)
				|| (requested != CameraType.THIRD_PERSON_BACK && !skill)) {
			clear();
			return null;
		}
		long now = System.nanoTime();
		boolean reset = owner != player || lastFrame == 0;
		double step = reset ? 1 : 1 - Math.exp(-Math.min(.1, (now - lastFrame) * 1e-9) * 14);
		owner = player;
		lastFrame = now;
		Vec3 eye = camera.position();
		Vec3 look = new Vec3(camera.forwardVector());
		boolean downed = player.hasAttached(dev.g2xmc.combat.Downed.WINDOW);
		double desired = downed ? 3.25 : skill ? 3.45 : ClientCombat.isAiming() ? 1.42 : 2.85;
		double shoulder = downed ? 1.88 : .72;
		offset += ((left ? shoulder : -shoulder) - offset) * step;
		Vec3 side = new Vec3(camera.leftVector()).scale(offset);
		Vec3 back = look.scale(-desired).add(0, downed ? .62 : .12, 0);
		Vec3 delta = back.add(side);
		double free = clearFraction(player, eye, delta);
		// If just the shoulder is obstructed, centre the camera rather than passing through a corner.
		if (free < .8) {
			double middle = clearFraction(player, eye, back);
			if (middle > free + .08) {
				delta = back;
				offset = 0;
				free = middle;
			}
		}
		double allowed = desired * free;
		tight = allowed < (tight ? 1.05 : .78);
		if (tight) {
			convergence = 0;
			distance = 0;
			return new Pose(eye, camera.yRot(), camera.xRot());
		}
		distance = Math.min(allowed, Math.max(.78, distance + (desired - distance) * step));
		Vec3 pos = eye.add(delta.scale(distance / desired));
		// Converge the reticle on the eye ray; keep hit detection server-side at the player.
		var hit = player.level().clip(new ClipContext(eye, eye.add(look.scale(40)),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		// Smooth only the parallax correction at a foreground edge. Mouse angles and wall clipping stay immediate.
		double depth = eye.distanceTo(hit.getLocation());
		double inverseDepth = 1.0 / (distance + depth);
		convergence += (inverseDepth - convergence) * (convergence == 0 ? 1 : step);
		Vec3 aim = eye.add(look.scale(Math.max(0, 1.0 / convergence - distance))).subtract(pos);
		float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
		float pitch = (float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance()));
		return new Pose(pos, yaw, pitch);
	}
}
