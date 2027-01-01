package dev.g2xmc.world.camp;

import dev.g2xmc.block.CampTerminalBlock;
import dev.g2xmc.registry.G2Blocks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;

public final class StarterCampGameTest {
	@GameTest(maxTicks = 40)
	public void plannedPositionIsPersistedWithinSearchRadius(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		StarterCampData original = StarterCamp.data(server);
		BlockPos spawn = level.getRespawnData().pos();
		try {
			server.getDataStorage().set(StarterCampData.TYPE, new StarterCampData());
			BlockPos first = StarterCamp.planned(level);
			BlockPos second = StarterCamp.planned(level);
			helper.assertTrue(first.equals(second), "planned position must be stable");
			long dx = (long) first.getX() - spawn.getX();
			long dz = (long) first.getZ() - spawn.getZ();
			long distanceSq = dx * dx + dz * dz;
			helper.assertTrue(distanceSq >= (long) StarterCamp.MIN_SPAWN_DISTANCE
					* StarterCamp.MIN_SPAWN_DISTANCE,
					"planned position must stay away from the spawn landing point");
			helper.assertTrue(distanceSq <= (long) StarterCamp.SEARCH_RADIUS
					* StarterCamp.SEARCH_RADIUS,
					"planned position must stay within the search radius");
			helper.assertTrue(first.getX() != spawn.getX() || first.getZ() != spawn.getZ(),
					"planned position must not be the spawn block itself");

			StarterCampData reloaded = StarterCamp.data(server).roundTrip();
			StarterCampData.Plan plan = reloaded.plan();
			helper.assertTrue(plan != null, "the plan must survive the save codec");
			helper.assertTrue(plan.x() == first.getX() && plan.z() == first.getZ(),
					"the persisted X/Z must match planned()");
			helper.assertTrue(plan.dimension().equals(level.dimension()),
					"the persisted dimension must match the overworld");

			StarterCampData placed = new StarterCampData();
			placed.markPlaced(level.dimension(), first.getX(), 70, first.getZ(), 3);
			StarterCampData placedReloaded = placed.roundTrip();
			helper.assertTrue(placedReloaded.placed(), "placed flag must survive the save codec");
			StarterCampData.Plan placedPlan = placedReloaded.plan();
			helper.assertTrue(placedPlan != null && placedPlan.x() == first.getX()
							&& placedPlan.y() == 70 && placedPlan.z() == first.getZ()
							&& placedPlan.candidate() == 3,
					"placed plan coordinates and candidate must survive the save codec");
		} finally {
			server.getDataStorage().set(StarterCampData.TYPE, original);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void starterCampBuildsTemplateAndStaysUnactivated(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		BlockPos center = helper.absolutePos(new BlockPos(8, 8, 8));
		int groundY = center.getY();
		buildFlatGround(level, center, 7, groundY);
		BlockPos terminal = new BlockPos(center.getX(), groundY + 1, center.getZ() + 2);
		BlockPos floor = new BlockPos(center.getX(), groundY, center.getZ());
		BlockPos chest = new BlockPos(center.getX() - 2, groundY + 1, center.getZ() - 2);

		helper.assertTrue(StarterCamp.placeAt(level, center),
				"starter camp must place on clear natural flat ground");
		helper.assertTrue(level.getBlockState(terminal).is(G2Blocks.CAMP_TERMINAL),
				"terminal must be at the planned local offset");
		helper.assertTrue(level.getBlockState(floor).is(Blocks.COARSE_DIRT),
				"the reused supply-camp core floor must be present");
		helper.assertTrue(level.getBlockState(chest).is(Blocks.CHEST),
				"the reused supply-camp core chest must be present");
		helper.assertTrue(level.getBlockState(chest.above()).isAir()
				&& !net.minecraft.world.level.block.ChestBlock.isChestBlockedAt(level, chest), "starter chest lid needs clearance");
		helper.assertTrue(level.getBlockEntity(chest) instanceof RandomizableContainerBlockEntity,
				"the core chest must keep its container entity");
		helper.assertTrue(CampTerminalBlock.campAt(server, level, terminal).isEmpty(),
				"the starter terminal must remain unactivated");

		int terminals = 0;
		int chests = 0;
		var stations = new java.util.HashSet<net.minecraft.world.level.block.Block>();
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, 0, -3),
				center.offset(3, 4, 3))) {
			var state = level.getBlockState(pos);
			helper.assertFalse(state.is(Blocks.JIGSAW),
					"template jigsaw connector left at " + pos);
			if (state.is(G2Blocks.CAMP_TERMINAL)) {
				terminals++;
			}
			if (state.getBlock() instanceof dev.g2xmc.block.StationBlock) {
				stations.add(state.getBlock());
				var front = pos.relative(state.getValue(dev.g2xmc.block.StationBlock.FACING));
				helper.assertTrue(Math.abs(front.getX() - center.getX()) <= 3
								&& Math.abs(front.getZ() - center.getZ()) <= 3
								&& level.getBlockState(front).isAir() && level.getBlockState(front.above()).isAir(),
						"blocked or outward-facing console " + state + " at " + pos);
			}
			if (state.is(Blocks.CHEST)) {
				chests++;
			}
		}
		helper.assertTrue(terminals == 1, "expected exactly one terminal, found " + terminals);
		helper.assertTrue(stations.size() == 8 && !stations.contains(G2Blocks.DISASSEMBLY_MACHINE) && stations.contains(G2Blocks.TRAVEL_BEACON) && stations.contains(dev.g2xmc.workstation.WorkstationBlocks.BOARD), "terminal and seven preinstalled stations, no duplicate recycler");
		helper.assertTrue(chests == 1, "expected exactly one reused chest, found " + chests);

