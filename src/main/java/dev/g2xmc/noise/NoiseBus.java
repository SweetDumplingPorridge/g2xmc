package dev.g2xmc.noise;

import java.util.ArrayDeque;
import java.util.Deque;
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
 * <p><b>History.</b> Besides "the last emission", the bus remembers the most
 * recent {@link #HISTORY_LIMIT} emissions in arrival order (S5-2, D96) so a
 * single debug line is not the only evidence a noise happened. The window is
 * bounded on purpose: it is a readout, not a log, so its cost must not grow with
 * the age of the server. Eviction is FIFO — the oldest goes first, whatever its
 * loudness — because the question the history answers is "what happened just
 * now, in what order", not "what was the loudest thing today".
 *
 * <p><b>Lifetime.</b> The last snapshot, the history and the installed model are
 * server-scoped statics, so all three are dropped by {@link #clear()} from
 * {@code ServerState.reset} — including the model, so a test that installs one
 * cannot leak it into the next world or the next test.
 */
public final class NoiseBus {
	/**
	 * How many emissions the bus remembers.
	 *
	 * <p>32 is a fight's worth of noise — shots, reloads, a slam, a detonation —
	 * and small enough that {@code /g2 noise history} stays readable. It is a
	 * bound, not a tuning knob: raising it only changes how much the readout
	 * prints.
	 */
	public static final int HISTORY_LIMIT = 32;

	/**
	 * One remembered emission: the resolved snapshot plus when it happened.
	 *
	 * @param sequence a monotonic counter starting at {@code 0} after every
	 *                 {@link #clear()}. This — not the tick — is what orders the
	 *                 history and what a test asserts on: a GameTest level freezes
	 *                 {@code gameTime}, so the tick alone cannot tell two emissions
	 *                 in the same test apart.
	 * @param gameTime the level's {@code getGameTime()} at the moment of emission
	 * @param snapshot the resolved event, exactly what {@link NoiseBus#last()}
	 *                 reported when it was the newest
	 */
	public record HistoryEntry(long sequence, long gameTime, NoiseSnapshot snapshot) {
		public HistoryEntry {
			Objects.requireNonNull(snapshot, "a history entry needs the snapshot it remembers");
			if (sequence < 0L) {
				throw new IllegalArgumentException("a history sequence must be >= 0, was " + sequence);
			}
			if (gameTime < 0L) {
				throw new IllegalArgumentException("a history game time must be >= 0, was " + gameTime);
			}
		}
	}

	/**
	 * The model in force. Replaced through {@link #setModel} (a balancing pass, a
	 * test), never by an emitter.
	 */
	private static NoiseModel model = WeightedNoiseModel.DEFAULT;

	/** The last emission, or {@code null} when nothing has been emitted since the reset. */
	private static NoiseSnapshot last;

	/**
	 * Remembered emissions, oldest first.
	 *
	 * <p>A {@link Deque} so both ends are O(1): eviction takes from the head,
	 * emission appends to the tail. Every emitter runs on the logical server
	 * thread, so the deque needs no lock; readers get a copy from
	 * {@link #history()} rather than the deque itself.
	 */
	private static final Deque<HistoryEntry> history = new ArrayDeque<>();

	/** Next sequence number; reset by {@link #clear()} so a fresh server starts at 0. */
	private static long nextSequence;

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
		remember(level.getGameTime(), snapshot);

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

	/**
	 * Remembers one emission, evicting the oldest when the window is full.
	 *
	 * <p>Called from {@link #emit} before the particles and the retargeting: the
	 * record is the fact, the reaction is a consequence, so a failure in the
	 * reaction must not erase the evidence that the noise happened — the same
	 * order {@code last} already used.
	 */
	private static void remember(long gameTime, NoiseSnapshot snapshot) {
		history.addLast(new HistoryEntry(nextSequence++, gameTime, snapshot));
		while (history.size() > HISTORY_LIMIT) {
			history.removeFirst();
		}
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

	/**
	 * The remembered emissions, oldest first, as a read-only copy.
	 *
	 * <p>Never longer than {@link #HISTORY_LIMIT}, and empty exactly when
	 * {@link #last()} is empty: every emission is remembered, so the newest entry
	 * is always the last record. A copy rather than a view, so a caller that walks
	 * the list cannot be surprised by an emission landing mid-walk.
	 */
	public static List<HistoryEntry> history() {
		return List.copyOf(history);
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
	 * Drops the last-emission record and the history, and restores the default
	 * model.
	 *
	 * <p>Called from {@code ServerState.reset} so the debug readout cannot show a
	 * position from a previous run (D34: every static table needs an end-of-life
	 * statement) and so an installed model does not outlive the server either. The
	 * history goes with the last record: both describe the same emissions, so
	 * keeping one and dropping the other would let {@code /g2 noise history} list
	 * noises from a world that is already gone.
	 * Deliberately <b>not</b> called when a single player disconnects — this is one
	 * server-scoped record, not per-player state, so one player leaving must not
	 * wipe what the others' debug command reads.
	 *
	 * @return how many remembered emissions were dropped, so the shutdown log does
	 *         not claim it discarded something it never had. Because every emission
	 *         is remembered this is also {@code 1} where the pre-history contract
	 *         said {@code 1} and {@code 0} where it said {@code 0}.
	 */
	public static int clear() {
		int dropped = history.size();
		history.clear();
		nextSequence = 0L;
		last = null;
		model = WeightedNoiseModel.DEFAULT;
		return dropped;
	}
}
