package dev.g2xmc.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.g2xmc.config.ServerConfig;

/** One area, in units of an ordinary unsuppressed shot. Only fresh noise can trigger a wave. */
final class HordePressure {
	private double accumulated;
	private long lastSound;
	private long quietUntil;
	private double adaptation;
	private long adapted = -20;

	record State(double noise, long last, long until, double adaptation, long adapted) {
		static final State QUIET = new State(0, 0, 0, 0, -20);
		static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.DOUBLE.fieldOf("noise").forGetter(State::noise),
				Codec.LONG.fieldOf("last").forGetter(State::last),
				Codec.LONG.fieldOf("until").forGetter(State::until),
				Codec.doubleRange(-.50, .75).fieldOf("adaptation").forGetter(State::adaptation),
				Codec.LONG.fieldOf("adapted").forGetter(State::adapted)
		).apply(i, State::new));

		double tolerance(long now) {
			double decay = Math.max(0, now - adapted) / 12000.0;
			return Math.copySign(Math.max(0, Math.abs(adaptation) - decay), adaptation);
		}
	}

	HordePressure() {}

	HordePressure(State saved) {
		accumulated = saved.noise;
		lastSound = saved.last;
		quietUntil = saved.until;
		adaptation = saved.adaptation;
		adapted = saved.adapted;
	}

	State state() {
		return new State(accumulated, lastSound, quietUntil, adaptation, adapted);
	}

	// Nearest point on the chunk square. Crossing a border changes the weights continuously.
	static double weight(double x, double z, int cx, int cz) {
		double dx = Math.max(0, Math.abs(x - (cx * 16 + 8)) - 8);
		double dz = Math.max(0, Math.abs(z - (cz * 16 + 8)) - 8);
		double d2 = dx * dx + dz * dz;
		return d2 >= 1024 ? 0 : 64 / (64 + d2);
	}

	static double threshold(double base, State state, long now, boolean rain, boolean camp) {
		return base * Math.clamp(1 + state.tolerance(now) + (rain ? .35 : 0) + (camp ? .35 : 0), .5, 2);
	}

	/** Test the previous stimulus first. A quiet tick or an environmental change cannot call a raid. */
	boolean hear(long now, double noise, double threshold, int potential, boolean camp) {
		// Exposure has its own clock. Standing in a dark room must not erase habituation to sustained fire.
		boolean newSecond = now / 20 > lastSound / 20;
		decay(now, camp);
		boolean ready = now >= quietUntil && accumulated > threshold && potential > threshold;
		double gain = .5 + 1.8 * potential / (potential + 30.0);
		charge(now, noise * gain, threshold * (now < quietUntil ? 1 : 2));
		if (newSecond) {
			adaptation = Math.min(.75, state().tolerance(now) + .012 * Math.min(1, noise));
			adapted = now;
		}
		return ready;
	}

	void expose(long now, int dangers, boolean camp) {
		adaptation = Math.clamp(state().tolerance(now) + (camp ? .015 : 0) - .006 * dangers, -.5, .75);
		adapted = now;
	}

	void decay(long now, boolean camp) {
		accumulated = Math.max(0, accumulated - Math.max(0, now - lastSound) * (camp ? .03 : .01));
		lastSound = now;
	}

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
		decay(now, false);
		return charge(now, noise, threshold);
	}

	private boolean charge(long now, double noise, double threshold) {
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
		adaptation = 0;
		adapted = now;
	}

	double total() {
		return accumulated;
	}
}
