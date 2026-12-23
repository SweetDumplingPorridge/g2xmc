package dev.g2xmc.hud;

/**
 * Pure geometry and visibility rules shared by the combat HUD, its vanilla
 * replacements and its layout tests. Kept free of client classes so it can be
 * exercised without bootstrapping Minecraft.
 */
public final class FieldHudLayout {
	public static final int MIN_WIDTH = 142;
	public static final int MIN_HEIGHT = 145;
	public static final int SPLIT_WIDTH = 310;
	public static final int WIDE_WIDTH = 900;
	public static final int WIDE_HEIGHT = 300;
	public static final int DIAL_MIN_WIDTH = 576;
	public static final int DIAL_MIN_HEIGHT = 160;
	public static final int COMPASS_TOP = 3;
	public static final int COMPASS_HEIGHT = 21;
	public static final int COMPASS_MAX_HALF_SPAN = 180;
	public static final int NARROW_COMPASS_MIN_HEIGHT = 169;

	private static final int MARGIN = 10;
	private static final int XP_BAR_MAX = 140;
	private static final int XP_LEVEL_RESERVE = 22;
	private static final int XP_GAP = 4;
	private static final int XP_MAX_GROUP = XP_BAR_MAX + XP_GAP + XP_LEVEL_RESERVE;

	private FieldHudLayout() {
	}

	public record Instrument(int shieldY, int lifeY, int lifeHeight, int staminaY, int staminaHeight,
			int hungerY, int hungerHeight, int bottom) {
	}

	public record Xp(int barX, int barY, int barWidth, int levelX, int levelY) {
		public int barRight() {
			return barX + barWidth;
		}

		public int right() {
			return levelX + XP_LEVEL_RESERVE;
		}

		public int bottom() {
			return Math.max(barY + 2, levelY + 9);
		}
	}

	public record Compass(int centerX, int halfSpan, int left, int right, int top, int tickY, int bottom) {
	}

	public static boolean canRender(int width, int height) {
		return width >= MIN_WIDTH && height >= MIN_HEIGHT;
	}

	public static boolean split(int width) {
		return width >= SPLIT_WIDTH;
	}

	public static boolean wide(int width, int height) {
		return width >= WIDE_WIDTH && height >= WIDE_HEIGHT;
	}

	public static boolean showDial(boolean firstPerson, int width, int height) {
		return firstPerson && width >= DIAL_MIN_WIDTH && height >= DIAL_MIN_HEIGHT;
	}

	public static boolean compassVisible(int width, int height) {
		if (!canRender(width, height)) {
			return false;
		}
		return split(width) || height >= NARROW_COMPASS_MIN_HEIGHT;
	}

	public static boolean combatApplies(boolean active, boolean managed, boolean alive, boolean spectator,
			boolean deathScreen) {
		return active && managed && alive && !spectator && !deathScreen;
	}

	/** Shared combat-overlay gate: active, managed, alive, not spectator/dead, with room. */
	public static boolean combatVisible(boolean active, boolean managed, boolean alive, boolean spectator,
			boolean deathScreen, boolean hideGui, int width, int height) {
		return combatApplies(active, managed, alive, spectator, deathScreen)
				&& !hideGui && canRender(width, height);
	}

	public static int gutter(int width, int height) {
		if (wide(width, height)) {
			return width / 20;
		}
		return split(width) ? 46 : 36;
	}

	public static int panelWidth(int width, int height) {
		if (wide(width, height)) {
			return Math.clamp(width * 31 / 100, 181, 274);
		}
		int gutter = gutter(width, height);
		return Math.min(202, split(width) ? width / 2 - 20 : width - MARGIN - gutter);
	}

	public static int panelX(int width, int height) {
		return Math.max(MARGIN, width - gutter(width, height) - panelWidth(width, height));
	}

	public static int panelY(int width, int height) {
		if (wide(width, height)) {
			return Math.min(height * 54 / 100, height - 103);
		}
		int reserved = compassVisible(width, height) ? COMPASS_TOP + COMPASS_HEIGHT + 2 : 0;
		if (split(width)) {
			return Math.max(Math.max(7, height - 137), reserved);
		}
		return Math.max(Math.max(26, height - 137), reserved + 25);
	}

