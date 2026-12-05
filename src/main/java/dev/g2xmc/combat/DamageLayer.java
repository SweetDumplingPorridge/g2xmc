package dev.g2xmc.combat;

/**
 * The defensive layers of the G2 damage model.
 *
 * <p>Order matters and is fixed by the design (plan v5 §3.2):
 * shield, then dodge, then the coverage split, then armour and flesh.
 *
 * <p>Each layer has its own efficiency against each {@link DamageKind}; one of
 * the three is its specialty. The enum exists so the efficiency table in
 * {@code armor.json} can be checked at startup instead of at first damage.
 */
public enum DamageLayer {
	/** Shield generator: absorbs before anything else, never feeds pain. */
	SHIELD,
	/** G2 armour plate: capacity pool, melee specialist. */
	ARMOR,
	/** The body: last layer, magic specialist. */
	FLESH;

	public static DamageLayer of(String id) {
		return switch (id.toUpperCase(java.util.Locale.ROOT)) {
			case "SHIELD" -> SHIELD;
			case "ARMOR" -> ARMOR;
			case "FLESH" -> FLESH;
			default -> throw new IllegalArgumentException("unknown damage layer '" + id + "'");
		};
	}
}
