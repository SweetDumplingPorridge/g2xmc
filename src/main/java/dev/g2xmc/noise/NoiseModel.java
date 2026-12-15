package dev.g2xmc.noise;

/**
 * Turns a {@link NoiseEvent} into the loudness and radius the rest of the mod
 * acts on: the debug readout, and the hearing box in {@link NoiseBus} that
 * decides which bodies hear an event. Since S6-2 ({@code DECISIONS D101}) the
 * radius no longer chooses a player target; it only bounds the
 * {@code 2r x r x 2r} hearing box.
 *
 * <p>This is the seam S4 was missing. Before S5 the conversion lived in
 * {@code NoiseBus.radius(loudness, kind)} — a static placeholder that a
 * suppressor could only influence by pre-multiplying its argument at the call
 * site, which made the event itself invisible. The model now owns the whole
 * conversion, so the emitters state facts and one replaceable object decides what
 * those facts mean.
 *
 * <h2>Contract</h2>
 * <ul>
 *   <li><b>Pure.</b> No world access, no static state, no mutation of the event:
 *       both methods may be called from a test with a hand-built event and again
 *       per emission on the server thread.</li>
 *   <li><b>Bounded.</b> Both results are finite and {@code >= 0}. An absurd input
 *       is the model's problem to bound, not the caller's: the emitters are not
 *       required to know a maximum. {@link NoiseBus} rejects a model that breaks
 *       this instead of letting a {@code NaN} radius decide who hears a shot.</li>
 *   <li><b>Total.</b> Every {@link NoiseKind} is handled; there is no "unknown,
 *       return 0" branch, because a kind with no rule is a bug (see
 *       {@link WeightedNoiseModel}).</li>
 * </ul>
 */
public interface NoiseModel {
	/**
	 * Final loudness of {@code event}: the number the model's radius is derived
	 * from and the number the debug readout prints.
	 */
	double loudness(NoiseEvent event);

	/** Final radius, in blocks, within which the noise is audible to the AI. */
	double radius(NoiseEvent event);
}
