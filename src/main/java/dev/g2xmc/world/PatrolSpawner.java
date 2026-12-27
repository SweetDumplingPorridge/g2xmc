package dev.g2xmc.world;

import dev.g2xmc.entity.Variant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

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
			if (!isPatrolNight(level) && !level.isThundering()) {
				continue;
			}
			// Quiet nights still bring occasional patrols. Gunfire is handled independently.
			if (level.getRandom().nextInt(90) != 0 || !NoiseHordes.enabled(level)
					|| !NoiseHordes.vulnerable(player) || NoiseHordes.inCamp(level, player.blockPosition())
					|| !NoiseHordes.openColumn(level, player.blockPosition())) {
				continue;
			}
			spawnPatrol(level, player);
		}
	}

	/** Whether this level's time is in the patrol window. Thunder is checked separately. */
	public static boolean isPatrolNight(ServerLevel level) {
		// Sleeping and /time change the Overworld sky clock, not the elapsed ticks.
		// Keep the existing timing outside the Overworld, where a clock may not exist.
		long time = Level.OVERWORLD.equals(level.dimension())
				? Math.floorMod(level.getDefaultClockTime(), 24000L)
				: level.getGameTime() % 24000L;
		return time >= 13000L && time <= 23000L;
	}

	private static void spawnPatrol(ServerLevel level, ServerPlayer player) {
		int tier = tier(level, player.blockPosition());
		int count = switch (tier) {
			case 0 -> 2 + level.getRandom().nextInt(2);
			case 1 -> 3 + level.getRandom().nextInt(3);
			case 2 -> 5 + level.getRandom().nextInt(4);
			default -> 8 + level.getRandom().nextInt(5);
		};

		int cap = dev.g2xmc.config.ServerConfig.current().noise().hordeCap();
		count = Math.min(count, NoiseHordes.available(level, player.blockPosition(), cap > 0 ? cap : 18));
		for (int i = 0; i < count; i++) {
			boolean elite = tier >= 2 && i == 0;
			boolean boss = tier >= 3 && i == 1;
			Variant variant = boss ? Variant.BRUTE : i == 0 ? Variant.RANGED : NecromorphSpawner.draw(level.getRandom());
			NecromorphSpawner.spawnNear(level, player.blockPosition(), 24, 36, variant, elite, boss,
					feet -> NoiseHordes.safeArrival(level, feet, true));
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