	public static int dialBaseline(int width, int height) {
		return wide(width, height) ? height * 83 / 100 : height - 53;
	}

	public static int railX(int panelX, int panelWidth) {
		return panelX + (panelWidth >= 128 ? 42 : 34);
	}

	public static int railWidth(int panelX, int panelWidth) {
		return panelWidth - (railX(panelX, panelWidth) - panelX) - 1;
	}

	public static int drop(boolean wide) {
		return wide ? 16 : 5;
	}

	public static int slope(int offset, int width, int drop) {
		return width <= 0 ? 0 : offset * drop / width;
	}

	public static Instrument instrument(int railY, boolean wide, boolean shield) {
		int shieldY = shield ? railY + (wide ? 37 : 28) : -1;
		int lifeY = wide ? railY + (shield ? 51 : 32) : railY + (shield ? 45 : 24);
		int lifeHeight = wide ? 25 : 17;
		int staminaY = lifeY + lifeHeight + (wide ? 1 : 4);
		int staminaHeight = wide ? 9 : 8;
		int hungerY = staminaY + staminaHeight + (wide ? 1 : 3);
		int hungerHeight = wide ? 10 : 8;
		int bottom = hungerY + drop(wide) + hungerHeight;
		return new Instrument(shieldY, lifeY, lifeHeight, staminaY, staminaHeight,
				hungerY, hungerHeight, bottom);
	}

	/**
	 * Experience bar and vanilla level. Wide-enough screens place the row at the
	 * skill dial's lower edge; narrow screens move it under the instrument panel.
	 */
	public static Xp xp(int width, int height, int instrumentBottom) {
		int panelX = panelX(width, height);
		int panelWidth = panelWidth(width, height);
		if (width >= DIAL_MIN_WIDTH) {
			int center = width / 2;
			int barY = dialBaseline(width, height) + 4;
			int rightLimit = Math.min(width - MARGIN, panelX - 4);
			int maxHalf = Math.min(center - MARGIN, rightLimit - center);
			int group = Math.min(XP_MAX_GROUP, Math.max(48, maxHalf * 2));
			int barWidth = Math.max(24, group - XP_GAP - XP_LEVEL_RESERVE);
			int barX = center - (barWidth + XP_GAP + XP_LEVEL_RESERVE) / 2;
			return new Xp(barX, barY, barWidth, barX + barWidth + XP_GAP, barY - 4);
		}
		int group = Math.clamp(panelWidth - 12, 56, XP_MAX_GROUP);
		int barWidth = Math.max(24, group - XP_GAP - XP_LEVEL_RESERVE);
		int barX = panelX + (panelWidth - (barWidth + XP_GAP + XP_LEVEL_RESERVE)) / 2;
		int barY = instrumentBottom + 3;
		return new Xp(barX, barY, barWidth, barX + barWidth + XP_GAP, barY - 4);
	}

	public static Compass compass(int width, int height) {
		int center = width / 2;
		int halfSpan = Math.clamp(center - 14, 24, COMPASS_MAX_HALF_SPAN);
		int tickY = COMPASS_TOP + 13;
		return new Compass(center, halfSpan, center - halfSpan, center + halfSpan,
				COMPASS_TOP, tickY, COMPASS_TOP + COMPASS_HEIGHT);
	}

	public static double wrapDegrees(double degrees) {
		double d = degrees % 360.0;
		if (d >= 180.0) {
			d -= 360.0;
		}
		if (d < -180.0) {
			d += 360.0;
		}
		return d;
	}

	public static double bearingWorldYaw(double bearing) {
		return wrapDegrees(bearing - 180.0);
	}

	public static double relativeBearing(double bearing, double cameraYaw) {
		return wrapDegrees(bearingWorldYaw(bearing) - cameraYaw);
	}

	public static int compassX(int centerX, int halfSpan, double relativeDegrees) {
		double clamped = Math.clamp(relativeDegrees, -90.0, 90.0);
		return centerX + (int) Math.round(clamped * halfSpan / 90.0);
	}

	public static int verticalArrow(double pitchDirection) {
		if (pitchDirection > 0.5) {
			return 1;
		}
		if (pitchDirection < -0.5) {
			return -1;
		}
		return 0;
	}
}
