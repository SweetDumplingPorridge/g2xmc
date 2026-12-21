package dev.g2xmc.combat;

/**
 * Shared combat boundary for player-owned container screens.
 *
 * <p>The client uses this to swallow the vanilla inventory key before vanilla
 * opens its screen. The server uses the same answer in
 * {@code handleContainerClick}, so a client that ignores the key guard still
 * cannot mutate a vanilla container while combat owns the hands.
 */
public final class CombatContainerPolicy {
	private CombatContainerPolicy() {
	}

	/** Vanilla containers are refused in both combat stances, including holstered. */
	public static boolean refusesVanillaContainer(boolean managed, CombatHandPolicy.Stance stance) {
		return managed && stance != CombatHandPolicy.Stance.NORMAL;
	}

	/**
	 * Server menu-click boundary: normal or unmanaged play is untouched, and the
	 * server-owned combat backpack stays usable while combat is active.
	 */
	public static boolean allowsServerMenu(boolean managed, CombatHandPolicy.Stance stance,
			boolean combatBackpack) {
		return !refusesVanillaContainer(managed, stance) || combatBackpack;
	}
}
