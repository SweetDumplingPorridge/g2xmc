package dev.g2xmc.client.screen;

/** GUI units. The bottom row is the hotbar, but packets always use inventory indices. */
record BackpackLayout(int x, int y, int pitch, int width, int height, boolean side) {
	static BackpackLayout fit(int w, int h) {
		boolean side = w >= 336 && h >= 168;
		int pitch = side ? Math.min(30, Math.min((w - 138) / 9, (h - 72) / 4))
				: Math.min(24, Math.min((w - 20) / 9, (h - 79) / 4));
		pitch = Math.max(18, pitch);
		int width = side ? 9 * pitch + 126 : 9 * pitch + 16;
		int height = 4 * pitch + (side ? 60 : 75);
		return new BackpackLayout(Math.floorDiv(w - width, 2), Math.floorDiv(h - height, 2), pitch, width, height, side);
	}

	boolean fits() {
		return x >= 0 && y >= 0;
	}

	int cellX(int slot) {
		return x + 8 + slot % 9 * pitch;
	}

	int cellY(int slot) {
		int row = (slot / 9 + 3) % 4;
		return y + (side ? 32 : 22) + row * pitch + (row == 3 ? 5 : 0);
	}

	int slotAt(double mx, double my) {
		for (int slot = 0; slot < 36; slot++) {
			double dx = mx - cellX(slot);
			double dy = my - cellY(slot);
			if (dx >= 0 && dx < pitch - 1 && dy >= 0 && dy < pitch - 1) {
				return slot;
			}
		}
		return -1;
	}

	int actionX() {
		return side ? x + width - 103 : x + width - 68;
	}

	int actionY() {
		return y + height - (side ? 43 : 28);
	}

	boolean actionAt(double mx, double my) {
		return mx >= actionX() && mx < x + width - 8 && my >= actionY() && my < actionY() + 19;
	}
}
