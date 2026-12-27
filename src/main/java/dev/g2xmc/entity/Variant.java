package dev.g2xmc.entity;

import java.util.Locale;

/** Behavioural variant of a necromorph, derived from the mob it was converted from. */
public enum Variant {
	MELEE(9, 1, 11, .72f),
	LEAPER(8, 12, 11, 1.62f),
	RANGED(20, 0, 0, 1.39f), // vanilla bow
	BOMBER(0, 0, 0, .64f), // vanilla fuse
	BRUTE(15, 10, 18, .56f),
	STALKER(8, 9, 13, .79f);

	// MC timings, in game ticks. Rendering and damage use this same clock.
	public final int windup;
	public final int action;
	public final int recovery;

	private final float elitePitch;

	Variant(int windup, int action, int recovery, float elitePitch) {
		this.elitePitch = elitePitch;
		this.windup = windup;
		this.action = action;
		this.recovery = recovery;
	}

	/** Keep small variations between calls without losing the elite's register. */
	float elitePitch(float original) {
		return elitePitch + Math.clamp(original - 1, -.2f, .2f) * .25f;
	}

	public int duration() {
		return windup + action + recovery;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static Variant byId(String id) {
		for (Variant variant : values()) {
			if (variant.id().equals(id)) {
				return variant;
			}
		}
		return MELEE;
	}
}
