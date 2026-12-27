package dev.g2xmc.world.camp;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import dev.g2xmc.G2xmc;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.workstation.WorkstationBlocks;
import dev.g2xmc.block.StationBlock;
import net.minecraft.core.Direction;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Guarantees one unactivated camp terminal near the overworld spawn.
 *
 * <p>The plan is persisted before any chunk is inspected. Queries never load
 * chunks: only already-loaded candidate areas are built, and the build is
 * idempotent across chunk unload and server restart.
 */
public final class StarterCamp {
	public static final int SEARCH_RADIUS = 128;
	public static final int MIN_SPAWN_DISTANCE = 24;

	private static final int[] RING_RADII = { 26, 40, 72, 104, 120 };
	private static final int DIRECTIONS = 8;
	private static final int TEMPLATE_SIZE = 7;
	private static final int ORIGIN_OFFSET = 3;
	private static final int TEMPLATE_TOP = 3;
	private static final int TERMINAL_LOCAL_X = 3;
	private static final int TERMINAL_LOCAL_Y = 1;
	private static final int TERMINAL_LOCAL_Z = 5;
	private static final int RAMP_MAX = 12;
	private static final int FOUNDATION_MAX_DEPTH = 6;
	private static final int RETRY_INTERVAL_TICKS = 100;
	private static final String TEMPLATE_ID = "field_sites/supply_camp/core";

	private StarterCamp() {
	}

