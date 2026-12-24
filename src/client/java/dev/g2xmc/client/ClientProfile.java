package dev.g2xmc.client;

import java.util.Map;

import dev.g2xmc.net.ProfileSyncPayload;

/** Client mirror of the active character and progression snapshot, pushed by the server. */
public final class ClientProfile {
	private static String active = "aya";
	private static int statePoints;
	private static int skillPoints;
	private static Map<String, Integer> stats = Map.of();
	private static Map<String, Integer> levels = Map.of();
	private static long version;

	private ClientProfile() {
	}

	public static void apply(ProfileSyncPayload payload) {
		active = payload.active();
		statePoints = payload.statePoints();
		skillPoints = payload.skillPoints();
		stats = Map.copyOf(payload.stats());
		levels = Map.copyOf(payload.unlockedSkills());
		version = payload.version();
	}

	/** Legacy entry point; the full snapshot arrives through {@link #apply(ProfileSyncPayload)}. */
	public static void apply(String activeCharacter, Map<String, Integer> unlockedSkills) {
		active = activeCharacter;
		levels = Map.copyOf(unlockedSkills);
	}

	public static String active() {
		return active;
	}

	public static int statePoints() {
		return statePoints;
	}

	public static int skillPoints() {
		return skillPoints;
	}

	public static Map<String, Integer> stats() {
		return stats;
	}

	public static Map<String, Integer> skills() {
		return levels;
	}

	public static long version() {
		return version;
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
		statePoints = 0;
		skillPoints = 0;
		stats = Map.of();
		levels = Map.of();
		version = 0L;
	}
}
