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

	/**
	 * @param spreadDegrees        hip-fire cone half-angle in degrees (0 for a straight shot)
	 * @param spreadAdsDegrees     aimed cone half-angle, always {@code <= spreadDegrees}
	 * @param armourPierce         fraction of a hit that ignores vanilla armour, 0..1
	 * @param automatic            whether holding the fire key keeps firing
	 * @param recoilVertical       upward kick per shot in degrees
	 * @param recoilHorizontal     maximum sideways kick per shot in degrees
	 * @param recoilRecoveryTicks  ticks the kick needs to be mostly recovered
	 */
	public record Mc(
			float damage,
			double range,
			int magazine,
			int reloadTicks,
			int fireRateTicks,
			int emptyMagazineCooldownTicks,
			double spreadDegrees,
			double spreadAdsDegrees,
			double noise,
			String ammoType,
			double armourPierce,
			boolean automatic,
			double recoilVertical,
			double recoilHorizontal,
			int recoilRecoveryTicks,
			int ergonomics) {
		public double effectiveRange() {
			return GameplayData.rangeModel().effectiveRange(range);
		}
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
