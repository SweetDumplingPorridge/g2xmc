package dev.g2xmc.combat;

import java.util.Map;

/**
 * Locked physical sidearms for Aya (camera) and Ten (revolve).
 *
 * <p>The armory is the single owner of gun instances. Exclusive guns are
 * character-bound by weapon id; parking, stowing, granting and equipping are
 * handled by {@link ArmoryService#normalize}. No persistent attachment is
 * registered here anymore.
 */
public final class ExclusiveSidearms {
	public static final String AYA = "aya";
	public static final String TEN = "ten";
	public static final String CAMERA = "camera";
	public static final String REVOLVE = "revolve";

	private static final Map<String, String> BY_CHARACTER = Map.of(AYA, CAMERA, TEN, REVOLVE);
	private static final Map<String, String> BY_WEAPON = Map.of(CAMERA, AYA, REVOLVE, TEN);

	private ExclusiveSidearms() {
	}

	/** Kept for {@code Profiles.init()}; no attachment is registered anymore. */
	public static void init() {
	}

	public static String exclusiveWeapon(String characterId) {
		return characterId == null ? null : BY_CHARACTER.get(characterId);
	}

	public static boolean isExclusiveCharacter(String characterId) {
		return exclusiveWeapon(characterId) != null;
	}

	public static boolean isExclusiveWeapon(String weaponId) {
		return weaponId != null && BY_WEAPON.containsKey(weaponId);
	}

	public static String ownerOfWeapon(String weaponId) {
		return weaponId == null ? null : BY_WEAPON.get(weaponId);
	}

	/** Owner character id of an exclusive sidearm, or {@code null}. */
	public static String ownerOf(GunState gun) {
		return gun == null || gun.isEmpty() ? null : ownerOfWeapon(gun.model());
	}

	public static boolean isExclusive(GunState gun) {
		return ownerOf(gun) != null;
	}

	public static boolean isOwner(String characterId, GunState gun) {
		return characterId != null && characterId.equals(ownerOf(gun));
	}
}
