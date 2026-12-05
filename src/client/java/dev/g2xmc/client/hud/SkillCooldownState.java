package dev.g2xmc.client.hud;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import dev.g2xmc.skill.CooldownClock;

/**
 * Client-side mirror of server cooldowns, purely for display.
 *
 * <p>Counted in game ticks, not wall-clock milliseconds. The server measures a
 * cooldown against {@code Level#getGameTime()}, which stops while the game is
 * paused; a millisecond countdown kept running during a pause and also jumped
 * when the system clock was adjusted, so the HUD could show a green "ready"
 * line while the server still refused the cast with "冷却中".
 *
 * <p>{@link #tick()} must be driven once per client <em>level</em> tick, which
 * is exactly when the client's game time advances — the same condition the
 * server uses. Client ticks alone are not enough: {@code Minecraft#tick} keeps
 * running while the pause menu is open, only {@code ClientLevel#tick} stops.
 */
public final class SkillCooldownState {
	private static final Map<String, CooldownClock> CLOCKS = new HashMap<>();

	private SkillCooldownState() {
	}

	/** Starts (or restarts) the countdown for one skill; a non-positive length clears it. */
	public static void start(String skillId, int ticks) {
		if (ticks <= 0) {
			CLOCKS.remove(skillId);
			return;
		}
		CLOCKS.put(skillId, new CooldownClock(ticks));
	}

	/** Advances every running cooldown by one game tick and drops the expired ones. */
	public static void tick() {
		Iterator<Map.Entry<String, CooldownClock>> entries = CLOCKS.entrySet().iterator();
		while (entries.hasNext()) {
			Map.Entry<String, CooldownClock> entry = entries.next();
			CooldownClock next = entry.getValue().tick();
			if (next.isReady()) {
				entries.remove();
			} else {
				entry.setValue(next);
			}
		}
	}

	/** Whole seconds left, rounded up; 0 when ready. */
	public static int remainingSeconds(String skillId) {
		CooldownClock clock = CLOCKS.get(skillId);
		return clock == null ? 0 : clock.remainingSeconds();
	}

	/** Forgets every cooldown; called when the play connection ends. */
	public static void clear() {
		CLOCKS.clear();
	}
}