	public static void init() {
		// Fabric's GameTest run sets this property. Do not auto-build in the
		// shared GameTest world; tests call the explicit helpers instead.
		if (System.getProperty("fabric-api.gametest") != null) {
			return;
		}
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				server.execute(() -> ensure(server.overworld())));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % RETRY_INTERVAL_TICKS != 0) {
				return;
			}
			if (server.getPlayerList().getPlayers().isEmpty()) {
				return;
			}
			ensure(server.overworld());
		});
	}

	static StarterCampData data(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(StarterCampData.TYPE);
	}

	/**
	 * Returns the persisted planned terminal without loading any chunk. Before
	 * placement its Y is the spawn Y; placement updates it to the real Y.
	 */
	public static BlockPos planned(ServerLevel level) {
		Objects.requireNonNull(level, "level");
		MinecraftServer server = level.getServer();
		if (server != null && !Level.OVERWORLD.equals(level.dimension())) {
			return planned(server.overworld());
		}
		BlockPos spawn = level.getRespawnData().pos();
		if (server != null) {
			StarterCampData data = data(server);
			StarterCampData.Plan plan = data.plan();
			if (plan != null && plan.dimension().equals(level.dimension())) {
				return new BlockPos(plan.x(), plan.y(), plan.z());
			}
		}
		List<BlockPos> candidates = candidates(spawn);
		BlockPos terminal = terminalOf(candidates.get(0));
		int y = spawn.getY();
		if (server != null && Level.OVERWORLD.equals(level.dimension())) {
			data(server).setPlan(level.dimension(), terminal.getX(), y, terminal.getZ(), 0);
		}
		return new BlockPos(terminal.getX(), y, terminal.getZ());
	}

	/**
	 * Returns the placed starter terminal without loading chunks, or null when the
	 * starter camp has not been placed in this level's dimension.
	 */
	public static BlockPos placedTerminal(ServerLevel level) {
		Objects.requireNonNull(level, "level");
		MinecraftServer server = level.getServer();
		if (server == null) {
			return null;
		}
		StarterCampData data = data(server);
		StarterCampData.Plan plan = data.plan();
		if (!data.placed() || plan == null || !plan.dimension().equals(level.dimension())) {
			return null;
		}
		return new BlockPos(plan.x(), plan.y(), plan.z());
	}

	/**
	 * Places the starter camp once, using only chunks that are already loaded.
	 */
	public static boolean ensure(ServerLevel level) {
		if (level == null || !Level.OVERWORLD.equals(level.dimension())) {
			return false;
		}
		MinecraftServer server = level.getServer();
		if (server == null) {
			return false;
		}
		StarterCampData data = data(server);
		if (data.placed()) {
			return true;
		}
		BlockPos spawn = level.getRespawnData().pos();
		List<BlockPos> candidates = candidates(spawn);
		int start = 0;
		StarterCampData.Plan plan = data.plan();
		if (plan != null && plan.dimension().equals(level.dimension())
				&& plan.candidate() >= 0 && plan.candidate() < candidates.size()) {
			start = plan.candidate();
		}
		int pending = -1;
		for (int step = 0; step < candidates.size(); step++) {
			int index = (start + step) % candidates.size();
			BlockPos center = candidates.get(index);
			if (!footprintLoaded(level, center)) {
				if (pending < 0) pending = index;
				continue;
			}
			BlockPos existing = findExistingTerminal(level, center);
			if (existing != null) {
				data.markPlaced(level.dimension(), existing.getX(), existing.getY(),
						existing.getZ(), index);
				return true;
			}
			Site site = evaluate(level, center, spawn, true);
			if (site == null) {
				continue;
			}
			if (build(level, site)) {
				data.markPlaced(level.dimension(),
						site.originX() + TERMINAL_LOCAL_X,
						site.floorY() + TERMINAL_LOCAL_Y,
						site.originZ() + TERMINAL_LOCAL_Z,
						index);
				return true;
			}
		}
		// Point the explorer to an untested candidate, never to a rejected footprint.
		if (pending >= 0) {
			BlockPos next = terminalOf(candidates.get(pending));
			data.setPlan(level.dimension(), next.getX(), spawn.getY(), next.getZ(), pending);
		}
		return false;
	}

	/** Explicit placement helper for tests/tools; still validates natural ground. */
	public static boolean placeAt(ServerLevel level, BlockPos center) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(center, "center");
		if (findExistingTerminal(level, center) != null) {
			return true;
		}
		Site site = evaluate(level, center, level.getRespawnData().pos(), false);
		return site != null && build(level, site);
	}

	private static List<BlockPos> candidates(BlockPos spawn) {
		List<BlockPos> out = new ArrayList<>(RING_RADII.length * DIRECTIONS);
		int spin = Math.floorMod(spawn.getX() * 31 + spawn.getZ() * 17, DIRECTIONS);
		for (int radius : RING_RADII) {
			for (int i = 0; i < DIRECTIONS; i++) {
				int direction = (i + spin) % DIRECTIONS;
				double angle = direction * (Math.PI * 2.0 / DIRECTIONS);
				int x = spawn.getX() + (int) Math.round(Math.cos(angle) * radius);
				int z = spawn.getZ() + (int) Math.round(Math.sin(angle) * radius);
				out.add(new BlockPos(x, spawn.getY(), z));
			}
		}
		return out;
	}

	private static BlockPos terminalOf(BlockPos center) {
		return new BlockPos(center.getX(), center.getY(),
				center.getZ() + (TERMINAL_LOCAL_Z - ORIGIN_OFFSET));
	}

	private static boolean footprintLoaded(ServerLevel level, BlockPos center) {
		int originX = center.getX() - ORIGIN_OFFSET;
		int originZ = center.getZ() - ORIGIN_OFFSET;
		return level.hasChunksAt(originX - 1, originZ - 1,
				originX + TEMPLATE_SIZE, originZ + TEMPLATE_SIZE);
	}

	private static BlockPos findExistingTerminal(ServerLevel level, BlockPos center) {
		int originX = center.getX() - ORIGIN_OFFSET;
		int originZ = center.getZ() - ORIGIN_OFFSET;
		int minSurface = Integer.MAX_VALUE;
		int maxSurface = Integer.MIN_VALUE;
		int[] heights = new int[TEMPLATE_SIZE * TEMPLATE_SIZE];
		int index = 0;
		for (int dx = 0; dx < TEMPLATE_SIZE; dx++) {
			for (int dz = 0; dz < TEMPLATE_SIZE; dz++) {
				int surface = groundSurfaceY(level, originX + dx, originZ + dz);
				heights[index++] = surface;
				minSurface = Math.min(minSurface, surface);
				maxSurface = Math.max(maxSurface, surface);
			}
		}
		int bottom = Math.max(minSurface - 2, maxSurface - 8);
		int top = maxSurface + 8;
		index = 0;
		for (int dx = 0; dx < TEMPLATE_SIZE; dx++) {
			for (int dz = 0; dz < TEMPLATE_SIZE; dz++) {
				int surface = heights[index++];
				int lower = Math.min(bottom, surface - 2);
				for (int y = lower; y <= top; y++) {
					BlockPos pos = new BlockPos(originX + dx, y, originZ + dz);
					if (level.getBlockState(pos).is(G2Blocks.CAMP_TERMINAL)) {
						return pos;
					}
				}
			}
		}
		return null;
	}

	private static Site evaluate(ServerLevel level, BlockPos center, BlockPos spawn, boolean auto) {
		int originX = center.getX() - ORIGIN_OFFSET;
		int originZ = center.getZ() - ORIGIN_OFFSET;
		if (auto) {
			long dx = (long) center.getX() - spawn.getX();
			long dz = (long) center.getZ() - spawn.getZ();
			long distanceSq = dx * dx + dz * dz;
			if (distanceSq < (long) MIN_SPAWN_DISTANCE * MIN_SPAWN_DISTANCE
					|| distanceSq > (long) SEARCH_RADIUS * SEARCH_RADIUS) {
				return null;
			}
			if (spawn.getX() >= originX - 1 && spawn.getX() <= originX + TEMPLATE_SIZE
					&& spawn.getZ() >= originZ - 1 && spawn.getZ() <= originZ + TEMPLATE_SIZE) {
				return null;
			}
			MinecraftServer server = level.getServer();
			if (server != null) {
				for (CampSavedData.Camp camp : CampPurchases.data(server).camps()) {
					if (camp.dimension().equals(level.dimension())
							&& Math.abs(camp.x() - center.getX()) <= 24
							&& Math.abs(camp.z() - center.getZ()) <= 24) {
						return null;
					}
				}
			}
		}

		int minSurface = Integer.MAX_VALUE;
		int maxSurface = Integer.MIN_VALUE;
		for (int dx = 0; dx < TEMPLATE_SIZE; dx++) {
			for (int dz = 0; dz < TEMPLATE_SIZE; dz++) {
				int surface = groundSurfaceY(level, originX + dx, originZ + dz);
				minSurface = Math.min(minSurface, surface);
				maxSurface = Math.max(maxSurface, surface);
			}
		}
		int floorY = maxSurface;
		int bottom = Math.max(minSurface - 2, floorY - 6);
		int top = floorY + 4;
		for (int x = originX - 1; x <= originX + TEMPLATE_SIZE; x++) {
			for (int z = originZ - 1; z <= originZ + TEMPLATE_SIZE; z++) {
				for (int y = bottom; y <= top; y++) {
					BlockPos pos = new BlockPos(x, y, z);
					if (!isNaturalOrPassable(level, pos, level.getBlockState(pos))) {
						return null;
					}
				}
			}
		}

		SidePlan best = null;
		long bestDistance = Long.MAX_VALUE;
		for (int side = 0; side < 4; side++) {
			SidePlan plan = previewRamp(level, originX, originZ, floorY, side);
			if (plan == null) {
				continue;
			}
			int[] sidePoint = sideColumn(originX, originZ, side, 0, 1);
			long sx = (long) sidePoint[0] - spawn.getX();
			long sz = (long) sidePoint[1] - spawn.getZ();
			long distanceSq = sx * sx + sz * sz;
			if (best == null || plan.score() < best.score()
					|| (plan.score() == best.score() && distanceSq < bestDistance)) {
				best = plan;
				bestDistance = distanceSq;
			}
		}
		if (best == null) {
			return null;
		}
		return new Site(originX, originZ, floorY, best.steps());
	}

	private static SidePlan previewRamp(ServerLevel level, int originX, int originZ,
			int floorY, int side) {
		List<BlockPos> steps = new ArrayList<>();
		long score = 0;
		for (int d = 1; d <= RAMP_MAX + 1; d++) {
			if (!rampSliceLoaded(level, originX, originZ, side, d)) {
				return null;
			}
			int desiredStanding = floorY + 1 - d;
			boolean placedAny = false;
			boolean reachedWater = false;
			for (int offset = -1; offset <= 1; offset++) {
				int[] column = sideColumn(originX, originZ, side, offset, d);
				int x = column[0];
				int z = column[1];
				int surface = groundSurfaceY(level, x, z);
				if (d <= 3) {
					score += surface;
				}
				BlockPos topPos = new BlockPos(x, surface - 1, z);
				BlockState topState = level.getBlockState(topPos);
				boolean solidTop = !topState.is(Blocks.WATER)
						&& !topState.is(Blocks.LAVA) && !topState.isAir();
				if (solidTop && surface > desiredStanding + 2) {
					return null;
				}
				if (solidTop && surface >= desiredStanding) {
					continue;
				}
				if (d > RAMP_MAX) {
					return null;
				}
				int stepY = floorY - d;
				BlockPos stepPos = new BlockPos(x, stepY, z);
				BlockState stepState = level.getBlockState(stepPos);
				if (stepState.is(Blocks.LAVA)
						|| !isNaturalOrPassable(level, stepPos, stepState)) {
					return null;
				}
				for (int h = 1; h <= 2; h++) {
					BlockPos up = stepPos.offset(0, h, 0);
					if (!isNaturalOrPassable(level, up, level.getBlockState(up))) {
						return null;
					}
				}
				steps.add(stepPos);
				placedAny = true;
				if (stepState.is(Blocks.WATER)) {
					reachedWater = true;
				}
			}
			if (reachedWater || !placedAny) {
				return new SidePlan(side, List.copyOf(steps), score);
			}
		}
		return null;
	}

	private static boolean rampSliceLoaded(ServerLevel level, int originX, int originZ,
			int side, int distance) {
		int centerX = originX + ORIGIN_OFFSET;
		int centerZ = originZ + ORIGIN_OFFSET;
		int farX = originX + TEMPLATE_SIZE - 1;
		int farZ = originZ + TEMPLATE_SIZE - 1;
		return switch (side) {
			case 0 -> level.hasChunksAt(centerX - 1, originZ - distance,
					centerX + 1, originZ - distance);
			case 1 -> level.hasChunksAt(farX + distance, centerZ - 1,
					farX + distance, centerZ + 1);
			case 2 -> level.hasChunksAt(centerX - 1, farZ + distance,
					centerX + 1, farZ + distance);
			default -> level.hasChunksAt(originX - distance, centerZ - 1,
					originX - distance, centerZ + 1);
		};
	}

	private static int[] sideColumn(int originX, int originZ, int side,
			int offset, int distance) {
		int centerX = originX + ORIGIN_OFFSET;
		int centerZ = originZ + ORIGIN_OFFSET;
		int farX = originX + TEMPLATE_SIZE - 1;
		int farZ = originZ + TEMPLATE_SIZE - 1;
		return switch (side) {
			case 0 -> new int[] { centerX + offset, originZ - distance };
			case 1 -> new int[] { farX + distance, centerZ + offset };
			case 2 -> new int[] { centerX + offset, farZ + distance };
			default -> new int[] { originX - distance, centerZ + offset };
		};
	}

	private static boolean build(ServerLevel level, Site site) {
		BlockPos origin = new BlockPos(site.originX(), site.floorY(), site.originZ());
		BlockPos terminal = new BlockPos(
				site.originX() + TERMINAL_LOCAL_X,
				site.floorY() + TERMINAL_LOCAL_Y,
				site.originZ() + TERMINAL_LOCAL_Z);
		if (level.getBlockState(terminal).is(G2Blocks.CAMP_TERMINAL)) {
			return true;
		}
		buildFoundation(level, site);
		MinecraftServer server = level.getServer();
		StructureTemplate template = server == null ? null
				: server.getStructureManager().get(G2xmc.id(TEMPLATE_ID)).orElse(null);
		boolean placed = false;
		if (template != null) {
			StructurePlaceSettings settings = new StructurePlaceSettings();
			placed = template.placeInWorld(level, origin, origin, settings,
					level.getRandom(), 3);
		}
		if (!placed) {
			if (template != null) {
				G2xmc.LOGGER.warn("starter camp template failed to place at {}", origin);
			}
			for (int dx = 0; dx < TEMPLATE_SIZE; dx++) {
				for (int dz = 0; dz < TEMPLATE_SIZE; dz++) {
					level.setBlockAndUpdate(origin.offset(dx, 0, dz),
							Blocks.COARSE_DIRT.defaultBlockState());
				}
			}
		} else {
			// Resolve the existing template's jigsaw connectors to their final states.
			level.setBlockAndUpdate(origin.offset(3, 0, 3),
					Blocks.COARSE_DIRT.defaultBlockState());
			level.setBlockAndUpdate(origin.offset(0, 1, 3),
					Blocks.AIR.defaultBlockState());
			level.setBlockAndUpdate(origin.offset(6, 1, 3),
					Blocks.AIR.defaultBlockState());
			// The original fence posts, hay and flag face the new consoles. Leave a
			// two-block aisle and move the flag to the shelter's corner post.
			var air = Blocks.AIR.defaultBlockState();
			level.setBlockAndUpdate(origin.offset(0, 1, 5), air);
			level.setBlockAndUpdate(origin.offset(2, 1, 5), air);
			level.setBlockAndUpdate(origin.offset(4, 1, 2), air);
			level.setBlockAndUpdate(origin.offset(5, 1, 2), air);
			level.setBlockAndUpdate(origin.offset(5, 2, 2), air);
			for (int h = 1; h <= 3; h++) {
				level.setBlockAndUpdate(origin.offset(6, h, 1), air);
				level.setBlockAndUpdate(origin.offset(6, h, 4), Blocks.OAK_LOG.defaultBlockState());
			}
			level.setBlockAndUpdate(origin.offset(6, 3, 5), level.getBlockState(origin.offset(6, 3, 2)));
			level.setBlockAndUpdate(origin.offset(6, 3, 2), air);
		}
		level.setBlockAndUpdate(terminal, G2Blocks.CAMP_TERMINAL.defaultBlockState());
		// Only the guaranteed camp gets this row. Keep the shared field-site template, chest,
		// connectors and centre walkways intact. Three bound stations use the terminal's free claims.
		Block[] north = {WorkstationBlocks.ARMOR, WorkstationBlocks.WEAPON, WorkstationBlocks.RESPEC};
		Block[] south = {WorkstationBlocks.MARKET, WorkstationBlocks.WAREHOUSE, WorkstationBlocks.BOARD};
		for (int i = 0; i < 3; i++) {
			level.setBlockAndUpdate(origin.offset(4 + i, 1, 0),
					north[i].defaultBlockState().setValue(StationBlock.FACING, Direction.SOUTH));
			level.setBlockAndUpdate(origin.offset(i, 1, 6),
					south[i].defaultBlockState().setValue(StationBlock.FACING, Direction.NORTH));
		}
		level.setBlockAndUpdate(origin.offset(0, 1, 4),
				G2Blocks.TRAVEL_BEACON.defaultBlockState().setValue(StationBlock.FACING, Direction.EAST));
		level.setBlockAndUpdate(origin.offset(6, 1, 2),
				G2Blocks.DISASSEMBLY_MACHINE.defaultBlockState().setValue(StationBlock.FACING, Direction.WEST));
		for (BlockPos step : site.rampSteps()) {
			level.setBlockAndUpdate(step, Blocks.COARSE_DIRT.defaultBlockState());
			for (int h = 1; h <= 2; h++) {
				BlockPos up = step.offset(0, h, 0);
				BlockState state = level.getBlockState(up);
				if (state.getBlock() instanceof LeavesBlock
						|| state.getBlock() instanceof RotatedPillarBlock) {
					level.setBlockAndUpdate(up, Blocks.AIR.defaultBlockState());
				}
			}
		}
		return true;
	}

	private static void buildFoundation(ServerLevel level, Site site) {
		int floorY = site.floorY();
		for (int dx = 0; dx < TEMPLATE_SIZE; dx++) {
			for (int dz = 0; dz < TEMPLATE_SIZE; dz++) {
				int x = site.originX() + dx;
				int z = site.originZ() + dz;
				boolean waterColumn = level.getBlockState(new BlockPos(x, floorY - 1, z))
						.is(Blocks.WATER);
				int depth = waterColumn ? 1 : FOUNDATION_MAX_DEPTH;
				for (int i = 1; i <= depth; i++) {
					BlockPos pos = new BlockPos(x, floorY - i, z);
					if (isReplaceableForFoundation(level, pos, level.getBlockState(pos))) {
						level.setBlockAndUpdate(pos, Blocks.COARSE_DIRT.defaultBlockState());
					} else {
						break;
					}
				}
			}
		}
	}

	private static boolean isReplaceableForFoundation(ServerLevel level, BlockPos pos,
			BlockState state) {
		if (state.isAir() || state.is(Blocks.WATER)) {
			return true;
		}
		Block block = state.getBlock();
		if (block instanceof LeavesBlock || block instanceof RotatedPillarBlock) {
			return true;
		}
		if (isNaturalGround(state)) {
			return false;
		}
		return state.getCollisionShape(level, pos).isEmpty();
	}

	private static int groundSurfaceY(ServerLevel level, int x, int z) {
		int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
		for (int scanned = 0; scanned < 32 && y >= -128; scanned++, y--) {
			BlockPos pos = new BlockPos(x, y, z);
			BlockState state = level.getBlockState(pos);
			if (state.isAir()) {
				continue;
			}
			if (state.is(Blocks.WATER) || state.is(Blocks.LAVA)) {
				return y + 1;
			}
			Block block = state.getBlock();
			if (block instanceof LeavesBlock || block instanceof RotatedPillarBlock) {
				continue;
			}
			if (isNaturalGround(state)) {
				return y + 1;
			}
			if (state.getCollisionShape(level, pos).isEmpty()) {
				continue;
			}
			return y + 1;
		}
		return y + 1;
	}

	private static boolean isNaturalOrPassable(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.isAir() || state.is(Blocks.WATER)) {
			return true;
		}
		if (state.is(Blocks.LAVA)) {
			return false;
		}
		if (level.getBlockEntity(pos) != null) {
			return false;
		}
		Block block = state.getBlock();
		if (block instanceof LeavesBlock || block instanceof RotatedPillarBlock) {
			return true;
		}
		if (isNaturalGround(state)) {
			return true;
		}
		return state.getCollisionShape(level, pos).isEmpty();
	}

	private static boolean isNaturalGround(BlockState state) {
		return state.is(Blocks.GRASS_BLOCK)
				|| state.is(Blocks.DIRT)
				|| state.is(Blocks.COARSE_DIRT)
				|| state.is(Blocks.ROOTED_DIRT)
				|| state.is(Blocks.DIRT_PATH)
				|| state.is(Blocks.FARMLAND)
				|| state.is(Blocks.PODZOL)
				|| state.is(Blocks.MYCELIUM)
				|| state.is(Blocks.MUD)
				|| state.is(Blocks.PACKED_MUD)
				|| state.is(Blocks.CLAY)
				|| state.is(Blocks.GRAVEL)
				|| state.is(Blocks.SAND)
				|| state.is(Blocks.RED_SAND)
				|| state.is(Blocks.SANDSTONE)
				|| state.is(Blocks.RED_SANDSTONE)
				|| state.is(Blocks.STONE)
				|| state.is(Blocks.GRANITE)
				|| state.is(Blocks.DIORITE)
				|| state.is(Blocks.ANDESITE)
				|| state.is(Blocks.DEEPSLATE)
				|| state.is(Blocks.TUFF)
				|| state.is(Blocks.CALCITE)
				|| state.is(Blocks.DRIPSTONE_BLOCK)
				|| state.is(net.minecraft.tags.BlockTags.TERRACOTTA)
				|| state.is(Blocks.SNOW_BLOCK)
				|| state.is(Blocks.SNOW)
				|| state.is(Blocks.POWDER_SNOW)
				|| state.is(Blocks.ICE)
				|| state.is(Blocks.PACKED_ICE)
				|| state.is(Blocks.BLUE_ICE)
				|| state.is(Blocks.MOSS_BLOCK);
	}

	private record SidePlan(int side, List<BlockPos> steps, long score) {
	}

	private record Site(int originX, int originZ, int floorY, List<BlockPos> rampSteps) {
	}
}
