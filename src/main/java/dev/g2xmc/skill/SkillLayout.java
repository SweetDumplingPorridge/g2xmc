package dev.g2xmc.skill;

import java.util.List;

/**
 * Ordered projection of a character's declared skill group.
 *
 * <p>Saved progress is keyed by skill id, never by slot. Growing or reordering a
 * group therefore keeps existing save ids intact. Slots at or beyond
 * {@link #BOUND_KEY_SLOTS} remain valid for the server and HUD, but have no
 * invented default key.
 */
public final class SkillLayout {
	public static final int BOUND_KEY_SLOTS = 3;

	private SkillLayout() {
	}

	public static List<String> ordered(List<String> declared) {
		if (declared == null || declared.isEmpty()) {
			return List.of();
		}
		return List.copyOf(declared);
	}

	public static String skillAt(List<String> skills, int slot) {
		if (skills == null || slot < 0 || slot >= skills.size()) {
			return null;
		}
		String id = skills.get(slot);
		return id == null || id.isBlank() ? null : id;
	}

	public static int keySlotCount(int skillCount) {
		return Math.max(0, Math.min(BOUND_KEY_SLOTS, skillCount));
	}

	public static boolean hasBoundKey(int slot) {
		return slot >= 0 && slot < BOUND_KEY_SLOTS;
	}
}
