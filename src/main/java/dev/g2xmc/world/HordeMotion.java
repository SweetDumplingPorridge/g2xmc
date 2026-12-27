package dev.g2xmc.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.random.RandomGenerator;

/** A mobile share carries its own clock. Equal clocks move a whole footprint in lockstep. */
final class HordeMotion {
	static final int PERIOD = 160;
	static final int Q = 1 << 24;
	static final Step[] CARDINAL = { new Step(1, 0), new Step(0, -1), new Step(-1, 0), new Step(0, 1) };
	private static final Course[] COURSES = new Course[3600];

	record Step(int x, int z) {}
	private record Course(int shareZ, int interval, Step horizontal, Step vertical) {}

	static {
		for (int i = 0; i < COURSES.length; i++) {
			double x = Math.cos(Math.toRadians(i * .1)), z = -Math.sin(Math.toRadians(i * .1));
			double length = Math.abs(x) + Math.abs(z);
			COURSES[i] = new Course((int) Math.round(Q * Math.abs(z) / length),
					(int) Math.round(1024L * PERIOD / length),
					CARDINAL[x < 0 ? 2 : 0], CARDINAL[z < 0 ? 1 : 3]);
		}
	}

	record Pack(int mass, int angle, int phase, long due, int hold) {
		static final Pack NONE = new Pack(0, 0, 0, 0, 0);
		static final Codec<Pack> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.intRange(0, Integer.MAX_VALUE).fieldOf("mass").forGetter(Pack::mass),
				Codec.intRange(0, 3599).fieldOf("course").forGetter(Pack::angle),
				Codec.intRange(0, Q - 1).fieldOf("phase").forGetter(Pack::phase),
				Codec.LONG.fieldOf("due").forGetter(Pack::due),
				Codec.intRange(0, 3).fieldOf("hold").forGetter(Pack::hold)
		).apply(i, Pack::new));

		static Pack start(int mass, int angle, long now) {
			return new Pack(mass, angle, Q / 2, now * 1024 + COURSES[angle].interval, 0);
		}

		Pack withMass(int count) {
			return count == 0 ? NONE : new Pack(count, angle, phase, due, hold);
		}

		Step direction() {
			var course = COURSES[angle];
			return phase + course.shareZ >= Q ? course.vertical : course.horizontal;
		}

		Pack advance() {
			var course = COURSES[angle];
			return new Pack(mass, angle, (phase + course.shareZ) & (Q - 1), due + course.interval, Math.max(0, hold - 1));
		}

		// On waking up, do not replay hours of missed steps in the player's face.
		Pack advance(long now) {
			var next = advance();
			return next.due > now * 1024 ? next :
					new Pack(mass, angle, next.phase, now * 1024 + COURSES[angle].interval, next.hold);
		}

		Pack merge(Pack other) {
			return (mass >= other.mass ? this : other).withMass(mass + other.mass);
		}

		Pack branch(RandomGenerator random) {
			int turn = (angle + (random.nextBoolean() ? 900 : 2700)) % 3600;
			return new Pack((int) ((long) mass * (25 + random.nextInt(8)) / 100), turn, Q / 2, due, 3);
		}
	}
}
