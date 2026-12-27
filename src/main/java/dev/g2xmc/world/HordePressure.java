package dev.g2xmc.world;

import dev.g2xmc.config.ServerConfig;

/** One area, in units of an ordinary unsuppressed shot. Only fresh noise can trigger a wave. */
final class HordePressure {
	private double accumulated;
	private long lastSound;
	private long quietUntil;

	static double threshold(ServerConfig.Noise config, boolean night, int tier) {
		double factor = switch (tier) {
			case 0 -> 1;
			case 1 -> .65;
			case 2 -> .45;
			default -> .32;
		};
		return config.hordeThreshold() * factor * (night ? .30 : 1);
	}

	boolean add(long now, double noise, double threshold) {
		// Lose one shot per five quiet seconds, without a ticking task per area.
		accumulated = Math.max(0, accumulated - (now - lastSound) * .01);
		lastSound = now;
		if (now < quietUntil) {
			accumulated = Math.min(threshold * .25, accumulated + noise * .1);
			return false;
		}
		accumulated = Math.min(threshold, accumulated + noise);
		return accumulated >= threshold;
	}

	void trigger(long now, int cooldown) {
		accumulated = 0;
		quietUntil = now + cooldown;
	}

	double total() {
		return accumulated;
	}

	boolean expired(long now) {
		return now >= quietUntil && now - lastSound >= accumulated * 100;
	}
}
