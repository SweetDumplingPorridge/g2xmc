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
}
