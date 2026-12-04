package dev.g2xmc.world;

import dev.g2xmc.entity.Variant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Night / thunderstorm patrols. Region tier is derived from the distance to the
 * nearest active marker, so the world gets more dangerous near a marker.
 */
public final class PatrolSpawner {
	private PatrolSpawner() {
	}

	public static void onServerTick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) {
				continue;
			}
			long time = level.getGameTime() % 24000L;
			boolean night = time >= 13000L && time <= 23000L;
			boolean storm = level.isThundering();
			if (!night && !storm) {
				continue;
			}
			// Roughly one patrol every 4 minutes per player.
			if (level.getRandom().nextInt(240) != 0) {
				continue;
			}
			spawnPatrol(level, player);
		}
	}

	private static void spawnPatrol(ServerLevel level, ServerPlayer player) {
		int tier = tier(level, player.blockPosition());
		int count = switch (tier) {
			case 0 -> 2 + level.getRandom().nextInt(2);
			case 1 -> 3 + level.getRandom().nextInt(3);
			case 2 -> 5 + level.getRandom().nextInt(4);
			default -> 8 + level.getRandom().nextInt(5);
		};

		for (int i = 0; i < count; i++) {
			BlockPos spawn = NecromorphSpawner.surfaceNear(level, player.blockPosition(), 32, 64, level.getRandom());
			boolean elite = tier >= 2 && i == 0;
			boolean boss = tier >= 3 && i == 1;
			Variant variant = i % 3 == 0 ? Variant.RANGED : Variant.MELEE;
			NecromorphSpawner.spawn(level, spawn, variant, elite, boss);
		}
	}

	/** 0 = far from markers, 3 = next to a marker during a storm. */
	public static int tier(ServerLevel level, BlockPos pos) {
		double distance = MarkerRegistry.nearestDistance(level, pos);
		boolean storm = level.isThundering();
		if (distance <= 24 && storm) {
			return 3;
		}
		if (distance <= 64) {
			return 2;
		}
		if (distance <= 128) {
			return 1;
		}
		return 0;
	}
}
