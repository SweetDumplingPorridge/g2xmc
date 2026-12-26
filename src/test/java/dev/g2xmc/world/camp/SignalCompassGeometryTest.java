package dev.g2xmc.world.camp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import dev.g2xmc.world.camp.SignalCompassGeometry.Direction;

class SignalCompassGeometryTest {
	@Test
	void directionUsesMinecraftCardinalConvention() {
		double px = 0.5;
		double pz = 0.5;
		assertEquals(Direction.NORTH, SignalCompassGeometry.direction(px, pz, 0, -10));
		assertEquals(Direction.NORTH_EAST, SignalCompassGeometry.direction(px, pz, 10, -10));
		assertEquals(Direction.EAST, SignalCompassGeometry.direction(px, pz, 10, 0));
		assertEquals(Direction.SOUTH_EAST, SignalCompassGeometry.direction(px, pz, 10, 10));
		assertEquals(Direction.SOUTH, SignalCompassGeometry.direction(px, pz, 0, 10));
		assertEquals(Direction.SOUTH_WEST, SignalCompassGeometry.direction(px, pz, -10, 10));
		assertEquals(Direction.WEST, SignalCompassGeometry.direction(px, pz, -10, 0));
		assertEquals(Direction.NORTH_WEST, SignalCompassGeometry.direction(px, pz, -10, -10));
		assertEquals(Direction.HERE, SignalCompassGeometry.direction(px, pz, 0, 0));
	}

	@Test
	void sectorBoundariesRoundToTheNearestCardinal() {
		assertEquals(Direction.NORTH, SignalCompassGeometry.direction(0.0, 0.0, 3, -10));
		assertEquals(Direction.NORTH_EAST, SignalCompassGeometry.direction(0.0, 0.0, 4, -10));
	}

	@Test
	void distanceIsRoundedHorizontalBlocksToTheTargetCentre() {
		assertEquals(5L, SignalCompassGeometry.distanceBlocks(0.5, 0.5, 3, 4));
		assertEquals(0L, SignalCompassGeometry.distanceBlocks(0.5, 0.5, 0, 0));
		assertEquals(2L, SignalCompassGeometry.distanceBlocks(0.5, 0.5, 2, 0));
	}
}
