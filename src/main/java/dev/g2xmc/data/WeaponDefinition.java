package dev.g2xmc.data;

/**
 * One weapon definition: the Minecraft runtime values plus the original
 * {@code Table_gun_data} row they were converted from.
 *
 * <p>The item itself no longer owns these numbers. {@code GunItem} holds only
 * the id and reads this record, so the item is a carrier and the definition is
 * the single source of truth.
 *
 * @param mc converted Minecraft values; see {@code weapons.json#conversion}
 * @param original decoded original UE row, kept for provenance and re-derivation
 */
public record WeaponDefinition(
		String id,
		int sourceRow,
		String blueprint,
		Mc mc,
		Original original) {

	public record Mc(
			float damage,
			double range,
			int magazine,
			int reloadTicks,
			int fireRateTicks,
			int emptyMagazineCooldownTicks,
			double spread,
			double noise,
			String ammoType) {
	}

	public record Original(
			double gunDamage,
			double shootingDelay,
			double shootingSpread,
			double shootingRange,
			double reloadTime,
			int ammoMax) {
	}
}
