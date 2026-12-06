package dev.g2xmc.world;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Tracks activated markers per dimension without scanning chunks.
 *
 * <p>Marker block entities register on load and unregister on removal, so the
 * conversion check is a small set lookup instead of a world scan. The map is
 * server-scoped static state; {@link #clear()} runs when the server stops.
 */
public final class MarkerRegistry {
	private static final Map<ResourceKey<Level>, Set<BlockPos>> ACTIVE = new ConcurrentHashMap<>();

	private MarkerRegistry() {
	}

	public static void add(Level level, BlockPos pos) {
		ACTIVE.computeIfAbsent(level.dimension(), key -> ConcurrentHashMap.newKeySet()).add(pos.immutable());
	}

	public static void remove(Level level, BlockPos pos) {
		Set<BlockPos> set = ACTIVE.get(level.dimension());
		if (set != null) {
			set.remove(pos);
		}
	}

	/**
	 * Copy of the markers registered for one dimension.
	 *
	 * <p>{@link #clear()} is process-wide, so a test that exercises the
	 * server-stop path wipes markers other tests in the same run are relying on.
	 * Snapshotting around that call keeps the reset honest without breaking the
	 * neighbours; production code never needs this.
	 */
	public static Set<BlockPos> snapshot(Level level) {
		Set<BlockPos> set = ACTIVE.get(level.dimension());
		return set == null ? Set.of() : Set.copyOf(set);
	}

	/** Puts a {@link #snapshot} back, merging with whatever is registered now. */
	public static void restore(Level level, Set<BlockPos> markers) {
		if (markers.isEmpty()) {
			return;
		}
		Set<BlockPos> set = ACTIVE.computeIfAbsent(level.dimension(),
				key -> ConcurrentHashMap.newKeySet());
		set.addAll(markers);
	}

	public static boolean isWithinActive(Level level, BlockPos pos, double radius) {
		Set<BlockPos> set = ACTIVE.get(level.dimension());
		if (set == null || set.isEmpty()) {
			return false;
		}
		double radiusSq = radius * radius;
		for (BlockPos marker : set) {
			if (marker.distSqr(pos) <= radiusSq) {
				return true;
			}
		}
		return false;
	}

	/** Distance to the nearest activated marker, or {@link Double#MAX_VALUE}. */
	public static double nearestDistance(Level level, BlockPos pos) {
		Set<BlockPos> set = ACTIVE.get(level.dimension());
		if (set == null || set.isEmpty()) {
			return Double.MAX_VALUE;
		}
		double best = Double.MAX_VALUE;
		for (BlockPos marker : set) {
			best = Math.min(best, Math.sqrt(marker.distSqr(pos)));
		}
		return best;
	}

	public static int count(Level level) {
		Set<BlockPos> set = ACTIVE.get(level.dimension());
		return set == null ? 0 : set.size();
	}

	/**
	 * Drops every registered marker and returns how many were held.
	 *
	 * <p>Markers normally leave the set on chunk unload, and a measured shutdown
	 * (dev server, one natural site plus a placed block) unregistered all of them
	 * — 10 registers, 10 unregisters — before {@code SERVER_STOPPED}. The reset is
	 * therefore the explicit invariant, not the only mechanism: it states the
	 * lifetime in one place and still covers a path that drops a chunk without
	 * calling {@code ServerLevel#unload} (the only caller of
	 * {@code BlockEntity#setRemoved} for chunk contents).
	 */
	public static int clear() {
		int dropped = 0;
		for (Set<BlockPos> set : ACTIVE.values()) {
			dropped += set.size();
		}
		ACTIVE.clear();
		return dropped;
	}
}
