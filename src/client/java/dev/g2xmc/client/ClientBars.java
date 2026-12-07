package dev.g2xmc.client;

import dev.g2xmc.combat.Bars;

/**
 * Client mirror of the four combat bars and the fire-rate countdown.
 *
 * <p>Written only by {@link dev.g2xmc.net.CombatResourcesPayload}'s receiver and
 * read only by the HUD. The server stays authoritative: nothing here is ever sent
 * back, so a tampered client cannot change stamina, shield, armour or pain.
 *
 * <p>Starts empty rather than full: before the first snapshot there is no honest
 * value to draw, and a full bar would be a lie the player could act on.
 */
public final class ClientBars {
	private static boolean received;
	private static double stamina;
	private static double staminaMax;
	private static double shield;
	private static double shieldMax;
	private static double armour;
	private static double armourMax;
	private static double pain;
	private static double painMax;
	private static long fireReadyTicks;

	private ClientBars() {
	}

	public static void reset() {
		received = false;
		stamina = 0.0;
		staminaMax = 0.0;
		shield = 0.0;
		shieldMax = 0.0;
		armour = 0.0;
		armourMax = 0.0;
		pain = 0.0;
		painMax = 0.0;
		fireReadyTicks = 0L;
	}

	/**
	 * Applies one server snapshot.
	 *
	 * <p>Values are sanitised on the way in as well as on the way out: the codec
	 * already rejects out-of-range numbers, but this record is also reachable from
	 * tests and from any future local path, and a {@code NaN} here would propagate
	 * into the pixel arithmetic in {@link dev.g2xmc.client.hud.G2Hud}.
	 */
	public static void apply(double newStamina, double newStaminaMax, double newShield, double newShieldMax,
			double newArmour, double newArmourMax, double newPain, double newPainMax, long newFireReadyTicks) {
		received = true;
		stamina = Bars.sanitise(newStamina);
		staminaMax = Bars.sanitise(newStaminaMax);
		shield = Bars.sanitise(newShield);
		shieldMax = Bars.sanitise(newShieldMax);
		armour = Bars.sanitise(newArmour);
		armourMax = Bars.sanitise(newArmourMax);
		pain = Bars.sanitise(newPain);
		painMax = Bars.sanitise(newPainMax);
		fireReadyTicks = Math.max(0L, newFireReadyTicks);
	}

	/** Whether at least one snapshot has arrived; the HUD stays hidden until then. */
	public static boolean received() {
		return received;
	}

	public static double stamina() {
		return stamina;
	}

	public static double staminaMax() {
		return staminaMax;
	}

	public static double shield() {
		return shield;
	}

	public static double shieldMax() {
		return shieldMax;
	}

	public static double armour() {
		return armour;
	}

	public static double armourMax() {
		return armourMax;
	}

	public static double pain() {
		return pain;
	}

	public static double painMax() {
		return painMax;
	}

	/** Server-side ticks left before the active slot may fire again; 0 when ready. */
	public static long fireReadyTicks() {
		return fireReadyTicks;
	}

	public static double staminaFraction() {
		return Bars.fraction(stamina, staminaMax);
	}

	public static double shieldFraction() {
		return Bars.fraction(shield, shieldMax);
	}

	public static double armourFraction() {
		return Bars.fraction(armour, armourMax);
	}

	public static double painFraction() {
		return Bars.fraction(pain, painMax);
	}
}
