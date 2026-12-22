package dev.g2xmc.client;

import java.util.Map;

/** Client mirror of the active character and unlocked skills, pushed by the server. */
public final class ClientProfile {
	private static String active = "aya";
	private static Map<String, Integer> levels = Map.of();

	private ClientProfile() {
	}

	public static void apply(String activeCharacter, Map<String, Integer> unlockedSkills) {
		active = activeCharacter;
		levels = Map.copyOf(unlockedSkills);
	}

	public static String active() {
		return active;
	}

	public static boolean isUnlocked(String skillId) {
		return level(skillId) > 0;
	}

	public static int level(String skillId) {
		return levels.getOrDefault(skillId, 0);
	}

	public static Map<String, Integer> levels() {
		return levels;
	}

	public static void reset() {
		active = "aya";
		levels = Map.of();
	}
}
