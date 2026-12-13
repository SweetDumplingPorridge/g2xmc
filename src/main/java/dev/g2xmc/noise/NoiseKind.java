package dev.g2xmc.noise;

/**
 * Categories of noise an action can produce.
 *
 * <p>The kind is <b>input</b>, not behaviour: it carries no weight of its own, so
 * a model can make a reload quieter than a shot without touching any call site
 * (see {@link WeightedNoiseModel}). Adding a value here therefore forces a
 * decision in every model — {@link WeightedNoiseModel} refuses to be constructed
 * without a weight for each kind instead of silently falling back to a default.
 */
public enum NoiseKind {
	/** A gunshot. The only kind an attachment factor currently applies to (D89). */
	FIRE,
	/** A magazine being refilled. Never scaled by a muzzle attachment (D94). */
	RELOAD,
	/** Movement: a quick melee blow, a dash. */
	MOVE,
	/** Blocks being placed or broken. */
	BLOCK,
	/** A skill being cast. */
	SKILL,
	/** A hit taken. */
	HURT,
	/** An explosion: a bomber detonation or a slam strike (S5, D94). */
	EXPLOSION
}
