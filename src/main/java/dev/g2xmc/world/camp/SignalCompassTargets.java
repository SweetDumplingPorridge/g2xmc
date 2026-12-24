package dev.g2xmc.world.camp;

import java.util.function.Supplier;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.WeakHashMap;

import dev.g2xmc.registry.G2Blocks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.world.level.Level;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Resolves the compass target: activated terminals by default, unactivated ones when
 * exploring, with the planned starter camp as the guaranteed fallback.
 */
public final class SignalCompassTargets {
	// Keep unexplored structures out of the paid facilities ledger. The chunk
	// palette lets us skip sections without a terminal, including newly generated sites.
	private static final Map<ServerLevel, Set<BlockPos>> discovered = new WeakHashMap<>();

	static void init() {
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) ->
				chunk.findBlocks(state -> state.is(G2Blocks.CAMP_TERMINAL),
						(pos, state) -> track(level, pos, true)));
	}

	public static void track(ServerLevel level, BlockPos pos, boolean present) {
		Set<BlockPos> known = discovered.computeIfAbsent(level, key -> new HashSet<>());
		if (present) known.add(pos.immutable());
		else known.remove(pos);
	}

	private SignalCompassTargets() {
	}

	public static BlockPos resolve(ServerLevel level, BlockPos origin, boolean exploring) {
		if (level == null || origin == null) {
			return null;
		}
		return select(exploring,
				() -> FacilityBindings.nearest(level, origin, true),
				() -> unexplored(level, origin),
				() -> Level.OVERWORLD.equals(level.dimension()) && !StarterCamp.data(level.getServer()).placed()
						? StarterCamp.planned(level) : null);
	}

	private static BlockPos unexplored(ServerLevel level, BlockPos origin) {
		var ledger = CampPurchases.data(level.getServer());
		Set<BlockPos> active = new HashSet<>();
		BlockPos nearest = null;
		for (CampSavedData.Camp camp : ledger.camps()) {
			if (!camp.dimension().equals(level.dimension())) {
				continue;
			}
			BlockPos pos = new BlockPos(camp.x(), camp.y(), camp.z());
			if (camp.active()) {
				active.add(pos);
			} else if (level.hasChunkAt(pos) && level.getBlockState(pos).is(G2Blocks.CAMP_TERMINAL)) {
				nearest = closest(nearest, pos, origin);
			}
		}
		for (BlockPos pos : discovered.getOrDefault(level, Set.of())) {
			if (active.contains(pos) || !terminalPresent(level, pos)) {
				continue;
			}
			nearest = closest(nearest, pos, origin);
		}
		BlockPos starter = StarterCamp.placedTerminal(level);
		if (starter != null && !active.contains(starter) && terminalPresent(level, starter)) {
			nearest = closest(nearest, starter, origin);
		}
		return nearest;
	}

	private static boolean terminalPresent(ServerLevel level, BlockPos pos) {
		return !level.hasChunkAt(pos) || level.getBlockState(pos).is(G2Blocks.CAMP_TERMINAL);
	}

	private static BlockPos closest(BlockPos best, BlockPos candidate, BlockPos origin) {
		if (best == null) {
			return candidate;
		}
		double distance = candidate.distSqr(origin);
		double bestDistance = best.distSqr(origin);
		if (distance < bestDistance
				|| (distance == bestDistance && candidate.compareTo(best) < 0)) {
			return candidate;
		}
		return best;
	}

	public static BlockPos select(boolean exploring, Supplier<BlockPos> active,
			Supplier<BlockPos> inactive, Supplier<BlockPos> planned) {
		if (!exploring) {
			return active.get();
		}
		BlockPos inactiveTarget = inactive.get();
		return inactiveTarget != null ? inactiveTarget : planned.get();
	}
}
