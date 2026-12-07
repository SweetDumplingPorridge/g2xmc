package dev.g2xmc.combat;

/**
 * What the player is allowed to do with their hands, as a pure function.
 *
 * <p>PLAN §8.1 (2026-12-07) draws the line at the weapon: while a weapon is out,
 * combat mode owns the hotbar and the world — no item use, no block placement or
 * breaking, no hand attacks, no slot changes, no drops. Putting the weapon away
 * is the deliberate act that gives the "device" blocks back. Nothing here touches
 * a player or a level, so the whole truth table is unit-testable and the server
 * and client share one answer instead of keeping two copies.
 */
public final class CombatHandPolicy {
	private CombatHandPolicy() {
	}

	/**
	 * The three states the rule distinguishes.
	 *
	 * <p>{@link #NORMAL} is out of combat entirely. The other two only exist while
	 * combat mode is on: {@link #DRAWN} means a weapon slot is active,
	 * {@link #HOLSTERED} means every weapon is put away.
	 */
	public enum Stance {
		NORMAL,
		COMBAT_DRAWN,
		COMBAT_HOLSTERED
	}

	/** Resolves the stance from the two server-side facts. */
	public static Stance stance(boolean combatActive, int activeSlot) {
		if (!combatActive) {
			return Stance.NORMAL;
		}
		return activeSlot < 0 ? Stance.COMBAT_HOLSTERED : Stance.COMBAT_DRAWN;
	}

	/**
	 * Whether the vanilla hotbar must be hidden.
	 *
	 * <p>In combat mode the hotbar is replaced by the weapon line, in both stances:
	 * a player with everything sheathed still cannot pick a hotbar item, so showing
	 * it would advertise an action that is refused.
	 */
	public static boolean hidesHotbar(Stance stance) {
		return stance != Stance.NORMAL;
	}

	/**
	 * Whether the player may change the held hotbar slot.
	 *
	 * <p>Refused in both combat stances. The weapon slots are independent of the
	 * hotbar, so there is nothing a slot change could accomplish that the weapon
	 * keys do not already do.
	 */
	public static boolean allowsHotbarSwitch(Stance stance) {
		return stance == Stance.NORMAL;
	}

	/**
	 * Whether the player may use an item ({@code UseItemCallback}, e.g. eating,
	 * drinking, using a bucket).
	 *
	 * <p>Refused in both stances: PLAN §8.1 says "only guns/melee in hand", and a
	 * healing item in the middle of a fight would bypass the stamina/shield/pain
	 * pools the mode is built around.
	 */
	public static boolean allowsItemUse(Stance stance) {
		return stance == Stance.NORMAL;
	}

	/** Whether a hand attack on an entity is allowed. Refused in both stances. */
	public static boolean allowsEntityAttack(Stance stance) {
		return stance == Stance.NORMAL;
	}

	/** Whether dropping an item is allowed. Refused in both stances. */
	public static boolean allowsDrop(Stance stance) {
		return stance == Stance.NORMAL;
	}
}
