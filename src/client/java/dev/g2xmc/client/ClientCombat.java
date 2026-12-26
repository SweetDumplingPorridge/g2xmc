package dev.g2xmc.client;

import dev.g2xmc.net.WeaponHudPayload;
import net.minecraft.resources.Identifier;

/**
 * Client mirror of the server's combat flag, active slot and weapon slots.
 *
 * <p>Written only by server combat snapshots; the client uses it
 * to decide which key does what and what the HUD shows. It is never read back by
 * the server, so a desynced client cannot change gameplay.
 */
public final class ClientCombat {
	private static boolean active;
	private static int activeSlot = -1;
	private static boolean aiming;
	private static int[] magazines = new int[0];
	private static int[] capacities = new int[0];
	private static String[] names = new String[0];
	private static boolean[] automatic = new boolean[0];
	private static WeaponHudPayload weaponHud;
	private static float stamina;
	private static float staminaMax;
	private static float food = Float.NaN, saturation = Float.NaN;

	public static float food(float fallback) { return Float.isFinite(food) ? food : fallback; }
	public static float saturation(float fallback) { return Float.isFinite(saturation) ? saturation : fallback; }
	private static boolean exhausted;

	public static boolean sprintLocked() { return active && exhausted; }
	private static float shield;
	private static boolean shieldEnabled;
	private static int arc, shieldPercent;
	private static boolean resourcesKnown;
	private static int pain;
	private static boolean guarding;

	public static int painPercent() { return pain; }
	public static boolean guarding() { return guarding; }

	public static final int RESERVE_UNLIMITED = WeaponHudPayload.RESERVE_UNLIMITED;
	public static final int RESERVE_UNKNOWN = WeaponHudPayload.RESERVE_UNKNOWN;
	public static final int RESERVE_NOT_APPLICABLE = WeaponHudPayload.RESERVE_NOT_APPLICABLE;

	private ClientCombat() {
	}

	public static void apply(boolean combatActive, int serverActiveSlot, boolean serverAiming, int[] mags,
			int[] caps, String[] slotNames, boolean[] automaticFlags) {
		active = combatActive;
		activeSlot = serverActiveSlot;
		aiming = serverAiming;
		magazines = mags.clone();
		capacities = caps.clone();
		names = slotNames.clone();
		automatic = automaticFlags.clone();
		if (!active) {
			resetWeaponHud();
			resetResources();
		}
	}

	public static boolean isActive() {
		return active;
	}

	/** The slot the server considers active, or -1 when none is selected. */
	public static int activeSlot() {
		return activeSlot;
	}

	public static boolean isAiming() {
		return aiming;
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

	/**
	 * Server-authoritative stamina, its live cap (hunger-scaled in combat) and shield.
	 *
	 * <p>{@link Float#NaN} means the server has not sent a resource snapshot (an
	 * older server, or combat just started). The HUD shows that as "—", which is
	 * different from a real zero shield at entry.
	 */
	public static float stamina() {
		return resourcesKnown ? stamina : Float.NaN;
	}

	public static float staminaMax() {
		return resourcesKnown ? staminaMax : Float.NaN;
	}

	public static float shield() {
		return resourcesKnown ? shield : Float.NaN;
	}

	/** Whether the server reports an active generator shield; false when unknown/disabled. */
	public static boolean shieldEnabled() {
		return resourcesKnown && shieldEnabled;
	}

	/** Applies the optional resource companion; ignored for a stale packet after exit. */
	public static void applyResources(float staminaValue, float staminaMaxValue, float shieldValue) {
		applyResources(staminaValue, staminaMaxValue, shieldValue, false, 0, 0, 0, false, Float.NaN, Float.NaN);
	}

	/** Applies the optional resource companion including the generator enabled flag. */
	public static void applyResources(float staminaValue, float staminaMaxValue, float shieldValue,
			boolean shieldEnabledValue, int angle, int percent, int painValue, boolean raised, float foodValue, float saturationValue) {
		if (!active) {
			return;
		}
		stamina = staminaValue;
		staminaMax = staminaMaxValue;
		if (stamina <= 0) exhausted = true;
		else if (stamina >= Math.min(staminaMax, Math.max(1.0,
				staminaMax * dev.g2xmc.combat.CombatResources.SPRINT_RECOVERY_FRACTION))) exhausted = false;
		shield = shieldValue;
		shieldEnabled = shieldEnabledValue;
		arc = angle;
		shieldPercent = percent;
		pain = painValue;
		guarding = raised;
		food = foodValue;
		saturation = saturationValue;
		resourcesKnown = true;
	}

	private static void resetResources() {
		stamina = 0.0F;
		staminaMax = 0.0F;
		food = saturation = Float.NaN;
		exhausted = false;
		shield = 0.0F;
		shieldEnabled = false;
		resourcesKnown = false;
		pain = 0;
		guarding = false;
	}

	/** Read-only reserve: finite rounds, unlimited, unknown, or not applicable. */
	public static int reserve(int slot) {
		WeaponHudPayload.Slot state = weaponHudSlot(slot);
		return state == null ? RESERVE_UNKNOWN : state.reserve();
	}

	/** Server-identified item for the weapon HUD; null when unknown or empty. */
	public static Identifier weaponVisual(int slot) {
		WeaponHudPayload.Slot state = weaponHudSlot(slot);
		return state == null ? null : state.visual();
	}

	private static WeaponHudPayload.Slot weaponHudSlot(int slot) {
		return active && weaponHud != null && slot >= 0 && slot < weaponHud.slots().size()
				? weaponHud.slots().get(slot) : null;
	}

	public static void applyWeaponHud(WeaponHudPayload payload) {
		if (active) {
			weaponHud = payload;
		}
	}

	public static void resetWeaponHud() {
		weaponHud = null;
	}

	/** First slot holding a weapon, or -1. */
	public static float spread() { return weaponHud == null ? 0 : weaponHud.spread(); }
	public static float effectiveRange() { return weaponHud == null ? 0 : weaponHud.range(); }
	public static int level() { return weaponHud == null ? 1 : weaponHud.level(); }
	public static int ascension() { return weaponHud == null ? 0 : weaponHud.ascension(); }

	public static int experiencePercent() { return weaponHud == null ? 0 : weaponHud.experiencePercent(); }
	public static int aid() { return weaponHud == null ? 0 : weaponHud.aid(); }
	public static int arc() { return shieldEnabled() ? arc : 0; }
	public static int shieldPercent() { return shieldEnabled() ? shieldPercent : 0; }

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
		activeSlot = -1;
		aiming = false;
		magazines = new int[0];
		capacities = new int[0];
		names = new String[0];
		automatic = new boolean[0];
		resetResources();
		resetWeaponHud();
	}
}
