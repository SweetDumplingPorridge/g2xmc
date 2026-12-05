package dev.g2xmc.client;

/**
 * Client mirror of the server's combat flag and weapon slots.
 *
 * <p>Written only by {@link dev.g2xmc.net.CombatSyncPayload}; the client uses it
 * to decide which key does what and what the HUD shows. It is never read back by
 * the server, so a desynced client cannot change gameplay.
 */
public final class ClientCombat {
	private static boolean active;
	private static int[] magazines = new int[0];
	private static int[] capacities = new int[0];
	private static String[] names = new String[0];
	private static boolean[] automatic = new boolean[0];

	private ClientCombat() {
	}

	public static void apply(boolean combatActive, int[] mags, int[] caps, String[] slotNames, boolean[] automaticFlags) {
		active = combatActive;
		magazines = mags.clone();
		capacities = caps.clone();
		names = slotNames.clone();
		automatic = automaticFlags.clone();
	}

	public static boolean isActive() {
		return active;
	}

	public static int magazines(int slot) {
		return slot >= 0 && slot < magazines.length ? magazines[slot] : 0;
	}

	public static int capacity(int slot) {
		return slot >= 0 && slot < capacities.length ? capacities[slot] : 0;
	}

	public static String name(int slot) {
		return slot >= 0 && slot < names.length ? names[slot] : "";
	}

	/** First slot holding a weapon, or -1. */
	public static int firstWeapon() {
		for (int i = 0; i < names.length; i++) {
			if (!names[i].isEmpty()) {
				return i;
			}
		}
		return -1;
	}

	/** Whether the weapon in {@code slot} is held-fire (auto). */
	public static boolean isAutomatic(int slot) {
		return slot >= 0 && slot < automatic.length && automatic[slot];
	}

	public static void reset() {
		active = false;
		magazines = new int[0];
		capacities = new int[0];
		names = new String[0];
		automatic = new boolean[0];
	}
}
