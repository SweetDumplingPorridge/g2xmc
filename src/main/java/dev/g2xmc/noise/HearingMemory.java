package dev.g2xmc.noise;

import java.util.Objects;

import net.minecraft.world.phys.Vec3;

/**
 * The last noise one necromorph heard (S6-1, {@code DECISIONS D100}).
 *
 * <p>This is the read-only half of the hearing model the design document asks for
 * in §5.5: the sensor writes {@code HEARD_POS} / {@code HEARD_INTENSITY} /
 * {@code LAST_HEARD_TICK}, and this record is where those three facts live. It is
 * a <b>memory</b>, not a decision: nothing here changes a target, a goal or a
 * state, so S6-1 can land before the alarm state machine (S6-2) exists and no
 * behaviour change hides behind "we added a field".
 *
 * <p><b>Why the fields are copied out of the snapshot instead of holding one.</b>
 * A {@link NoiseSnapshot} carries the whole event — kind, position, dimension,
 * source, base loudness, attachment factor — because that is what a debug readout
 * has to show. A mob's memory is a much smaller question: "where and when did I
 * last hear something, and how loud was it". Keeping the resolved numbers (not
 * the emitter's inputs) is what makes the memory a record of what that body
 * <em>heard</em> rather than of what somebody <em>did</em>; a later reader cannot
 * reach back through it and re-derive a different answer from a replacement
 * model.
 *
 * <p><b>{@code sequence} is the ordering key, not {@code gameTime}.</b> Both are
 * here for the same reason {@link NoiseBus.HistoryEntry} keeps both: a GameTest
 * level freezes {@code gameTime}, so two noises in one test would be
 * indistinguishable by tick alone, while {@code sequence} is monotonic within a
 * server lifetime. {@code sequence} is the bus's own counter — the memory of a
 * given emission and the {@code /g2 noise history} entry for that same emission
 * carry the same number, so "which noise does this mob remember" is checkable
 * against the history rather than by comparing timestamps.
 *
 * <p><b>Illegal values are refused, not clamped</b>, for the same reason
 * {@link NoiseEvent} does it: a negative or non-finite value can only come from a
 * broken caller, and a silent clamp would leave a memory nobody can explain. The
 * radius is validated too even though the audible answer mostly comes from
 * loudness — the radius is the box the bus actually used, so a memory that claims
 * a 20-block radius while the box was 2.4 blocks wide would be a lie about what
 * happened.
 *
 * @param position where the noise was emitted, in the level's coordinates
 * @param gameTime the level's {@code getGameTime()} when it was emitted
 * @param sequence the bus's emission counter value for that emission, {@code >= 0}
 * @param kind     what was heard
 * @param loudness the resolved loudness (after any attachment factor), {@code >= 0}
 * @param radius   the resolved radius, in blocks, {@code >= 0}
 */
public record HearingMemory(Vec3 position, long gameTime, long sequence, NoiseKind kind, double loudness,
		double radius) {
	public HearingMemory {
		Objects.requireNonNull(position, "a hearing memory needs the position it heard");
		Objects.requireNonNull(kind, "a hearing memory needs the kind it heard");
		if (!isFinite(position)) {
			throw new IllegalArgumentException("a heard position must be finite, was " + position);
		}
		if (gameTime < 0L) {
			throw new IllegalArgumentException("a hearing game time must be >= 0, was " + gameTime);
		}
		if (sequence < 0L) {
			throw new IllegalArgumentException("a hearing sequence must be >= 0, was " + sequence);
		}
		if (!Double.isFinite(loudness) || loudness < 0.0) {
			throw new IllegalArgumentException("a heard loudness must be finite and >= 0, was " + loudness);
		}
		if (!Double.isFinite(radius) || radius < 0.0) {
			throw new IllegalArgumentException("a heard radius must be finite and >= 0, was " + radius);
		}
	}

	/**
	 * The memory one emission leaves, built from the values the bus already
	 * resolved so the six fields cannot be transposed at the call site.
	 *
	 * <p>Package-private on purpose: outside this package the only way to obtain a
	 * memory is {@link NoiseBus#lastHeard}, so a reader can never fabricate one.
	 *
	 * @param sequence the bus's counter value for this emission
	 * @param gameTime the level's tick at emission
	 * @param snapshot the resolved event, exactly what {@link NoiseBus#last()}
	 *                 reports for it
	 */
	static HearingMemory of(long sequence, long gameTime, NoiseSnapshot snapshot) {
		Objects.requireNonNull(snapshot, "a hearing memory needs the snapshot it remembers");
		return new HearingMemory(snapshot.event().position(), gameTime, sequence, snapshot.kind(),
				snapshot.loudness(), snapshot.radius());
	}

	private static boolean isFinite(Vec3 position) {
		return Double.isFinite(position.x) && Double.isFinite(position.y) && Double.isFinite(position.z);
	}
}
