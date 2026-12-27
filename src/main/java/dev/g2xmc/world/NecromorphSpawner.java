package dev.g2xmc.world;

import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.entity.Variant;
import java.util.function.Predicate;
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
			case LEAPER -> G2Entities.NECROMORPH_SPIDER;
			case BRUTE -> G2Entities.NECROMORPH_BRUTE;
			case MELEE -> G2Entities.NECROMORPH;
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

		boolean storm = HordeStorm.active(level);
		if (storm) {
			return placeNear(level, marker, 6, 12, Variant.BRUTE, true, true);
		}
		int count = Math.min(MARKER_SUMMON_CAP - existing, 2 + random.nextInt(3));
		boolean any = false;
		for (int i = 0; i < count; i++) {
			Variant variant = i == 0 ? Variant.RANGED : draw(random);
			any |= placeNear(level, marker, 6, 12, variant, true, false);
		}
		return any;
	}

	private static final Variant[] ROSTER = Variant.values();

	public static Variant draw(RandomSource random) {
		return ROSTER[random.nextInt(ROSTER.length)];
	}

	/** Search next to the site, never on a canopy, the fork or the Nether roof.
	 * Allow room for the actual scaled body before spawning the mob. */
	public static boolean placeNear(ServerLevel level, BlockPos origin, int min, int max, Variant role, boolean elite, boolean boss) {
		return spawnNear(level, origin, min, max, role, elite, boss, feet -> true) != null;
	}

	static Mob spawnNear(ServerLevel level, BlockPos origin, int min, int max, Variant role,
			boolean elite, boolean boss, Predicate<BlockPos> allowed) {
		return spawnNear(level, origin, min, max, role, elite, boss, allowed, 0, Math.PI * 2);
	}

	static Mob spawnNear(ServerLevel level, BlockPos origin, int min, int max, Variant role,
			boolean elite, boolean boss, Predicate<BlockPos> allowed, double startAngle, double arc) {
		double scale = boss ? 1.8 : elite ? 1.25 : 1.0;
		double width = scale * (role == Variant.LEAPER ? 1.4 : role == Variant.BRUTE ? 1.12 : .6);
		double height = scale * switch (role) {
			case STALKER -> 2.9;
			case BRUTE -> 2.2;
			case LEAPER -> .9;
			default -> 2.0;
		};
		for (int attempt = 0; attempt < 16; attempt++) {
			// Prefer different approaches, but keep looking on reachable ground at a cliff or shore.
			double angle = attempt < 10 ? startAngle + level.getRandom().nextDouble() * arc
					: level.getRandom().nextDouble() * Math.PI * 2;
			double r = min + level.getRandom().nextDouble() * (max - min);
			var column = origin.offset((int)Math.round(r*Math.cos(angle)), 0, (int)Math.round(r*Math.sin(angle)));
			if (!level.hasChunksAt(column.offset(-1, 0, -1), column.offset(1, 0, 1))) continue;
			for (int dy : GROUND_OFFSETS) {
				BlockPos feet = column.above(dy), floor = feet.below();
				if (!level.getBlockState(floor).isFaceSturdy(level, floor, net.minecraft.core.Direction.UP)) continue;
				var bounds = AABB.ofSize(new net.minecraft.world.phys.Vec3(feet.getX()+.5, feet.getY()+height/2+.001,
						feet.getZ()+.5), width, height, width);
				if (level.getWorldBorder().isWithinBounds(feet) && level.noCollision(null, bounds, true)
						&& !level.containsAnyLiquid(bounds) && allowed.test(feet)
						&& level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, bounds).isEmpty())
					return spawn(level, feet, role, elite, boss);
			}
		}
		return null;
	}

	private static final int[] GROUND_OFFSETS = {0, -1, 1, -2, 2, -3, -4};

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
