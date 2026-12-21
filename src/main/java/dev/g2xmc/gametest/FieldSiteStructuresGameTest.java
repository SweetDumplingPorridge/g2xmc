package dev.g2xmc.gametest;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.G2xmc;
import dev.g2xmc.registry.G2Blocks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

/**
 * WP4 B6: assembles the three field-site Jigsaw structures through the same
 * {@link JigsawPlacement#generateJigsaw} entry point as /place jigsaw, then
 * checks their placed core blocks, loot containers and distinct identities.
 */
public final class FieldSiteStructuresGameTest {
	private static final int MAX_DEPTH = 2;

	private static final String SUPPLY_CAMP_POOL = "field_sites/supply_camp/start";
	private static final String SUPPLY_CAMP_ANCHOR = "field_sites/supply_camp/root";
	private static final String INFECTION_NEST_POOL = "field_sites/infection_nest/start";
	private static final String INFECTION_NEST_ANCHOR = "field_sites/infection_nest/root";

	@GameTest(maxTicks = 60)
	public void arenaPlacesCacheWithoutBossOrSpawners(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(8, 2, 8));
		placeJigsaw(level, center, "field_sites/arena/start", "field_sites/arena/root");
		Scan scan = scan(level, center);
		helper.assertTrue(scan.spawners() == 0 && scan.jigsaws() == 0 && scan.craftingTables() == 0,
				"arena must not have spawners, workbenches or exposed connectors");
		assertLootChests(helper, level, scan.chests(), "arena");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void supplyCampGeneratesItsCoreAndSupplyChest(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(8, 2, 8));

		placeJigsaw(level, center, SUPPLY_CAMP_POOL, SUPPLY_CAMP_ANCHOR);
		Scan scan = scan(level, center);

		helper.assertTrue(scan.craftingTables() >= 1,
				"supply camp must place its core workbench, found " + scan.craftingTables());
		helper.assertTrue(scan.spawners() == 0,
				"supply camp must not contain infection spawners, found " + scan.spawners());
		helper.assertTrue(scan.jigsaws() == 0,
				"supply camp left misplaced jigsaw blocks: " + scan.jigsaws());
		assertLootChests(helper, level, scan.chests(), "supply camp");

		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void infectionNestGeneratesThreatsAndCacheWithoutCampBlocks(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(8, 2, 8));

		placeJigsaw(level, center, INFECTION_NEST_POOL, INFECTION_NEST_ANCHOR);
		Scan scan = scan(level, center);

		helper.assertTrue(scan.spawners() >= 3,
				"infection nest must keep its three necromorph spawners, found " + scan.spawners());
		helper.assertTrue(scan.craftingTables() == 0,
				"infection nest must be distinct from the supply camp, found "
						+ scan.craftingTables() + " workbench blocks");
		helper.assertTrue(scan.jigsaws() == 0,
				"infection nest left misplaced jigsaw blocks: " + scan.jigsaws());
		assertLootChests(helper, level, scan.chests(), "infection nest");

		helper.succeed();
	}

	private static void placeJigsaw(ServerLevel level, BlockPos center,
			String poolPath, String anchorPath) {
		String name = poolPath.split("/")[1];
		var id = G2xmc.id(name);
		var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(id).orElseThrow();
		var set = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).get(id).orElseThrow().value();
		if (structure.value().biomes().size() == 0 || set.structures().size() != 1
				|| set.structures().getFirst().structure().value() != structure.value()) {
			throw new AssertionError("unreachable natural structure " + id);
		}
		Registry<StructureTemplatePool> pools =
				level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
		Holder<StructureTemplatePool> startPool =
				pools.get(G2xmc.id(poolPath)).orElse(null);
		if (startPool == null) {
			throw new AssertionError("template pool g2xmc:" + poolPath + " is missing");
		}
		if (!JigsawPlacement.generateJigsaw(level, startPool, G2xmc.id(anchorPath),
				MAX_DEPTH, center, false)) {
			throw new AssertionError("jigsaw assembly for g2xmc:" + poolPath + " failed");
		}
		if (!name.equals("arena")) {
			var side = G2xmc.id("field_sites/" + name + "/side");
			if (pools.get(side).orElseThrow().value().size() < 2) {
				throw new AssertionError("empty side pool " + side);
			}
			// Both 4x5 wings must attach outside the 7x7 core, in any rotation.
			var floor = name.equals("infection_nest") ? Blocks.NETHERRACK : Blocks.COARSE_DIRT;
			// StructurePoolElement.getGroundLevelDelta() is one in 26.2:
			// JigsawPlacement aligns the walking surface, one above the floor.
			int wingTiles = 0;
			for (int dx = -7; dx <= 7; dx++) {
				for (int dz = -7; dz <= 7; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) > 3
							&& level.getBlockState(center.offset(dx, -1, dz)).is(floor)) {
						wingTiles++;
					}
				}
			}
			if (wingTiles != 40) {
				throw new AssertionError("expected both wings for " + side + ", found " + wingTiles + " tiles");
			}
		}
	}

	private static Scan scan(ServerLevel level, BlockPos center) {
		List<BlockPos> chests = new ArrayList<>();
		int craftingTables = 0;
		int spawners = 0;
		int jigsaws = 0;

		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -2, -8),
				center.offset(8, 4, 8))) {
			var block = level.getBlockState(pos).getBlock();
			if (block == Blocks.CHEST) {
				chests.add(pos.immutable());
			} else if (block == Blocks.CRAFTING_TABLE) {
				craftingTables++;
			} else if (block == G2Blocks.NECRO_SPAWNER) {
				if (!(level.getBlockEntity(pos) instanceof dev.g2xmc.block.NecromorphSpawnerBlockEntity spawner)) {
					throw new AssertionError("missing spawner block entity at " + pos);
				}
				int before = spawner.saveWithoutMetadata(level.registryAccess()).getIntOr("cooldown", -1);
				spawner.tick();
				int after = spawner.saveWithoutMetadata(level.registryAccess()).getIntOr("cooldown", -1);
				if (before <= 1 || after != before - 1) {
					throw new AssertionError("placed spawner failed to advance at " + pos);
				}
				spawners++;
			} else if (block == Blocks.JIGSAW) {
				jigsaws++;
			}
		}
		return new Scan(chests, craftingTables, spawners, jigsaws);
	}

	private static void assertLootChests(GameTestHelper helper, ServerLevel level,
			List<BlockPos> chests, String site) {
		helper.assertTrue(!chests.isEmpty(), site + " must generate at least one chest");
		for (BlockPos pos : chests) {
			var blockEntity = level.getBlockEntity(pos);
			if (!(blockEntity instanceof RandomizableContainerBlockEntity container)) {
				throw new AssertionError(site + " chest at " + pos
						+ " has no container block entity");
			}
			if (container.getLootTable() == null
					|| !"g2xmc:chests/field_site".equals(container.getLootTable().identifier().toString())) {
				throw new AssertionError(site + " chest at " + pos
						+ " lost its loot table");
			}
		}
	}

	private record Scan(List<BlockPos> chests, int craftingTables, int spawners, int jigsaws) {
	}
}
