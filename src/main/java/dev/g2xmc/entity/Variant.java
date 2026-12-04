package dev.g2xmc.entity;

import java.util.Locale;

/** Behavioural variant of a necromorph, derived from the mob it was converted from. */
public enum Variant {
	MELEE,
	RANGED,
	BOMBER,
	BRUTE,
	STALKER;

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
