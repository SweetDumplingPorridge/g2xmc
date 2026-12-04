package dev.g2xmc.world;

import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.entity.Variant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** Spawns necromorphs for markers, patrols and conversions. */
public final class NecromorphSpawner {
	private static final int MARKER_SUMMON_CAP = 8;

	private NecromorphSpawner() {
	}

	public static Mob spawn(ServerLevel level, BlockPos pos, Variant variant, boolean elite, boolean boss) {
		var type = switch (variant) {
			case RANGED -> G2Entities.NECROMORPH_SKELETON;
			case BOMBER -> G2Entities.NECROMORPH_CREEPER;
			case STALKER -> G2Entities.NECROMORPH_ENDERMAN;
			case BRUTE, MELEE -> G2Entities.NECROMORPH;
		};
		return spawnBody(level, pos, type, variant, elite, boss);
	}

	/** Spawns a specific body type (used by demos and structures). */
	public static Mob spawnBody(ServerLevel level, BlockPos pos,
			net.minecraft.world.entity.EntityType<? extends Mob> type,
			Variant variant, boolean elite, boolean boss) {
		Mob entity = type.spawn(level, pos, EntitySpawnReason.EVENT);
		if (entity == null) {
			return null;
		}
		Necromorphs.init(entity, variant);
		if (boss) {
			Necromorphs.makeBoss(entity);
		} else if (elite) {
			Necromorphs.makeElite(entity);
		}
		return entity;
	}

	/**
	 * Marker summon. Returns true only when at least one necromorph actually
	 * spawned, which decides whether the marker gets a long or a short cooldown.
	 */
	public static boolean summonAtMarker(ServerLevel level, BlockPos marker, RandomSource random) {
		Player nearest = nearestPlayer(level, marker, 24.0);
		if (nearest == null) {
			return false;
		}
		AABB area = AABB.ofSize(net.minecraft.world.phys.Vec3.atCenterOf(marker), 32, 16, 32);
		int existing = level.getEntitiesOfClass(Mob.class, area, mob -> mob instanceof NecromorphMob).size();
		if (existing >= MARKER_SUMMON_CAP) {
			return false;
		}

		boolean storm = level.isThundering();
		if (storm) {
			BlockPos spawn = surfaceNear(level, marker, 6, 12, random);
			return spawn(level, spawn, Variant.BRUTE, true, true) != null;
		}
		int count = 2 + random.nextInt(3);
		boolean any = false;
		for (int i = 0; i < count; i++) {
			BlockPos spawn = surfaceNear(level, marker, 6, 12, random);
			Variant variant = i == 0 ? Variant.RANGED : Variant.MELEE;
			any |= spawn(level, spawn, variant, true, false) != null;
		}
		return any;
	}

	public static BlockPos surfaceNear(ServerLevel level, BlockPos center, int min, int max, RandomSource random) {
		double angle = random.nextDouble() * Math.PI * 2;
		double distance = min + random.nextDouble() * (max - min);
		int x = center.getX() + (int) Math.round(Math.cos(angle) * distance);
		int z = center.getZ() + (int) Math.round(Math.sin(angle) * distance);
		int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
		return new BlockPos(x, y, z);
	}

	public static Player nearestPlayer(ServerLevel level, BlockPos pos, double radius) {
		ServerPlayer best = null;
		double bestSq = radius * radius;
		for (ServerPlayer player : level.players()) {
			double d = player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
			if (d <= bestSq) {
				bestSq = d;
				best = player;
			}
		}
		return best;
	}
}
