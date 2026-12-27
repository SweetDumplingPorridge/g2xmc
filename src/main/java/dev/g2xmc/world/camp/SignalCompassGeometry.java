package dev.g2xmc.world.camp;

/** Horizontal compass direction and distance helpers shared by the client HUD and tooltip. */
public final class SignalCompassGeometry {
	public enum Direction {
		NORTH("北"),
		NORTH_EAST("东北"),
		EAST("东"),
		SOUTH_EAST("东南"),
		SOUTH("南"),
		SOUTH_WEST("西南"),
		WEST("西"),
		NORTH_WEST("西北"),
		HERE("此处");

		private final String label;

		Direction(String label) {
			this.label = label;
		}

		public String label() {
			return label;
		}
	}

	private SignalCompassGeometry() {
	}

	/**
	 * Eight-way cardinal direction in Minecraft's convention (north is -Z, east is +X).
	 */
	public static Direction direction(double playerX, double playerZ, int targetX, int targetZ) {
		double dx = (targetX + 0.5) - playerX;
		double dz = (targetZ + 0.5) - playerZ;
		if (Math.abs(dx) < 1.0E-9 && Math.abs(dz) < 1.0E-9) {
			return Direction.HERE;
		}
		double degrees = Math.toDegrees(Math.atan2(dx, -dz));
		int sector = Math.floorMod((int) Math.floor((degrees + 22.5) / 45.0), 8);
		return switch (sector) {
			case 0 -> Direction.NORTH;
			case 1 -> Direction.NORTH_EAST;
			case 2 -> Direction.EAST;
			case 3 -> Direction.SOUTH_EAST;
			case 4 -> Direction.SOUTH;
			case 5 -> Direction.SOUTH_WEST;
			case 6 -> Direction.WEST;
			default -> Direction.NORTH_WEST;
		};
	}

	public static long distanceBlocks(double playerX, double playerZ, int targetX, int targetZ) {
		double dx = (targetX + 0.5) - playerX;
		double dz = (targetZ + 0.5) - playerZ;
		return Math.max(0L, Math.round(Math.hypot(dx, dz)));
	}
}
