package dev.g2xmc.noise;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import dev.g2xmc.G2xmc;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Necromorphs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The one entry every noise goes through (S5, {@code DECISIONS D94}).
 *
 * <p>An emitter builds a {@link NoiseEvent} — kind, position, dimension, source,
 * base loudness, attachment factor — and calls {@link #emit(ServerLevel, NoiseEvent)};
 * the bus resolves it with the installed {@link NoiseModel} and keeps the
 * resulting {@link NoiseSnapshot} as the read-only value the consumers use:
 * {@code /g2 noise} prints it and the targeting below reads its radius. No
 * emitter computes a radius, and no consumer reads a level to work out what the
 * last noise was.
 *
 * <p><b>The rule is unchanged; the set it ran on was not.</b> The targeting rule is
 * exactly the pre-S5 one: necromorphs in a box of {@code 2r x r x 2r} around the
 * noise are pointed at the nearest living player within {@code r}, measured from
 * the mob — the box is not a sphere, and the distance is not measured from the
 * blast. A gunshot's radius is bit-identical to before (see
 * {@link WeightedNoiseModel}), so the rule moves nothing that it did not move
 * before. What was broken is who it ran on: the old filter read the
 * {@code g2_infected} tag, which nothing in this repository ever wrote, so a
 * normal necromorph never matched, the loop body never executed, and emitting a
 * noise could not retarget anything at all — the loop was dead code (D95). Reading
 * the type instead is what makes the loop live for the first time; on top of that,
 * the two explosion emitters (a bomber detonation, a slam strike) now produce
 * noise where none was produced before, and that noise finally reaches a body.
 * D94 records the emitters, D95 the correction.
 *
 * <p><b>Who listens.</b> The set is {@link NecromorphMob} — the same predicate the
 * spawner cap, the conversion guard, the spawner block and the {@code /g2}
 * cleanup use — so every body type, variant, elite and boss listens, and a mob
 * spawned or converted by any path is covered without a second list to keep in
 * sync. A tag was deliberately not used: a string cannot fail to compile, and the
 * defect corrected here was exactly a tag that no code ever wrote. The nearest
 * player is then taken from the project's attack predicate
 * {@link Necromorphs#canAttack}, so a downed player is never chosen as a noise
 * target either (D83).
 *
 * <p><b>Lifetime.</b> The last snapshot and the installed model are server-scoped
 * statics, so both are dropped by {@link #clear()} from
 * {@code ServerState.reset} — including the model, so a test that installs one
 * cannot leak it into the next world or the next test.
 */
public final class NoiseBus {
	/**
	 * The model in force. Replaced through {@link #setModel} (a balancing pass, a
	 * test), never by an emitter.
	 */
	private static NoiseModel model = WeightedNoiseModel.DEFAULT;

	/** The last emission, or {@code null} when nothing has been emitted since the reset. */
	private static NoiseSnapshot last;

	private NoiseBus() {
	}

	/**
	 * Emits one noise: resolves it, records the snapshot, draws the debug
	 * particles and points nearby infected at the nearest player.
	 */
	public static void emit(ServerLevel level, NoiseEvent event) {
		Objects.requireNonNull(level, "a noise needs the level it happens in");
		Objects.requireNonNull(event, "a noise needs its event");
		NoiseSnapshot snapshot = resolve(event);
		last = snapshot;

		Vec3 position = event.position();
		if (level.getGameTime() % 4 == 0) {
			level.sendParticles(ParticleTypes.NOTE, position.x, position.y + 1.0, position.z,
					3, 0.2, 0.2, 0.2, 0.0);
		}

		double radius = snapshot.radius();
		AABB area = AABB.ofSize(position, radius * 2, radius, radius * 2);
		// The unified necromorph predicate (D95). The tag this used to read,
		// "g2_infected", is not applied by anything: Necromorphs.init adds
		// Necromorphs.TAG = "g2_necromorph", so the old filter matched no mob and the
		// retarget loop below was dead code.
		List<Mob> mobs = level.getEntitiesOfClass(Mob.class, area,
				mob -> mob.isAlive() && mob instanceof NecromorphMob);
		for (Mob mob : mobs) {
			// "Nearest to this mob", not "nearest to the blast": the rule predates S5
			// and D95 keeps it. canAttack is the project's attack predicate, so a
			// downed player is skipped here exactly as the AI selectors skip them
			// (D83).
			Player nearest = level.players().stream()
					.filter(Player::isAlive)
					.filter(Necromorphs::canAttack)
					.filter(p -> p.distanceToSqr(mob) <= radius * radius)
					.min((a, b) -> Double.compare(a.distanceToSqr(mob), b.distanceToSqr(mob)))
					.orElse(null);
			if (nearest != null && nearest.isAlive()) {
				mob.setTarget(nearest);
			}
		}
		G2xmc.LOGGER.debug("noise {} base={} x{}={} radius={} at {} in {} from {}", event.kind(),
				event.baseLoudness(), event.multiplier(), snapshot.loudness(), radius, position,
				event.dimension(), event.source().orElse(null));
	}

	/**
	 * Emits a noise that has no source entity of its own: ambient callers and the
	 * legacy call sites that predate the event (a melee swing's footstep, a skill
	 * whose owner did not matter yet). The value produced is a full event with
	 * factor {@code 1.0} and an empty source, so nothing bypasses the model.
	 */
	public static void emit(ServerLevel level, Vec3 position, NoiseKind kind, double loudness) {
		emit(level, NoiseEvent.of(level, kind, position, Optional.empty(), loudness,
				NoiseEvent.MAX_MULTIPLIER));
	}

	/**
	 * Final loudness and radius for {@code event} under the installed model.
	 *
	 * <p>Pure with respect to the bus: it reads the model and writes no state, so
	 * a test can assert the model's arithmetic without a level, and the GameTest
	 * counting model can prove an action emits exactly one event.
	 *
	 * @throws IllegalArgumentException when the model returns a non-finite or
	 *                                  negative value (see {@link NoiseSnapshot})
	 */
	public static NoiseSnapshot resolve(NoiseEvent event) {
		Objects.requireNonNull(event, "a noise needs its event");
		return new NoiseSnapshot(event, model.loudness(event), model.radius(event));
	}

	/** The installed model. */
	public static NoiseModel model() {
		return model;
	}

	/**
	 * Installs {@code replacement} and returns the previous model.
	 *
	 * @return the model that was in force, so a caller can restore it
	 */
	public static NoiseModel setModel(NoiseModel replacement) {
		Objects.requireNonNull(replacement, "a noise model is required");
		NoiseModel previous = model;
		model = replacement;
		return previous;
	}

	/** The last emission, or empty when nothing has been emitted since the reset. */
	public static Optional<NoiseSnapshot> last() {
		return Optional.ofNullable(last);
	}

	/** Position of the last emission; {@link Vec3#ZERO} when there is none. */
	public static Vec3 lastPosition() {
		return last == null ? Vec3.ZERO : last.event().position();
	}

	/** Radius of the last emission; {@code 0.0} when there is none. */
	public static double lastRadius() {
		return last == null ? 0.0 : last.radius();
	}

	/** Loudness of the last emission; {@code 0.0} when there is none. */
	public static double lastLoudness() {
		return last == null ? 0.0 : last.loudness();
	}

	/**
	 * Drops the last-emission record and restores the default model.
	 *
	 * <p>Called from {@code ServerState.reset} so the debug readout cannot show a
	 * position from a previous run (D34: every static table needs an end-of-life
	 * statement) and so an installed model does not outlive the server either.
	 * Deliberately <b>not</b> called when a single player disconnects — this is one
	 * server-scoped record, not per-player state, so one player leaving must not
	 * wipe what the others' debug command reads.
	 *
	 * @return 1 when a record was actually dropped, 0 when there was nothing to drop,
	 *         so the shutdown log does not claim it discarded something it never had
	 */
	public static int clear() {
		boolean had = last != null;
		last = null;
		model = WeightedNoiseModel.DEFAULT;
		return had ? 1 : 0;
	}
}
