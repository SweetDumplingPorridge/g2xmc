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
 * conversion check is a small set lookup instead of a world scan.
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
}
