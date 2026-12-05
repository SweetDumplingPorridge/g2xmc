package dev.g2xmc.client;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Client mirror of the active character and unlocked skills, pushed by the server. */
public final class ClientProfile {
	private static String active = "aya";
	private static final Set<String> UNLOCKED = new LinkedHashSet<>();

	private ClientProfile() {
	}

	public static void apply(String activeCharacter, List<String> unlockedSkills) {
		active = activeCharacter;
		UNLOCKED.clear();
		UNLOCKED.addAll(unlockedSkills);
	}

	public static String active() {
		return active;
	}

	public static boolean isUnlocked(String skillId) {
		return UNLOCKED.contains(skillId);
	}

	public static void reset() {
		active = "aya";
		UNLOCKED.clear();
	}
}
