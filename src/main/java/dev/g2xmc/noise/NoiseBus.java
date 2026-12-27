package dev.g2xmc.noise;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;

import dev.g2xmc.G2xmc;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.hearing.HearingController;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The one entry every noise goes through (S5, {@code DECISIONS D94}).
 *
 * <p>An emitter builds a {@link NoiseEvent} — kind, position, dimension, source,
 * base loudness, attachment factor — and calls {@link #emit(ServerLevel, NoiseEvent)};
 * the bus resolves it with the installed {@link NoiseModel} and keeps the
 * resulting {@link NoiseSnapshot} as the read-only value the consumers use:
 * {@code /g2 noise} prints it, and the hearing box below uses its radius to find
 * the bodies that hear the event. No
 * emitter computes a radius, and no consumer reads a level to work out what the
 * last noise was.
 *
 * <p><b>The hearing box is unchanged; the reaction is not.</b> The audible set is
 * still every {@link NecromorphMob} whose bounding box intersects
 * {@code AABB.ofSize(position, 2r, r, 2r)} — horizontal half-width {@code r},
 * vertical half-height {@code r / 2}, not a sphere and no extra line-of-sight
 * check (D95 geometry kept by S6-2, {@code DECISIONS D101}). What changed is what
 * a body does with it: a noise now feeds that body's hearing memory and alert
 * state machine with the <b>sound position</b>. It does <b>not</b> set
 * {@code mob.setTarget(nearestPlayer)} any more. D95's "nearest player" rule was
 * a placeholder response tied to a global event; S6-2 replaces it with
 * having the body investigate the source of the sound, without learning the
 * player's identity or live position from a sound. {@code COMBAT} targets only
 * come from weak vision confirmation or an existing target in
 * {@code HearingController}.
 *
 * <p><b>Who listens.</b> The set is {@link NecromorphMob} — the same predicate the
 * spawner cap, the conversion guard, the spawner block and the {@code /g2}
 * cleanup use — so every body type, variant, elite and boss listens, and a mob
 * spawned or converted by any path is covered without a second list to keep in
 * sync. A tag was deliberately not used: a string cannot fail to compile, and the
 * defect corrected by D95 was exactly a tag that no code ever wrote.
 *
 * <p><b>Who hears</b> (S6-1, D100). Every body inside that same box also
 * <em>remembers</em> the noise: {@link #lastHeard(Mob)} answers where, when,
 * what kind, how loud and with what radius. The memory is written for every mob
 * in the box whether or not a player is within reach, and since S6-2 it is also
 * handed to {@link HearingController#onHeard} so the body starts investigating
 * the sound source. Nothing here chooses a player or writes a target.
 *
 * <p><b>History.</b> Besides "the last emission", the bus remembers the most
 * recent {@link #HISTORY_LIMIT} emissions in arrival order (S5-2, D96) so a
 * single debug line is not the only evidence a noise happened. The window is
 * bounded on purpose: it is a readout, not a log, so its cost must not grow with
 * the age of the server. Eviction is FIFO — the oldest goes first, whatever its
 * loudness — because the question the history answers is "what happened just
 * now, in what order", not "what was the loudest thing today".
 *
 * <p><b>Lifetime.</b> The last snapshot, the history, the per-mob hearing memories,
 * the per-mob alert states and the installed model are server-scoped statics, so all
 * of them are dropped by {@link #clear()} from {@code ServerState.reset} — including
 * the model, so a test that installs one cannot leak it into the next world or the
 * next test.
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

	/**
	 * What each necromorph last heard (S6-1, D100).
	 *
	 * <p>A {@link WeakHashMap} on purpose: the memory belongs to the body, and a
	 * body that has been removed and dropped must not keep a table entry alive for
	 * the rest of the server's life. The key is the entity, whose
	 * {@code equals}/{@code hashCode} are its numeric id (26.2
	 * {@code Entity#equals}/{@code hashCode}, checked in the decompiled sources),
	 * and ids come from a monotonic counter, so two different bodies can never
	 * collapse into one entry. Written and read on the logical server thread only,
	 * like the rest of the bus, so it needs no lock.
	 */
	private static final Map<Mob, HearingMemory> hearing = new WeakHashMap<>();

	/** A horde heard the combined commotion. Give it one search clue, never a player target.
	 * Do not broadcast a second event: the response cannot contribute noise of its own. */
	public static void investigateHorde(Mob mob, HistoryEntry entry) {
		var snapshot = entry.snapshot();
		var memory = new HearingMemory(snapshot.event().position(), entry.gameTime(), entry.sequence(),
				snapshot.event().kind(), Math.max(snapshot.loudness(),
						dev.g2xmc.config.ServerConfig.current().hearing().loudnessSearching()), snapshot.radius());
		hearing.put(mob, memory);
		HearingController.onHeard(mob, memory, HearingController.currentTick());
	}

	/** Next sequence number; reset by {@link #clear()} so a fresh server starts at 0. */
	private static long nextSequence;

	private NoiseBus() {
	}

	/**
	 * Emits one noise: resolves it, records the snapshot, draws the debug
	 * particles, and feeds every body in the hearing box its memory and alert
	 * state. Never chooses a player or writes a target (S6-2, D101).
	 */
	public static void emit(ServerLevel level, NoiseEvent event) {
		Objects.requireNonNull(level, "a noise needs the level it happens in");
		Objects.requireNonNull(event, "a noise needs its event");
		NoiseSnapshot snapshot = resolve(event);
		var origin = net.minecraft.core.BlockPos.containing(event.position());
		if (level.hasChunkAt(origin) && level.isRainingAt(origin)) {
			snapshot = new NoiseSnapshot(event, snapshot.loudness(), snapshot.radius() * .75);
		}
		last = snapshot;
		HistoryEntry entry = remember(level.getGameTime(), snapshot);
		dev.g2xmc.world.NoiseHordes.hear(level, entry);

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
		// loop below was dead code.
		List<Mob> mobs = level.getEntitiesOfClass(Mob.class, area,
				mob -> mob.isAlive() && mob instanceof NecromorphMob);
		// The controller's logical tick is the arbitration clock for both the
		// accepted sound and the vision observation of the same controller tick
		// (S6-2 D101 rev2); in production it advances once per server tick.
		long now = HearingController.currentTick();
		for (Mob mob : mobs) {
			// Hearing first (S6-1, D100): the memory is written for every body in the
			// box, including bodies with no player in reach. S6-2 (D101) then hands that
			// memory to the alert state machine, which investigates the sound position.
			// No player is chosen here and no target is written: a sound does not teach
			// a body who or where the player is.
			HearingMemory memory = HearingMemory.of(entry.sequence(), entry.gameTime(), snapshot);
			hearing.put(mob, memory);
			HearingController.onHeard(mob, memory, now);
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
	 *
	 * @return the entry it added, so a hearing memory can carry the same sequence
	 *         number as the history entry for that emission instead of counting a
	 *         second time
	 */
	private static HistoryEntry remember(long gameTime, NoiseSnapshot snapshot) {
		HistoryEntry entry = new HistoryEntry(nextSequence++, gameTime, snapshot);
		history.addLast(entry);
		while (history.size() > HISTORY_LIMIT) {
			history.removeFirst();
		}
		return entry;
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

	/**
	 * The last noise {@code mob} heard, or empty when it has not heard one since
	 * the reset (S6-1, D100).
	 *
	 * <p>Read-only by construction: there is no setter, and a
	 * {@link HearingMemory} is immutable. "Heard" means the body was inside the
	 * bus's box for an emission — the same box the targeting rule uses, so a memory
	 * and a retarget can never disagree about whether a noise reached a body. An
	 * empty answer therefore means one of two things, and both are facts: no noise
	 * was emitted since the reset, or none of them reached this body.
	 *
	 * @param mob the body to ask about; must not be null
	 */
	public static Optional<HearingMemory> lastHeard(Mob mob) {
		Objects.requireNonNull(mob, "a hearing memory is looked up for one mob");
		return Optional.ofNullable(hearing.get(mob));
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
	 * Drops the last-emission record, the history and every mob's hearing memory,
	 * and restores the default model.
	 *
	 * <p>Called from {@code ServerState.reset} so the debug readout cannot show a
	 * position from a previous run (D34: every static table needs an end-of-life
	 * statement) and so an installed model does not outlive the server either. The
	 * history goes with the last record: both describe the same emissions, so
	 * keeping one and dropping the other would let {@code /g2 noise history} list
	 * noises from a world that is already gone. The hearing memories go with them
	 * (S6-1, D100) for a stronger reason than tidiness: a memory is a fact about a
	 * body in <em>this</em> world, and a stale one would let the next world's body
	 * start out believing it heard a shot in a world that no longer exists.
	 * Deliberately <b>not</b> called when a single player disconnects — this is one
	 * server-scoped record, not per-player state, so one player leaving must not
	 * wipe what the others' debug command reads.
	 *
	 * @return how many remembered emissions were dropped, so the shutdown log does
	 *         not claim it discarded something it never had. Because every emission
	 *         is remembered this is also {@code 1} where the pre-history contract
	 *         said {@code 1} and {@code 0} where it said {@code 0}. <b>The memories
	 *         are not counted</b>: one emission leaves one memory per body in the
	 *         box, so a count would say more about which mobs happened to be loaded
	 *         than about what was dropped, and a {@link WeakHashMap}'s size is not a
	 *         number a caller may reason about.
	 */
	public static int clear() {
		int dropped = history.size();
		history.clear();
		hearing.clear();
		dev.g2xmc.hearing.HearingController.clear();
		nextSequence = 0L;
		last = null;
		model = WeightedNoiseModel.DEFAULT;
		return dropped;
	}
}