		helper.assertTrue(StarterCamp.placeAt(level, center),
				"repeat placement must be idempotent");
		int terminalsAfter = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, 0, -3),
				center.offset(3, 4, 3))) {
			if (level.getBlockState(pos).is(G2Blocks.CAMP_TERMINAL)) {
				terminalsAfter++;
			}
		}
		helper.assertTrue(terminalsAfter == 1,
				"repeat placement must not create a second terminal");
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void oceanStarterCampGetsPlatformAndEntryStep(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(8, 10, 8));
		int waterTopY = center.getY() + 2;
		buildWaterBasin(level, center, 7, waterTopY);
		int floorY = waterTopY + 1;
		BlockPos terminal = new BlockPos(center.getX(), floorY + 1, center.getZ() + 2);
		BlockPos floor = new BlockPos(center.getX(), floorY, center.getZ());

		helper.assertTrue(StarterCamp.placeAt(level, center),
				"ocean site must fall back to a platform");
		helper.assertTrue(level.getBlockState(terminal).is(G2Blocks.CAMP_TERMINAL),
				"ocean terminal must sit above the platform");
		helper.assertTrue(level.getBlockState(floor).is(Blocks.COARSE_DIRT),
				"platform floor must be placed at the water surface height");

		int entrySteps = 0;
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				if (Math.max(Math.abs(dx), Math.abs(dz)) <= 3) {
					continue;
				}
				if (level.getBlockState(new BlockPos(center.getX() + dx, waterTopY,
						center.getZ() + dz)).is(Blocks.COARSE_DIRT)) {
					entrySteps++;
				}
			}
		}
		helper.assertTrue(entrySteps >= 3,
				"ocean platform must have a 3-wide entry step, found " + entrySteps);
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void slopedSiteGetsDescendingEntrySteps(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(8, 10, 8));
		int highY = center.getY();
		buildSlopeGround(level, center, 7, highY, 3);
		BlockPos terminal = new BlockPos(center.getX(), highY + 1, center.getZ() + 2);

		helper.assertTrue(StarterCamp.placeAt(level, center),
				"sloped site must build a ramp to lower ground");
		helper.assertTrue(level.getBlockState(terminal).is(G2Blocks.CAMP_TERMINAL),
				"slope terminal must be placed on the high platform");

		int steps = 0;
		for (int dz = -1; dz <= 1; dz++) {
			for (int d = 1; d <= 3; d++) {
				if (level.getBlockState(new BlockPos(center.getX() + 3 + d, highY - d,
						center.getZ() + dz)).is(Blocks.COARSE_DIRT)) {
					steps++;
				}
			}
		}
		helper.assertTrue(steps >= 6,
				"sloped platform must have descending entry steps, found " + steps);
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void cliffRampReachesLowerGroundAtMaximumDrop(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(8, 14, 8));
		int highY = center.getY();
		int drop = 12;
		buildCliffGround(level, center, highY, drop);
		BlockPos terminal = new BlockPos(center.getX(), highY + 1, center.getZ() + 2);

		helper.assertTrue(StarterCamp.placeAt(level, center),
				"cliff site must build a descending ramp to lower ground");
		helper.assertTrue(level.getBlockState(terminal).is(G2Blocks.CAMP_TERMINAL),
				"cliff terminal must be placed on the high platform");

		int steps = 0;
		for (int dz = -1; dz <= 1; dz++) {
			for (int d = 1; d <= drop; d++) {
				if (level.getBlockState(new BlockPos(center.getX() + 3 + d, highY - d,
						center.getZ() + dz)).is(Blocks.COARSE_DIRT)) {
					steps++;
				}
			}
		}
		helper.assertTrue(steps == drop * 3,
				"cliff ramp must reach the lower ground at maximum drop, found " + steps + " steps");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void exploringCompassFindsPlacedStarterCampAfterReload(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		StarterCampData originalCamp = StarterCamp.data(server);
		CampSavedData originalLedger = CampPurchases.data(server);
		BlockPos pos = helper.absolutePos(new BlockPos(5, 3, 5));
		BlockPos origin = new BlockPos(pos.getX(), pos.getY(), pos.getZ() + 1);
		try {
			level.setBlockAndUpdate(pos, G2Blocks.CAMP_TERMINAL.defaultBlockState());
			SignalCompassTargets.track(level, pos, false);

			StarterCampData data = new StarterCampData();
			data.markPlaced(level.dimension(), pos.getX(), pos.getY(), pos.getZ(), 0);
			server.getDataStorage().set(StarterCampData.TYPE, data.roundTrip());
			server.getDataStorage().set(CampSavedData.TYPE, new CampSavedData());

			helper.assertTrue(pos.equals(StarterCamp.placedTerminal(level)),
					"the placed starter terminal must survive reload at its saved coordinates");
			helper.assertTrue(StarterCamp.ensure(level),
					"a reloaded placed starter camp must not be rebuilt");
			BlockPos found = SignalCompassTargets.resolve(level, origin, true);
			helper.assertTrue(pos.equals(found),
					"the placed starter camp must remain an exploring target after reload, got " + found);

			CampSavedData ledger = new CampSavedData();
			ledger.registerCamp(level.dimension(), pos.getX(), pos.getY(), pos.getZ());
			server.getDataStorage().set(CampSavedData.TYPE, ledger);
			BlockPos active = SignalCompassTargets.resolve(level, origin, true);
			helper.assertFalse(pos.equals(active),
					"an activated camp must not be returned while exploring");
		} finally {
			level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			SignalCompassTargets.track(level, pos, false);
			server.getDataStorage().set(StarterCampData.TYPE, originalCamp);
			server.getDataStorage().set(CampSavedData.TYPE, originalLedger);
		}
		helper.succeed();
	}

	private static void buildFlatGround(ServerLevel level, BlockPos center,
			int radius, int groundY) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				int x = center.getX() + dx;
				int z = center.getZ() + dz;
				for (int y = groundY - 6; y <= groundY - 1; y++) {
					level.setBlockAndUpdate(new BlockPos(x, y, z),
							Blocks.STONE.defaultBlockState());
				}
				for (int y = groundY; y <= groundY + 5; y++) {
					level.setBlockAndUpdate(new BlockPos(x, y, z),
							Blocks.AIR.defaultBlockState());
				}
			}
		}
	}

	private static void buildWaterBasin(ServerLevel level, BlockPos center,
			int radius, int waterTopY) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				int x = center.getX() + dx;
				int z = center.getZ() + dz;
				for (int y = waterTopY - 6; y <= waterTopY - 2; y++) {
					level.setBlockAndUpdate(new BlockPos(x, y, z),
							Blocks.STONE.defaultBlockState());
				}
				for (int y = waterTopY - 1; y <= waterTopY; y++) {
					level.setBlockAndUpdate(new BlockPos(x, y, z),
							Blocks.WATER.defaultBlockState());
				}
				for (int y = waterTopY + 1; y <= waterTopY + 6; y++) {
					level.setBlockAndUpdate(new BlockPos(x, y, z),
							Blocks.AIR.defaultBlockState());
				}
			}
		}
	}

	private static void buildSlopeGround(ServerLevel level, BlockPos center,
			int radius, int highY, int drop) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				int surfaceY = dx >= 4 ? highY - drop : highY;
				int x = center.getX() + dx;
				int z = center.getZ() + dz;
				for (int y = surfaceY - 6; y <= surfaceY - 1; y++) {
					level.setBlockAndUpdate(new BlockPos(x, y, z),
							Blocks.STONE.defaultBlockState());
				}
				for (int y = surfaceY; y <= highY + 5; y++) {
					level.setBlockAndUpdate(new BlockPos(x, y, z),
							Blocks.AIR.defaultBlockState());
				}
			}
		}
	}

	private static void buildCliffGround(ServerLevel level, BlockPos center,
			int highY, int drop) {
		int lowY = highY - drop;
		for (int dx = -4; dx <= 16; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				int surfaceY = dx >= 4 ? lowY : highY;
				boolean wall = (dz == -4 && Math.abs(dx) <= 1)
						|| (dz == 4 && Math.abs(dx) <= 1)
						|| (dx == -4 && Math.abs(dz) <= 1);
				if (wall) {
					surfaceY = highY + 3;
				}
				int x = center.getX() + dx;
				int z = center.getZ() + dz;
				int fillBottom = Math.min(surfaceY - 6, highY - 6);
				for (int y = fillBottom; y <= surfaceY - 1; y++) {
					level.setBlockAndUpdate(new BlockPos(x, y, z),
							Blocks.STONE.defaultBlockState());
				}
				for (int y = surfaceY; y <= Math.max(surfaceY, highY + 5); y++) {
					level.setBlockAndUpdate(new BlockPos(x, y, z),
							Blocks.AIR.defaultBlockState());
				}
			}
		}
	}

	@GameTest
	public void anEarlierClaimAtAnotherSiteCannotChargeTheStarter(GameTestHelper helper) {
		var level = helper.getLevel();
		var server = level.getServer();
		var plan = StarterCamp.data(server);
		var original = CampPurchases.data(server);
		var pos = helper.absolutePos(new BlockPos(5, 3, 5));
		try {
			level.setBlockAndUpdate(pos, G2Blocks.CAMP_TERMINAL.defaultBlockState());
			var fixture = new StarterCampData();
			fixture.markPlaced(level.dimension(), pos.getX(), pos.getY(), pos.getZ(), 0);
			server.getDataStorage().set(StarterCampData.TYPE, fixture);
			var ledger = new CampSavedData();
			server.getDataStorage().set(CampSavedData.TYPE, ledger);
			for (var entry : FacilityAuthorization.Facility.values()) ledger.claim(entry);
			var id = FacilityBindings.activate(level, pos);
			helper.assertTrue(ledger.authorized(id).equals(java.util.Set.of(FacilityAuthorization.Facility.values())), "all starter channels remain free");
			var paid = FacilityBindings.activate(level, pos.east(40));
			helper.assertTrue(ledger.authorized(paid).isEmpty(), "no free repeat on subsequent outposts");
			helper.assertTrue(id.equals(FacilityBindings.activate(level, pos)), "same camp receipt");
		} finally {
			server.getDataStorage().set(StarterCampData.TYPE, plan);
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
		helper.succeed();
	}
}
