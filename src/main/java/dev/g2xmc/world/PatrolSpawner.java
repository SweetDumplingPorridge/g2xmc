package dev.g2xmc.world;

import dev.g2xmc.entity.Variant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Day, night and thunderstorm patrols. Region tier is derived from the distance to the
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
			var config = dev.g2xmc.config.ServerConfig.current().noise();
			boolean night = isPatrolNight(level) || HordeStorm.active(level);
			int seconds = night ? config.nightPatrolSeconds() : config.dayPatrolSeconds();
			if (seconds == 0 || !NoiseHordes.enabled(level)
					|| !NoiseHordes.vulnerable(player)) continue;
			var pos = player.blockPosition();
			int potential = HordeField.potential(level, pos);
			if (potential == 0 || level.getRandom().nextDouble() >= rate(seconds, potential)
					|| NoiseHordes.inCamp(level, pos) || !NoiseHordes.openColumn(level, pos)) continue;
			spawnPatrol(level, player, potential, night);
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

	static double rate(int seconds, int potential) {
		return seconds <= 0 ? 0 : Math.min(1, Math.min(potential, 96) / (24.0 * seconds));
	}

	static boolean tryDebug(ServerLevel level, ServerPlayer player) {
		var pos = player.blockPosition();
		int potential = HordeField.potential(level, pos);
		if (potential == 0 || !NoiseHordes.enabled(level) || player.isSpectator() || !player.isAlive()
				|| NoiseHordes.inCamp(level, pos) || !NoiseHordes.openColumn(level, pos)) return false;
		return spawnPatrol(level, player, potential, isPatrolNight(level) || HordeStorm.active(level));
	}

	private static boolean spawnPatrol(ServerLevel level, ServerPlayer player, int potential, boolean night) {
		int tier = tier(level, player.blockPosition());
		int count = switch (tier) {
			case 0 -> 2 + level.getRandom().nextInt(2);
			case 1 -> 3 + level.getRandom().nextInt(3);
			case 2 -> 5 + level.getRandom().nextInt(4);
			default -> 8 + level.getRandom().nextInt(5);
		};

		int cap = dev.g2xmc.config.ServerConfig.current().noise().hordeCap();
		count = Math.clamp((int) Math.round(count * Math.sqrt(potential / 24.0) * (night ? 1 : .65)), 1, Math.min(12, potential));
		count = Math.min(count, NoiseHordes.available(level, player.blockPosition(), cap > 0 ? cap : 18));
		boolean arrived = false;
		for (int i = 0; i < count; i++) {
			boolean elite = tier >= 2 && i == 0;
			boolean boss = tier >= 3 && i == 1;
			Variant variant = boss ? Variant.BRUTE : i == 0 ? Variant.RANGED : NecromorphSpawner.draw(level.getRandom());
			if (NecromorphSpawner.spawnNear(level, player.blockPosition(), 24, 36, variant, elite, boss,
					feet -> NoiseHordes.safeArrival(level, feet, true)) != null) arrived = true;
		}
		return arrived;
	}

	/** 0 = far from markers, 3 = next to a marker during a storm. */
	public static int tier(ServerLevel level, BlockPos pos) {
		double distance = MarkerRegistry.nearestDistance(level, pos);
		boolean storm = HordeStorm.active(level);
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
