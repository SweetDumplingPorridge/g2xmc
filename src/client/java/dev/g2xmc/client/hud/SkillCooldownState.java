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
	private record ActiveCooldown(CooldownClock clock, int durationTicks) {
	}
	private static final Map<String, ActiveCooldown> CLOCKS = new HashMap<>();

	private SkillCooldownState() {
	}

	/** Starts (or restarts) the countdown for one skill; a non-positive length clears it. */
	public static void start(String skillId, int ticks) {
		if (ticks <= 0) {
			CLOCKS.remove(skillId);
			return;
		}
		CLOCKS.put(skillId, new ActiveCooldown(new CooldownClock(ticks), ticks));
	}

	/** Advances every running cooldown by one game tick and drops the expired ones. */
	public static void tick() {
		Iterator<Map.Entry<String, ActiveCooldown>> entries = CLOCKS.entrySet().iterator();
		while (entries.hasNext()) {
			Map.Entry<String, ActiveCooldown> entry = entries.next();
			ActiveCooldown active = entry.getValue();
			CooldownClock next = active.clock().tick();
			if (next.isReady()) {
				entries.remove();
			} else {
				entry.setValue(new ActiveCooldown(next, active.durationTicks()));
			}
		}
	}

	/** Whole seconds left, rounded up; 0 when ready. */
	public static int remainingSeconds(String skillId) {
		ActiveCooldown active = CLOCKS.get(skillId);
		return active == null ? 0 : active.clock().remainingSeconds();
	}

	/** Fraction recovered since the last server-reported cast; no wall-clock interpolation. */
	public static double readyFraction(String skillId) {
		ActiveCooldown active = CLOCKS.get(skillId);
		return active == null ? 1.0
				: 1.0 - (double) active.clock().remainingTicks() / active.durationTicks();
	}

	/** Forgets every cooldown; called when the play connection ends. */
	public static void clear() {
		CLOCKS.clear();
	}
}
