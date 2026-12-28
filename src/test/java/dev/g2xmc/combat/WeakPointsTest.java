package dev.g2xmc.combat;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static dev.g2xmc.combat.WeakPoints.Shape.*;
import static org.junit.jupiter.api.Assertions.*;

final class WeakPointsTest {
	@Test void localPartsAndOcclusion() {
		for (var part : values()) {
			var exposed = part.exposed;
			var ahead = new Vec3(exposed.x(), exposed.y(), .5);
			var behind = new Vec3(exposed.x(), exposed.y(), -.5);
			assertTrue(part.hit(ahead, behind), part.name());
			assertFalse(part.hit(new Vec3(.49, .92, .5), new Vec3(.49, .92, -.5)), part.name());
			assertFalse(part.hit(new Vec3(0, .1, .5), new Vec3(0, .1, -.5)), part.name());
		}
		assertFalse(LEAPER.hit(new Vec3(0, .46, -.5), new Vec3(0, .46, .5)));
		assertFalse(BOMBER.hit(new Vec3(0, .46, -.5), new Vec3(0, .46, .5)));
		assertTrue(HUMANOID.hit(new Vec3(0, .85, -.5), new Vec3(0, .85, .5)));
		assertFalse(HUMANOID.hit(new Vec3(0, .85, .5), new Vec3(0, .85, .46)));
		assertFalse(HUMANOID.hit(new Vec3(0, .45, 0), new Vec3(0, 1, 0)));
		assertTrue(HUMANOID.hit(new Vec3(0, 1, 0), new Vec3(0, .45, 0)));
	}

	@Test void scaledBodyRotatesWithYaw() {
		var box = new AABB(1, 2, 3, 5, 6, 7);
		assertEquals(new Vec3(0, .75, .5), WeakPoints.local(box, new Vec3(1, 5, 5), 0, 1));
		assertEquals(new Vec3(0, .75, .5), WeakPoints.local(box, new Vec3(3, 5, 7), 1, 0));
	}
}
