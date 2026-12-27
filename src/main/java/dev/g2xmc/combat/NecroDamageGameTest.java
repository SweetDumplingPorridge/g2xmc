package dev.g2xmc.combat;

import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * World tests for accumulated combat damage against the necromorph spawner.
 *
 * <p>Shots and melee swings use the real combat entry points from a player
 * standing on the same lane, aimed straight down +Z at the block. Ordinary
 * blocks and line-of-sight cover must remain unaffected.
 */
public final class NecroDamageGameTest {
	private static final int MAX_ATTEMPTS = 64;

	private static BlockPos pos(GameTestHelper helper, int x, int y, int z) {
		return helper.absolutePos(new BlockPos(x, y, z));
	}

	private static ServerPlayer combatPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.setOnGround(true);
		player.getInventory().clearContent();
		Profiles.get(player).active = "mmj";
		Profiles.get(player).loadout = WeaponLoadout.empty();
		BlockPos feet = pos(helper, 2, 2, 1);
		player.setPos(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);
		WeaponSlots.setCombat(player, true);
		CombatResources.refillFresh(player);
		return player;
	}

	private static boolean isSpawner(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getBlock() == G2Blocks.NECRO_SPAWNER;
	}

	private static void cleanup(ServerPlayer player) {
		QuickMelee.clear(player.getUUID());
		WeaponSlots.setCombat(player, false);
		CombatState.clear(player.getUUID());
	}

	@GameTest(maxTicks = 40)
	public void rapidRoundsAndPartialPiercingDoNotEatOneAnother(GameTestHelper helper) {
		var p = combatPlayer(helper);
		try {
			var mob = helper.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, 2, 2, 4);
			mob.setNoAi(true);
			mob.setNoGravity(true);
			float start = mob.getHealth();
			Hitscan.fire(p, 4, 32, 0, 0, 0);
			float first = mob.getHealth();
			Hitscan.fire(p, 4, 32, 0, 0, 0);
			float second = mob.getHealth();
			Hitscan.fire(p, 4, 32, 0, 0, .5);
			helper.assertTrue(first < start && second < first && mob.getHealth() < second - 2,
					"all three same-tick hits and both AP portions must land: " + start + "/" + first + "/" + second + "/" + mob.getHealth());
		} finally {
			cleanup(p);
		}
		helper.succeed();
	}

	private static boolean swing(ServerPlayer player) {
		QuickMelee.clear(player.getUUID());
		CombatResources.refillFresh(player);
		if (!QuickMelee.attack(player)) return false;
		QuickMelee.tick(player, player.level().getGameTime() + 10);
		return true;
	}

	@GameTest(maxTicks = 40)
	public void shotsAccumulateDamageUntilSpawnerBreaks(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos spawnerPos = pos(helper, 2, 3, 3);
		level.setBlockAndUpdate(spawnerPos, G2Blocks.NECRO_SPAWNER.defaultBlockState());
		ServerPlayer player = combatPlayer(helper);
		try {
			Hitscan.fire(player, 2.0f, 32.0, 0.0, 0.0, 0.0);
			helper.assertTrue(isSpawner(level, spawnerPos),
					"one shot must not remove the spawner");
			int shots = 1;
			while (isSpawner(level, spawnerPos) && shots < MAX_ATTEMPTS) {
				Hitscan.fire(player, 2.0f, 32.0, 0.0, 0.0, 0.0);
				shots++;
			}
			helper.assertFalse(isSpawner(level, spawnerPos),
					"repeated shots must accumulate enough damage to break the spawner after " + shots);
			helper.assertTrue(shots > 1, "the spawner must need more than one shot");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void solidCoverBlocksAccumulatedDamageFromShotsAndMelee(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos coverPos = pos(helper, 2, 3, 2);
		BlockPos spawnerPos = pos(helper, 2, 3, 3);
		level.setBlockAndUpdate(coverPos, Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(spawnerPos, G2Blocks.NECRO_SPAWNER.defaultBlockState());
		ServerPlayer player = combatPlayer(helper);
		try {
			for (int i = 0; i < MAX_ATTEMPTS; i++) {
				Hitscan.fire(player, 2.0f, 32.0, 0.0, 0.0, 0.0);
			}
			for (int i = 0; i < MAX_ATTEMPTS && isSpawner(level, spawnerPos); i++) {
				helper.assertTrue(swing(player), "the melee swing must execute");
			}
			helper.assertTrue(isSpawner(level, spawnerPos),
					"stone cover must shield the spawner from shots and melee");
			helper.assertTrue(level.getBlockState(coverPos).getBlock() == Blocks.STONE,
					"the cover block must stay intact");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ordinaryBlocksAreNotDamagedByShotsOrMelee(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos stonePos = pos(helper, 2, 3, 3);
		level.setBlockAndUpdate(stonePos, Blocks.STONE.defaultBlockState());
		ServerPlayer player = combatPlayer(helper);
		try {
			for (int i = 0; i < 16; i++) {
				Hitscan.fire(player, 2.0f, 32.0, 0.0, 0.0, 0.0);
			}
			helper.assertTrue(level.getBlockState(stonePos).getBlock() == Blocks.STONE,
					"gunfire must not break ordinary stone blocks");
			for (int i = 0; i < 16; i++) {
				helper.assertTrue(swing(player), "the melee swing must execute");
			}
			helper.assertTrue(level.getBlockState(stonePos).getBlock() == Blocks.STONE,
					"melee must not break ordinary stone blocks");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void meleeSwingsAccumulateDamageUntilSpawnerBreaks(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos spawnerPos = pos(helper, 2, 3, 3);
		level.setBlockAndUpdate(spawnerPos, G2Blocks.NECRO_SPAWNER.defaultBlockState());
		ServerPlayer player = combatPlayer(helper);
		try {
			int swings = 0;
			while (isSpawner(level, spawnerPos) && swings < MAX_ATTEMPTS) {
				helper.assertTrue(swing(player), "the melee swing must execute");
				swings++;
				if (swings == 1) {
					helper.assertTrue(isSpawner(level, spawnerPos),
							"one melee swing must not remove the spawner");
				}
			}
			helper.assertFalse(isSpawner(level, spawnerPos),
					"repeated melee swings must accumulate enough damage to break the spawner after " + swings);
			helper.assertTrue(swings > 1, "the spawner must need more than one melee swing");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}
}
