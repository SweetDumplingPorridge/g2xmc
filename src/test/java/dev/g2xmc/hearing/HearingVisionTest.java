package dev.g2xmc.hearing;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.world.phys.Vec3;

/** S6-2 (D101): pure horizontal FOV geometry for weak vision. */
class HearingVisionTest {
	private static final Vec3 ORIGIN = new Vec3(0.0, 64.0, 0.0);

	private static Vec3 atDegrees(double horizontalDegrees, double distance) {
		double radians = Math.toRadians(horizontalDegrees);
		// Yaw 0 looks along +Z; a clockwise offset from +Z by angle a is
		// (sin(a), 0, cos(a)).
		return new Vec3(Math.sin(radians) * distance, 64.0, Math.cos(radians) * distance);
	}

	@Test
	void fovDegreesIsTheTotalAngleAroundTheYaw() {
		assertTrue(HearingController.inFieldOfView(0.0, ORIGIN, atDegrees(0.0, 4.0), 70.0),
				"straight ahead must be inside a 70-degree total FOV");
		assertTrue(HearingController.inFieldOfView(0.0, ORIGIN, atDegrees(34.0, 4.0), 70.0),
				"34 degrees off centre is inside the +/-35 degree half-angle");
		assertFalse(HearingController.inFieldOfView(0.0, ORIGIN, atDegrees(36.0, 4.0), 70.0),
				"36 degrees off centre is outside the +/-35 degree half-angle");
		assertFalse(HearingController.inFieldOfView(0.0, ORIGIN, atDegrees(50.0, 4.0), 70.0),
				"70 is the total angle, not the half-angle: 50 degrees must be outside");
		assertTrue(HearingController.inFieldOfView(0.0, ORIGIN, atDegrees(50.0, 4.0), 140.0),
				"a 140-degree total FOV accepts 50 degrees off centre");
	}

	@Test
	void behindAndSidewaysDirectionsAreExcludedByTheDefaultFov() {
		assertFalse(HearingController.inFieldOfView(0.0, ORIGIN, new Vec3(0.0, 64.0, -4.0), 70.0),
				"a target directly behind must be outside the default FOV");
		assertFalse(HearingController.inFieldOfView(0.0, ORIGIN, new Vec3(4.0, 64.0, 0.0), 70.0),
				"a target 90 degrees to the side must be outside the default FOV");
		assertTrue(HearingController.inFieldOfView(90.0, ORIGIN, new Vec3(-4.0, 64.0, 0.0), 70.0),
				"yaw 90 faces -X, so a target at -X is straight ahead");
		assertFalse(HearingController.inFieldOfView(90.0, ORIGIN, new Vec3(4.0, 64.0, 0.0), 70.0),
				"yaw 90 faces away from +X");
	}

	@Test
	void edgeFovValuesBehaveAsDocumented() {
		assertTrue(HearingController.inFieldOfView(0.0, ORIGIN, new Vec3(0.0, 64.0, -4.0), 360.0),
				"360 degrees sees every horizontal direction");
		assertTrue(HearingController.inFieldOfView(123.0, ORIGIN, new Vec3(-4.0, 64.0, 0.0), 360.0),
				"360 degrees sees every horizontal direction from any yaw");
		assertTrue(HearingController.inFieldOfView(0.0, ORIGIN, new Vec3(0.0, 64.0, 4.0), 0.0),
				"0 degrees sees exactly straight ahead");
		assertFalse(HearingController.inFieldOfView(0.0, ORIGIN, new Vec3(0.5, 64.0, 4.0), 0.0),
				"0 degrees excludes anything off the exact forward ray");
		assertTrue(HearingController.inFieldOfView(45.0, ORIGIN, ORIGIN, 0.0),
				"an overlapping position has no horizontal direction and is treated as visible");
	}
}
