package dev.g2xmc.combat;

/** GUI-unit layout for the combat backpack screen (moved to common for GameTest coverage, D148). */
public record BackpackLayout(int x, int y, int pitch, int width, int height, boolean side) {
	public static final int COMPACT_ROW_HEIGHT = 18;
	public static final int COMPACT_STATUS_HEIGHT = 11;
	public static final int COMPACT_MIN_X = 116;
	/** 18px emergency-treatment cell; a separate strip, not one of the 36 slots. */
	public static final int EMERGENCY_CELL = 18;
	private static final int COMPACT_ACTION_BOTTOM = 4;
	private static final int COMPACT_SIDE_BAR_GUARD = 4;

	public static BackpackLayout fit(int w, int h) {
		boolean side = w >= 336 && h >= 168;
		int pitch = side ? Math.min(30, Math.min((w - 138) / 9, (h - 72) / 4))
				: Math.min(24, Math.min((w - 20) / 9, (h - 79) / 4));
		pitch = Math.max(18, pitch);
		int width = side ? 9 * pitch + 126 : 9 * pitch + 16;
		int height = 4 * pitch + (side ? 60 : 75);
		return new BackpackLayout(Math.floorDiv(w - width, 2), Math.floorDiv(h - height, 2), pitch, width, height, side);
	}

	public boolean fits() {
		return x >= 0 && y >= 0;
	}

	public boolean compact() {
		return x < COMPACT_MIN_X;
	}

	public int cellX(int slot) {
		return x + 8 + slot % 9 * pitch;
	}

	public int cellY(int slot) {
		int row = (slot / 9 + 3) % 4;
		return y + (side ? 32 : 22) + row * pitch + (row == 3 ? (side ? 5 : 4) : 0);
	}

	public int slotAt(double mx, double my) {
		for (int slot = 0; slot < 36; slot++) {
			double dx = mx - cellX(slot);
			double dy = my - cellY(slot);
			if (dx >= 0 && dx < pitch - 1 && dy >= 0 && dy < pitch - 1) {
				return slot;
			}
		}
		return -1;
	}

	public int actionX() {
		return side ? x + width - 103 : x + width - 68;
	}

	public int actionY() {
		return y + height - (side ? 43 : 28);
	}

	public boolean actionAt(double mx, double my) {
		return mx >= actionX() && mx < x + width - 8 && my >= actionY() && my < actionY() + 19;
	}

	public int compactListX() {
		return side ? actionX() : x + 8;
	}

	public int compactListWidth() {
		return side ? x + width - 8 - compactListX() : width - 16;
	}

	public int compactListY() {
		return y + 20;
	}

	public int compactRows(int nearbyCount, boolean reserveStatus, boolean reserveEatingBar) {
		int status = reserveStatus ? COMPACT_STATUS_HEIGHT : 0;
		int guard = side && reserveEatingBar ? COMPACT_SIDE_BAR_GUARD : 0;
		int maxRows = Math.max(1, (actionY() - COMPACT_ACTION_BOTTOM - guard - status - compactListY())
				/ COMPACT_ROW_HEIGHT);
		return Math.min(nearbyCount, maxRows);
	}

	/** Bottom-left strip in the side layout; right of the action column otherwise. */
	public int emergencyCellX() {
		return side ? x + 8 : actionX() - 22;
	}

	/** Side: the free band under the 4th row. Non-side: the band above the action button. */
	public int emergencyCellY() {
		return side ? y + height - 21 : actionY() - 21;
	}

	/** Right edge of the strip label/progress text; only the side layout draws text. */
	public int emergencyTextRight() {
		return side ? x + 8 + Math.max(120, (width - 16) * 3 / 5) : emergencyCellX();
	}

	public boolean emergencyAt(double mx, double my) {
		int ex = emergencyCellX();
		int ey = emergencyCellY();
		return mx >= ex && mx < ex + EMERGENCY_CELL && my >= ey && my < ey + EMERGENCY_CELL;
	}
}
