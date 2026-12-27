package dev.g2xmc.combat;

/** Server rules and the small immutable snapshot shared with the HUD. */
public final class RecallRules {
	private RecallRules() {}

	public static double lossRate(double base, double penalty) {
		return Math.clamp(base * (1 + penalty), 0, 1);
	}

	public static boolean protectedSlot(int slot, int rank) {
		return slot >= 9 && slot < 9 + Math.clamp(rank, 0, 3);
	}

	public record Window(long start, int total, boolean held, long fallen) {
		public Window(long start, int total, boolean held) {
			this(start, total, held, start);
		}

		public int remaining(long now) {
			return held ? total : Math.clamp(total - (now - start), 0, total);
		}

		public int seconds(long now) {
			return (remaining(now) + 19) / 20;
		}
	}
}
