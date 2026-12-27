package dev.g2xmc.world.camp;

import dev.g2xmc.registry.G2Blocks;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;

/** Automatic rescue and the explicit bed-style spawn point share the travel safety check. */
public final class CampRecall {
	// One search per expired countdown. A stale camp cannot consume the
	// loading time of another camp, including one in the Overworld.
	private final Map<UUID, Integer> requested = new HashMap<>();

	public enum Result { ARRIVED, LOADING, UNAVAILABLE }

	public Result travel(ServerPlayer player, ServerLevel source, BlockPos origin, int waitingTicks) {
		var result = nearest(player, source, origin, waitingTicks);
		if (result != Result.UNAVAILABLE || source.dimension() == Level.OVERWORLD) return result;
		var overworld = source.getServer().overworld();
		double scale = DimensionType.getTeleportationScale(source.dimensionType(), overworld.dimensionType());
		return nearest(player, overworld, BlockPos.containing(origin.getX() * scale, origin.getY(),
				origin.getZ() * scale), waitingTicks);
	}

	private static BlockPos terminal(CampSavedData.Camp c) {
		return new BlockPos(c.x(), c.y(), c.z());
	}

	private Result nearest(ServerPlayer player, ServerLevel level, BlockPos origin, int waiting) {
		var candidates = CampPurchases.data(level.getServer()).camps().stream()
				.filter(c -> c.active() && c.dimension() == level.dimension())
				.sorted(Comparator.comparingDouble((CampSavedData.Camp c) -> terminal(c).distSqr(origin))
						.thenComparing(CampSavedData.Camp::campId)).toList();
		for (var c : candidates) {
			BlockPos pos = terminal(c);
			if (!level.getWorldBorder().isWithinBounds(pos)) continue;
			// A distant registered camp normally has no player ticket. Queue its small
			// neighbourhood instead of synchronously loading terrain on the server tick.
			if (!level.hasChunkAt(pos.offset(-1, 0, -1)) || !level.hasChunkAt(pos.offset(1, 0, 1))
					|| !level.hasChunkAt(pos.offset(-1, 0, 1)) || !level.hasChunkAt(pos.offset(1, 0, -1))) {
				int since = requested.computeIfAbsent(c.campId(), id -> waiting);
				if (waiting - since >= 100) continue;
				level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(pos), 1);
				return Result.LOADING;
			}
			if (!level.getBlockState(pos).is(G2Blocks.CAMP_TERMINAL)) continue;
			var landing = CampTravel.findLanding(level, pos);
			if (landing == null) continue;
			if (player.teleportTo(level, landing.getX() + .5, landing.getY(), landing.getZ() + .5,
					Set.of(), player.getYRot(), 0, true)) return Result.ARRIVED;
		}
		return Result.UNAVAILABLE;
	}

	static boolean setSpawn(ServerPlayer player, BlockPos terminal) {
		if (!(player.level() instanceof ServerLevel level) || validLanding(level, terminal) == null) return false;
		var point = LevelData.RespawnData.of(level.dimension(), terminal, player.getYRot(), 0);
		player.setRespawnPosition(new ServerPlayer.RespawnConfig(point, false), true);
		return true;
	}

	private static BlockPos validLanding(ServerLevel level, BlockPos terminal) {
		if (!level.getWorldBorder().isWithinBounds(terminal)
				|| !level.getBlockState(terminal).is(G2Blocks.CAMP_TERMINAL)) return null;
		var id = FacilityBindings.campAt(level, terminal);
		if (id == null || !CampPurchases.data(level.getServer()).camp(id).orElseThrow().active()) return null;
		return CampTravel.findLanding(level, terminal);
	}

	/** A removed, disabled or obstructed terminal falls back to normal vanilla resolution. */
	public static TeleportTransition respawn(ServerPlayer player, TeleportTransition.PostTeleportTransition after) {
		var config = player.getRespawnConfig();
		if (config == null || config.forced()) return null;
		var point = config.respawnData();
		var level = player.level().getServer().getLevel(point.dimension());
		if (level == null) return null;
		var landing = validLanding(level, point.pos());
		if (landing == null) return null;
		return new TeleportTransition(level, Vec3.atBottomCenterOf(landing), Vec3.ZERO, point.yaw(), 0, after);
	}
}
