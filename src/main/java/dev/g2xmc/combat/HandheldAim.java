package dev.g2xmc.combat;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.data.AttachmentRules;
import dev.g2xmc.data.GameplayData;
import net.minecraft.world.phys.Vec3;

/** Shared handling model. Only the logical tick advances the muzzle, never a draw call. */
public final class HandheldAim {
	private HandheldAim() {}

	public static int ergonomics(String model, WeaponAttachments parts, boolean ignoreSuppressor) {
		int e = GameplayData.weapon(model).mc().ergonomics();
		if (parts.isEmpty()) return e;
		for (var slot : AttachmentSlot.values()) {
			var id = parts.get(slot).orElse(null);
			if (id == null) continue;
			if (ignoreSuppressor && AttachmentEffects.isSuppressor(model, slot, id)) continue;
			if (id.equals(Attachments.SUPPRESSOR.id()) && slot == AttachmentSlot.MUZZLE) e -= 6;
			else if (id.equals(Attachments.SCOPE.id()) && slot == AttachmentSlot.OPTIC) e -= 4;
			else {
				int number = Attachments.originalNumber(id).orElse(-1);
				if (AttachmentRules.matches(model, slot, number)) e += GameplayData.attachmentErgonomics(number);
			}
		}
		return Math.clamp(e, 0, 100);
	}

	/** ItemInHandLayer advances 10/16 from the shoulder. The item display adds 2/16,
	 * then scales the authored distance from the model centre to the front face. */
	public static double barrel(String model) {
		double pixels = switch (model) {
			case "rf" -> 23.74;
			case "ar", "lmg" -> 22;
			case "shotgun" -> 20;
			case "smg" -> 11.8;
			case "camera" -> 7.05;
			case "revolve" -> 11.14;
			case "pistol_heavy" -> 8.99;
			default -> 6.52;
		};
		return (12 + pixels * .86) / 16;
	}

	public static double offset(String model) {
		return switch (model) {
			case "camera", "light_pistol", "light_pistol_open" -> .15;
			case "revolve" -> .29;
			default -> .24;
		};
	}

	public record Muzzle(Vec3 eye, Vec3 pivot, Vec3 tip, Vec3 forward) {}

	public record Axes(Vec3 right, Vec3 left) {
		public Muzzle muzzle(Vec3 eye, float yaw, boolean low, String model, boolean offHand) {
			Vec3 pivot = pivot(eye, yaw, low, model, offHand);
			Vec3 axis = offHand ? left : right;
			return new Muzzle(eye, pivot, pivot.add(axis.scale(barrel(model))), axis);
		}
	}

	private static Vec3 pivot(Vec3 eye, float yaw, boolean low, String model, boolean left) {
		Vec3 side = Vec3.directionFromRotation(0, yaw + 90).scale(offset(model) * (left ? -1 : 1));
		return eye.add(side).add(0, low ? -.10 : -.27, 0);
	}

	public static Axes advance(Axes last, Vec3 eye, float yaw, boolean low, String model, Vec3 goal, int e) {
		return advance(last, eye, yaw, low, model, goal, e, null);
	}

	/** Local prediction may use an authoritative pose to catch up, but a delayed shot
	 * receipt describes the past. Never pull the next reticle backward or spend two turns. */
	public static Axes advance(Axes last, Vec3 eye, float yaw, boolean low, String model, Vec3 goal, int e, Axes correction) {
		Vec3 right = goal.subtract(pivot(eye, yaw, low, model, false)).normalize();
		Vec3 left = goal.subtract(pivot(eye, yaw, low, model, true)).normalize();
		if (last == null) return new Axes(right, left);
		return new Axes(turn(last.right, right, e, correction == null ? null : correction.right),
				turn(last.left, left, e, correction == null || !"revolve".equals(model) ? null : correction.left));
	}

	private static Vec3 turn(Vec3 last, Vec3 target, int e, Vec3 correction) {
		if (target.lengthSqr() < .5) return last;
		var next = step(last, target, e);
		if (correction != null && correction.dot(target) > next.dot(target) + 1e-6
				&& last.dot(correction) >= Math.cos(Math.toRadians(degreesPerTick(e)))) return correction;
		return next;
	}

	public static double degreesPerTick(int e) {
		return 9 * Math.pow(2, Math.clamp(e, 0, 100) / 50.0);
	}

	/** Shortest spherical turn. Antipodes have no unique path, so both sides pick the same axis. */
	public static Vec3 step(Vec3 from, Vec3 to, int e) {
		double dot = Math.clamp(from.dot(to), -1.0, 1.0);
		double angle = Math.toDegrees(Math.acos(dot));
		double cap = degreesPerTick(e);
		double q = 1 - Math.clamp(e, 0, 100) / 100.0;
		double tail = angle * .8 * q * q;
		if (angle <= cap + 1e-9 && tail <= .1) return to;
		double step = Math.toRadians(Math.min(cap, angle - (tail <= .1 ? 0 : tail)));
		Vec3 tangent = to.subtract(from.scale(dot));
		if (tangent.lengthSqr() < 1e-8) {
			Vec3 axis = Math.abs(from.y) < .99 ? new Vec3(0,1,0) : new Vec3(1,0,0);
			tangent = axis.cross(from);
		}
		return from.scale(Math.cos(step)).add(tangent.normalize().scale(Math.sin(step))).normalize();
	}

	public record ScreenPoint(double x, double y, boolean outside) {}

	/** Camera-space coordinates. A point behind the viewer gives an edge cue, never a mirrored hit. */
	public static ScreenPoint project(double x, double y, double z, double width, double height, float verticalFov) {
		double cx = width * .5, cy = height * .5;
		double f = cy / Math.tan(Math.toRadians(Math.clamp(verticalFov, 1, 175)) * .5);
		if (z > 1e-4 && Math.abs(x*f) <= (cx-8)*z && Math.abs(y*f) <= (cy-8)*z)
			return new ScreenPoint(cx + x*f/z, cy + y*f/z, false);
		if (Math.abs(x) + Math.abs(y) < 1e-9) y = 1;
		double maxX = Math.max(1,cx-8), maxY = Math.max(1,cy-8);
		if (Math.abs(x)*maxY >= Math.abs(y)*maxX)
			return new ScreenPoint(cx + Math.copySign(maxX,x), cy + maxX*y/Math.abs(x), true);
		return new ScreenPoint(cx + maxY*x/Math.abs(y), cy + Math.copySign(maxY,y), true);
	}
}
