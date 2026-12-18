package dev.g2xmc.player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.character.Characters;
import net.minecraft.server.level.ServerPlayer;

/**
 * Applies equipping/unequipping stat points, throttled.
 *
 * <p>Minecraft has no "inventory changed" event for equipment, so the alternative
 * would be recomputing attributes every tick for every player. Instead this keeps
 * a fingerprint of the equipped stat points plus the level-point total and only
 * recomputes when either changes (AGENTS.md §7: throttle per-tick work).
 *
 * <p>Deliberately not persistent: it is a cache of "what we last applied", and a
 * relog always recomputes anyway.
 */
public final class StatRecompute {
	/** How often the fingerprint is polled. */
	public static final int PERIOD_TICKS = 10;

	private record Snapshot(int equipment, int levelPoints) {
	}

	private static final Map<UUID, Snapshot> APPLIED = new HashMap<>();

	private StatRecompute() {
	}

	/** Recomputes now and records the snapshot, e.g. on join or after a spend. */
	public static void force(ServerPlayer player) {
		Characters.applyStats(player);
		APPLIED.put(player.getUUID(), snapshot(player));
	}

	/**
	 * Called on the throttled tick. Recomputes only when something changed.
	 *
	 * @return {@code true} when attributes were re-applied
	 */
	public static boolean tick(ServerPlayer player) {
		Snapshot current = snapshot(player);
		Snapshot applied = APPLIED.get(player.getUUID());
		if (current.equals(applied)) {
			return false;
		}
		Characters.applyStats(player);
		APPLIED.put(player.getUUID(), current);
		return true;
	}

	/** Level-point total plus equipped-point fingerprint. */
	private static Snapshot snapshot(ServerPlayer player) {
		CharacterState state = Profiles.get(player).current();
		int levelPoints = 0;
		for (int value : state.stats.values()) {
			levelPoints += Math.max(0, value);
		}
		int equipment = EffectiveStats.fingerprint(player) * 31
				+ dev.g2xmc.equipment.EquipmentSetBonuses.fingerprint(player);
		return new Snapshot(equipment, levelPoints);
	}

	public static int clear(UUID player) {
		return APPLIED.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = APPLIED.size();
		APPLIED.clear();
		return dropped;
	}
}
