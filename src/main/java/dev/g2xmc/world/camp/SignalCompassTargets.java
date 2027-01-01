package dev.g2xmc.world.camp;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

import dev.g2xmc.registry.G2Blocks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.world.level.Level;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * Resolves the compass target: activated terminals by default, unactivated ones when
 * exploring, with the planned starter camp as the guaranteed fallback.
 */
public final class SignalCompassTargets {
	// Keep unexplored structures out of the paid facilities ledger while still
	// preserving discovered terminals across chunk unloads and server restarts.

	static void init() {
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) ->
				chunk.findBlocks(state -> state.is(G2Blocks.CAMP_TERMINAL),
						(pos, state) -> track(level, pos, true)));
	}

	public static void track(ServerLevel level, BlockPos pos, boolean present) {
		if (level == null || pos == null || level.getServer() == null) {
			return;
		}
		SignalCompassData.data(level.getServer()).track(level.dimension(), pos, present);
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

	public static BlockPos marker(ServerLevel level, BlockPos origin) {
		var data = SignalCompassData.data(level.getServer());
		BlockPos nearest = null;
		for (var pos : data.markerPositions(level.dimension())) {
			if (level.hasChunkAt(pos)) {
				if (!(level.getBlockEntity(pos) instanceof dev.g2xmc.block.MarkerBlockEntity eye) || !eye.isActivated()) {
					data.marker(level.dimension(), pos, false);
					continue;
				}
				if (!dev.g2xmc.block.MarkerBlockEntity.isCore(level, pos)) continue;
			}
			nearest = closest(nearest, pos, origin);
		}
		return nearest;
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
			} else if (terminalPresent(level, pos)) {
				nearest = closest(nearest, pos, origin);
			}
		}
		MinecraftServer server = level.getServer();
		if (server != null) {
			for (BlockPos pos : SignalCompassData.data(server).terminalPositions(level.dimension())) {
				if (active.contains(pos) || !terminalPresent(level, pos)) {
					continue;
				}
				nearest = closest(nearest, pos, origin);
			}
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
