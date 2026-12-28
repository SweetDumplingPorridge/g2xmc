package dev.g2xmc.combat;

import dev.g2xmc.entity.G2Entities;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-side approximations of the visible anatomy, in body-local coordinates.
 * X and Z use one full width, Y goes from feet (0) to crown (1), +Z is forward. */
final class WeakPoints {
	private WeakPoints() {}

	record Zone(double x, double y, double z, double rx, double ry, double rz) {
		// First intersection of a finite segment with an ellipsoid; never extend past cover.
		double first(Vec3 from, Vec3 to) {
			double a = (from.x - x) / rx, b = (from.y - y) / ry, c = (from.z - z) / rz;
			double dx = (to.x - from.x) / rx, dy = (to.y - from.y) / ry, dz = (to.z - from.z) / rz;
			double outside = a*a + b*b + c*c - 1;
			if (outside <= 0) return 0;
			double length = dx*dx + dy*dy + dz*dz;
			double dot = a*dx + b*dy + c*dz;
			double disc = dot*dot - length*outside;
			if (dot >= 0 || disc < 0 || length < 1e-15) return Double.POSITIVE_INFINITY;
			double t = outside / (Math.sqrt(disc) - dot);
			return t <= 1 ? t : Double.POSITIVE_INFINITY;
		}
	}

	enum Shape {
		HUMANOID(new Zone(0, .87, 0, .40, .135, .40)),
		BLADE(new Zone(.035, .834, .235, .35, .137, .32)),
		ARCHER(new Zone(.04, .845, .14, .33, .133, .31)),
		STALKER(new Zone(.16, .885, .16, .30, .103, .32)),
		BRUTE(new Zone(.025, .735, .31, .208, .112, .216),
				new Zone(0, .59, -.04, .48, .216, .35)),
		LEAPER(new Zone(0, .46, .346, .168, .164, .16),
				new Zone(0, .52, -.07, .36, .305, .331)),
		BOMBER(new Zone(0, .46, .15, .366, .162, .36),
				new Zone(0, .48, -.21, .38, .30, .26));

		final Zone exposed, trunk;
		Shape(Zone exposed) { this(exposed, new Zone(0, .53, 0, .40, .213, .25)); }
		Shape(Zone exposed, Zone trunk) { this.exposed = exposed; this.trunk = trunk; }

		boolean hit(Vec3 entry, Vec3 exit) {
			return exposed.first(entry, exit) < trunk.first(entry, exit);
		}
	}

	static Shape shape(LivingEntity target) {
		var type = target.getType();
		if (type == G2Entities.NECROMORPH) return Shape.BLADE;
		if (type == G2Entities.NECROMORPH_BRUTE) return Shape.BRUTE;
		if (type == G2Entities.NECROMORPH_SKELETON) return Shape.ARCHER;
		if (type == G2Entities.NECROMORPH_ENDERMAN) return Shape.STALKER;
		if (type == G2Entities.NECROMORPH_CREEPER) return Shape.BOMBER;
		if (type == G2Entities.NECROMORPH_SPIDER) return Shape.LEAPER;
		if (type == EntityTypes.ZOMBIE || type == EntityTypes.SKELETON) return Shape.HUMANOID;
		return null;
	}

	static Vec3 local(AABB box, Vec3 p, double cos, double sin) {
		double x = p.x - (box.minX + box.maxX) * .5, z = p.z - (box.minZ + box.maxZ) * .5;
		return new Vec3((x*cos + z*sin) / box.getXsize(), (p.y - box.minY) / box.getYsize(),
				(z*cos - x*sin) / box.getZsize());
	}

	static boolean hit(LivingEntity target, Vec3 from, Vec3 end, Vec3 entry) {
		Shape shape = shape(target);
		if (shape == null) return CriticalHit.isWeakPoint(target, entry);
		AABB box = target.getBoundingBox();
		if (box.getXsize() <= 0 || box.getYsize() <= 0 || box.getZsize() <= 0) return false;
		Vec3 exit = box.contains(end) ? end : box.clip(end, from).orElse(entry);
		double yaw = Math.toRadians(target.yBodyRot), cos = Math.cos(yaw), sin = Math.sin(yaw);
		return shape.hit(local(box, entry, cos, sin), local(box, exit, cos, sin));
	}
}
