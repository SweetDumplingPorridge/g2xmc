package dev.g2xmc.client;

import dev.g2xmc.combat.Hitscan;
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
	private static boolean tight, centred;
	private static double distance;
	private static double offset;
	private static int shotSide;
	private static long lastFrame;
	private static Entity owner;

	private ShoulderCamera() {}

	public static void swap() { left = !left; }
	public static boolean left() { return left; }
	public static int shotSide() { return firstPerson() ? 0 : shotSide; }
	public static boolean tight() { return tight && ClientCombat.isActive(); }
	public static boolean firstPerson() {
		return tight() || (Minecraft.getInstance().options.getCameraType().isFirstPerson()
				&& !MotionView.skillCamera());
	}

	public static void clear() {
		tight = centred = false;
		owner = null;
		lastFrame = 0;
		distance = 0;
		offset = 0;
		shotSide = 0;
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
		offset += ((left ? 127 : -127) - offset) * step;
		Vec3 back = look.scale(-desired);
		int proposed = (int) Math.round(offset);
		Vec3 delta = back.add(Hitscan.shoulderOffset(camera.yRot(), downed, proposed));
		double free = clearFraction(player, eye, delta);
		// If just the shoulder is obstructed, centre the camera rather than passing through a corner.
		// Probe the requested shoulder every frame. Never feed the fallback pose back
		// into the probe, or an unmoving wall repeatedly appears and disappears.
		if (free < (centred ? .90 : .80)) {
			double middle = clearFraction(player, eye, back);
			centred = middle > free + (centred ? .025 : .08);
			if (centred) {
				proposed = 0;
				free = middle;
			}
		} else centred = false;
		double allowed = desired * free;
		tight = allowed < (tight ? 1.05 : .78);
		if (tight) {
			shotSide = 0;
			distance = 0;
			return new Pose(eye, camera.yRot(), camera.xRot());
		}
		distance = Math.min(allowed, Math.max(.78, distance + (desired - distance) * step));
		// The server can reconstruct the reticle line without knowing camera distance or a client target.
		shotSide = (int) (proposed * (distance / desired));
		Vec3 pos = eye.subtract(look.scale(distance)).add(Hitscan.shoulderOffset(camera.yRot(), downed, shotSide));
		return new Pose(pos, camera.yRot(), camera.xRot());
	}
}
