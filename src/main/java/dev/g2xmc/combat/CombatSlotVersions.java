package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.world.entity.player.Inventory;

/**
 * Monotonic per-slot mutation counter that closes the D80 gap for the combat
 * backpack eat session (D91).
 *
 * <h2>Why a counter and not more comparing</h2>
 * {@link CombatEating} used to re-read the slot at each server tick and compare it with
 * the snapshot taken when the eat started. That can only see a difference that is still
 * there at the moment of the check, so a write that is applied and reverted inside the
 * same tick is invisible - and a whole tick's worth of writes is exactly what one client
 * packet burst can produce. A counter that is bumped by the write itself cannot be
 * reverted by reverting the contents: the bump is history, not state.
 *
 * <h2>Monotonicity</h2>
 * While a counter window is open, versions only ever increase: there is no "reset to the
 * snapshot value" path, and nothing derives a version from the item. A session stores its
 * own baseline, so even a later window that starts at zero cannot make an earlier session
 * appear unchanged. Units are "number of slot writes observed", not game time.
 *
 * <h2>Scope</h2>
 * Only the 36 main-inventory slots ({@link Inventory#INVENTORY_SIZE}) are tracked, which is
 * exactly the range {@link CombatEating#MAX_SLOT} allows eating from; armour, offhand and
 * the combat weapon loadout are outside this counter and keep their own checks.
 */
public final class CombatSlotVersions {
	/** Slots tracked per player: the same range the eat session may read. */
	public static final int SLOTS = Inventory.INVENTORY_SIZE;

	/** Per-player counters, allocated on first use and kept for the tracked window. */
	private static final Map<UUID, int[]> VERSIONS = new HashMap<>();

	private CombatSlotVersions() {
	}

	/**
	 * Opens (or reuses) the counter window for this player and returns the current
	 * version of {@code slot}. Reusing the existing array is deliberate: closing and
	 * reopening a session must not move a version backwards.
	 */
	public static int track(UUID player, int slot) {
		int[] slots = VERSIONS.computeIfAbsent(player, key -> new int[SLOTS]);
		return slot >= 0 && slot < SLOTS ? slots[slot] : -1;
	}

	/** True while this player has a counter window; the mutation hook checks this first. */
	public static boolean tracked(UUID player) {
		return VERSIONS.containsKey(player);
	}

	/**
	 * Current version of one slot, or {@code -1} outside the tracked range. Callers must
	 * have opened a window with {@link #track}; an untracked player always reads -1.
	 */
	public static int version(UUID player, int slot) {
		int[] slots = VERSIONS.get(player);
		if (slots == null || slot < 0 || slot >= SLOTS) {
			return -1;
		}
		return slots[slot];
	}

	/**
	 * Records one write to one slot. Called from the server-side {@code Inventory} mixin for
	 * every write the hook covers; a no-op for players without a window, so the hook costs
	 * one map lookup outside a session.
	 */
	public static void bumped(UUID player, int slot) {
		int[] slots = VERSIONS.get(player);
		if (slots == null || slot < 0 || slot >= SLOTS) {
			return;
		}
		slots[slot]++;
	}

	/**
	 * Records a write that can touch any slot (drop-all, clear, an add that searches for a
	 * free slot). Conservative by design: the caller cannot name the slot, so every slot is
	 * considered touched.
	 */
	public static void bumpedAll(UUID player) {
		int[] slots = VERSIONS.get(player);
		if (slots == null) {
			return;
		}
		for (int slot = 0; slot < SLOTS; slot++) {
			slots[slot]++;
		}
	}

	/** Drops the window; the player is leaving, so nothing may keep counting for them. */
	public static void forget(UUID player) {
		VERSIONS.remove(player);
	}

	public static int clearAll() {
		int dropped = VERSIONS.size();
		VERSIONS.clear();
		return dropped;
	}
}
