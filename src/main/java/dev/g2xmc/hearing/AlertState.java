package dev.g2xmc.hearing;

/**
 * The alert states of a necromorph (S6-2, {@code DECISIONS D101}).
 *
 * <p>{@link #SUSPICIOUS} and {@link #SEARCHING} both walk to an investigation
 * point, but they differ in how they were reached: {@code SUSPICIOUS} is a single
 * sub-searching loudness clue (or the first low clue in a repeat window), while
 * {@code SEARCHING} is a loud clue ({@code >= hearing.loudness.searching}) or the
 * repeat threshold reached inside the window. The distinction is observable in
 * the state itself and therefore in tests.
 */
public enum AlertState {
	/** Nothing heard or seen; normal patrol/vanilla goals run. */
	CALM,
	/** A quiet clue reached the low threshold; walks to the sound source. */
	SUSPICIOUS,
	/** Upgraded alert; searches the latest clue point (or last confirmed position). */
	SEARCHING,
	/** Weak vision confirmed a target; the only state that keeps a {@code setTarget}. */
	COMBAT,
	/** No new clue; walks back to the anchor before returning to {@link #CALM}. */
	RETURN
}
