package dev.g2xmc.noise;

/**
 * Categories of noise an action can produce.
 *
 * <p>The kind is <b>input</b>, not behaviour: it carries no weight of its own, so
 * a model can make a reload quieter than a shot without touching any call site
 * (see {@link WeightedNoiseModel}). Adding a value here therefore forces a
 * decision in every model — {@link WeightedNoiseModel} refuses to be constructed
 * without a weight for each kind instead of silently falling back to a default.
 *
 * <p><b>Wire code.</b> Each constant also carries the number it is written as on
 * the network (S5-3, D97), for the same reason {@code AttachmentSlot} does: an
 * ordinal is a position in a list, so inserting a kind in the middle of the enum
 * would silently change what an older client thinks a {@code 3} means. The codes
 * are explicit constants, {@link #code()} writes them, and
 * {@link #byCode(int)} answers {@code null} for anything this build does not
 * model — the payload rejects that instead of guessing a kind.
 */
public enum NoiseKind {
	/** A gunshot. The only kind an attachment factor currently applies to (D89). */
	FIRE(0),
	/** A magazine being refilled. Never scaled by a muzzle attachment (D94). */
	RELOAD(1),
	/** Movement: a quick melee blow, a dash. */
	MOVE(2),
	/** Blocks being placed or broken. */
	BLOCK(3),
	/** A skill being cast. */
	SKILL(4),
	/** A hit taken. */
	HURT(5),
	/** An explosion: a bomber detonation or a slam strike (S5, D94). */
	EXPLOSION(6);

	private final int code;

	NoiseKind(int code) {
		this.code = code;
	}

	/** The value written on the wire; stable across reordering of this enum. */
	public int code() {
		return code;
	}

	/**
	 * The kind for a wire code.
	 *
	 * @return the kind, or {@code null} when this build does not model the code
	 */
	public static NoiseKind byCode(int code) {
		for (NoiseKind kind : values()) {
			if (kind.code == code) {
				return kind;
			}
		}
		return null;
	}
}
