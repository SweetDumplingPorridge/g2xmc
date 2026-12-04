package dev.g2xmc.client.hud;

import java.util.HashMap;
import java.util.Map;

/** Client-side mirror of server cooldowns, purely for display. */
public final class SkillCooldownState {
	private static final Map<String, Long> READY_AT_MILLIS = new HashMap<>();

	private SkillCooldownState() {
	}

	public static void start(String skillId, int ticks) {
		READY_AT_MILLIS.put(skillId, System.currentTimeMillis() + ticks * 50L);
	}

	/** Whole seconds left, rounded up; 0 when ready. */
	public static int remainingSeconds(String skillId) {
		long left = READY_AT_MILLIS.getOrDefault(skillId, 0L) - System.currentTimeMillis();
		if (left <= 0L) {
			READY_AT_MILLIS.remove(skillId);
			return 0;
		}
		return (int) Math.ceil(left / 1000.0);
	}
}
