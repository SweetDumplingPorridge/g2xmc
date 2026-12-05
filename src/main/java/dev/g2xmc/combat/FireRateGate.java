package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side fire-rate gate for combat-mode weapons.
 *
 * <p>Combat mode cannot rely on vanilla item cooldowns the way the held-item
 * path does: those are driven by the client repeatedly sending "use" packets,
 * while in combat mode the client sends a single "fire" intent per press. So the
 * server keeps its own ready-at tick per player/slot and refuses shots that
 * arrive too early.
 *
 * <p>Measured in game ticks against {@code Level#getGameTime()}, matching
 * {@link dev.g2xmc.skill.SkillExecutor} so both systems pause and resume
 * together. Not persisted: a relog or death should not carry a cooldown.
 */
public final class FireRateGate {
	private static final Map<UUID, Map<Integer, Long>> READY_AT = new HashMap<>();

	private FireRateGate() {
	}

	/** Ticks left before {@code slot} can fire again; 0 when ready. */
	public static long remaining(UUID player, long gameTime, int slot) {
		long readyAt = READY_AT.getOrDefault(player, Map.of()).getOrDefault(slot, 0L);
		return Math.max(0L, readyAt - gameTime);
	}

	/**
	 * Records a shot and reports whether it is allowed.
	 *
	 * @param cooldownTicks the weapon's {@code fire_rate_ticks}
	 */
	public static boolean tryFire(UUID player, long gameTime, int slot, int cooldownTicks) {
		if (remaining(player, gameTime, slot) > 0) {
			return false;
		}
		READY_AT.computeIfAbsent(player, key -> new HashMap<>())
				.put(slot, gameTime + Math.max(1, cooldownTicks));
		return true;
	}

	public static int clear(UUID player) {
		return READY_AT.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = READY_AT.size();
		READY_AT.clear();
		return dropped;
	}
}
