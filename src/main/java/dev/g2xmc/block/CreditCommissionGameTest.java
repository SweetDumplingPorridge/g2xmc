// src/main/java/dev/g2xmc/block/CreditCommissionGameTest.java
package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.loot.CreditDrops;
import dev.g2xmc.loot.NecromorphLoot;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

public final class CreditCommissionGameTest {
	private static void installCommissions(ServerPlayer player, int required) {
		CommissionBoard.State state = CommissionBoard.state(player);
		state.entries = new ArrayList<>(List.of(
				new CommissionBoard.Entry(CommissionBoard.Kind.KILL_ENEMY,
						required, 0, 0L, 0L, 0.0, false),
				new CommissionBoard.Entry(CommissionBoard.Kind.LOOT_CREDITS,
						required, 0, 0L, 0L, 0.0, false),
				new CommissionBoard.Entry(CommissionBoard.Kind.SELL,
						required, 0, 0L, 0L, 0.0, false)));
	}

	@GameTest(maxTicks = 40)
	public void fieldSiteChestPaysCreditsAndLootProgress(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.credits = 0L;
		installCommissions(player, 100);
		CommissionBoard.State state = CommissionBoard.state(player);

		int expected = CreditDrops.chestCredits(RandomSource.create(7L));
		long paid = CreditDrops.awardChest(player, RandomSource.create(7L));
		helper.assertTrue(paid == expected,
				"chest payout must follow credit_drops.json, expected " + expected + ", got " + paid);
		helper.assertTrue(profile.credits == expected,
				"credits must actually reach the profile, got " + profile.credits);
		helper.assertTrue(state.entries.get(1).progress() == Math.min(100, expected),
				"LOOT_CREDITS must advance by the paid amount, got "
						+ state.entries.get(1).progress());
		helper.assertTrue(state.entries.get(0).progress() == 0
						&& state.entries.get(2).progress() == 0,
				"only the matching commission kind may advance");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void infectedKillPaysCreditsAndKillProgress(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var list = helper.getLevel().getServer().getPlayerList();
		list.op(player.nameAndId(), java.util.Optional.of(net.minecraft.server.permissions.LevelBasedPermissionSet.GAMEMASTER),
				java.util.Optional.empty());
		try {
			ServerLevel level = helper.getLevel();
			PlayerProfile profile = Profiles.get(player);
			profile.credits = 0L;
			installCommissions(player, 100);
			CommissionBoard.State state = CommissionBoard.state(player);

			var mob = dev.g2xmc.entity.G2Entities.NECROMORPH_SPIDER.spawn(level,
					helper.absolutePos(new BlockPos(2, 2, 2)),
					net.minecraft.world.entity.EntitySpawnReason.EVENT);
			helper.assertTrue(mob != null, "the test necromorph failed to spawn");
			EconomyRules.Tier tier = NecromorphLoot.tierOf(mob);
			long expected = CreditDrops.killCredits(tier);
			helper.assertTrue(expected > 0L, "kill credits must be configured above 0");

			mob.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
			helper.assertTrue(!mob.isAlive(), "1000 player damage must kill the test necromorph");
			helper.assertTrue(profile.credits == expected,
					"kill must pay " + expected + " credits, got " + profile.credits);
			helper.assertTrue(state.entries.get(0).progress() == Math.min(100, (int) expected),
					"KILL_ENEMY must advance by the paid amount, got "
							+ state.entries.get(0).progress());
			helper.assertTrue(state.entries.get(1).progress() == 0,
					"a kill must not advance LOOT_CREDITS");
		} finally {
			list.deop(player.nameAndId());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void killWithoutAPlayerPaysNothing(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerLevel level = helper.getLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.credits = 0L;
		installCommissions(player, 100);
		CommissionBoard.State state = CommissionBoard.state(player);

		var mob = dev.g2xmc.entity.G2Entities.NECROMORPH_SPIDER.spawn(level,
				helper.absolutePos(new BlockPos(2, 2, 2)),
				net.minecraft.world.entity.EntitySpawnReason.EVENT);
		helper.assertTrue(mob != null, "the test necromorph failed to spawn");
		mob.hurtServer(level, level.damageSources().generic(), 1000.0f);
		helper.assertTrue(!mob.isAlive(), "the test necromorph should have died");
		helper.assertTrue(profile.credits == 0L,
				"a kill without a credited player must pay nothing, got " + profile.credits);
		helper.assertTrue(state.entries.get(0).progress() == 0,
				"a kill without a credited player must not advance KILL_ENEMY");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void onlyTheFieldSiteTableAndARealPlayerAreEligible(GameTestHelper helper) {
		helper.assertTrue(CreditDrops.isFieldSiteChest(dev.g2xmc.G2xmc.id("chests/field_site")),
				"the field-site chest table must be recognised");
		helper.assertFalse(CreditDrops.isFieldSiteChest(dev.g2xmc.G2xmc.id("chests/other")),
				"other chest tables must not pay credits");
		helper.assertFalse(CreditDrops.isFieldSiteChest(null),
				"a null table id must be rejected");
		helper.assertTrue(CreditDrops.awardChest(null, RandomSource.create(1L)) == 0L,
				"a chest payout without a player must pay nothing");
		helper.succeed();
	}
}
