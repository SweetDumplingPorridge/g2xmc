package dev.g2xmc.player;

/** Screen-independent size gate for the disassembly workstation panel (WP1 #150). */
public final class DisassemblyLayout {
	public static final int PANEL_W = 212;
	public static final int PANEL_H = 168;
	/** Combined space on opposite sides (four pixels each). */
	public static final int PANEL_MARGIN = 8;

	private DisassemblyLayout() {
	}

	public static boolean fitsPanel(int width, int height) {
		return width >= PANEL_W + PANEL_MARGIN && height >= PANEL_H + PANEL_MARGIN;
	}
}
