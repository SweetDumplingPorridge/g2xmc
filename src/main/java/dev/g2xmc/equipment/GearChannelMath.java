// src/main/java/dev/g2xmc/equipment/GearChannelMath.java
package dev.g2xmc.equipment;

/** Raw decoded equipment channels that are not routed through StatChannel. */
public final class GearChannelMath {
	public static final int HEALTH = 23;
	public static final int BANDAGE_COOLDOWN = 24;
	public static final int HEALING_RECEIVED = 25;
	public static final int ROLL_INVULNERABILITY = 32;
	public static final int ULTIMATE_COOLDOWN = 45;
	public static final int DEATH_PENALTY = 51;

	private GearChannelMath() {
	}

	public static double healthMultiplier(double rawPercent) {
		return Math.max(0.0, 1.0 + rawPercent);
	}

	public static double incomingHealing(double amount, double rawPercent) {
		return Math.max(0.0, amount) * Math.max(0.0, 1.0 + rawPercent);
	}

	/** Channel 24 is seconds; a negative raw value shortens the base cooldown. */
	public static int bandageCooldownTicks(int baseTicks, double rawSeconds) {
		return Math.max(0, baseTicks + (int) Math.round(rawSeconds * 20.0));
	}

	/** Channel 32 is additional seconds of roll invulnerability. */
	public static int rollInvulnerableTicks(int baseTicks, double rawSeconds) {
		return Math.max(0, baseTicks + (int) Math.round(rawSeconds * 20.0));
	}

	/** Channel 45 is a signed cooldown fraction, not a division by 100. */
	public static int ultimateCooldownTicks(int baseTicks, double rawPercent) {
		if (baseTicks <= 0) {
			return 0;
		}
		return (int) Math.max(1L, Math.round(baseTicks * Math.max(0.0, 1.0 + rawPercent)));
	}
}
