package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearSlots;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.loot.CreditDrops;
import dev.g2xmc.loot.GearLoot;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RewardBonuses;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

public final class EconomyRewardChannelsGameTest {
	@GameTest(maxTicks = 120)
	public void decodedRewardChannelsOnlyActForAdmins(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var list = helper.getLevel().getServer().getPlayerList();
		for (int channel : new int[] {46, 47, 48}) {
			equipChannel(helper, player, channel);
			double bonus = GearBonus.value(player, channel);
			helper.assertTrue(bonus > 0.0,
					"worn gear must expose a positive decoded channel " + channel + ", got " + bonus);
			list.op(player.nameAndId(),
					Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
			try {
				helper.assertTrue(RewardBonuses.multiplier(player, channel) > 1.0,
						"admin gear bonus must increase reward channel " + channel);
			} finally {
				list.deop(player.nameAndId());
			}
			helper.assertTrue(RewardBonuses.multiplier(player, channel) == 1.0,
					"non-admin reward channel " + channel + " must stay at base");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void creditBonusFeedsChestAndCommissionClaimStaysExact(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var list = helper.getLevel().getServer().getPlayerList();
		list.op(player.nameAndId(),
				Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		try {
			equipChannel(helper, player, 48);
			double bonus = GearBonus.value(player, 48);
			helper.assertTrue(bonus > 0.0, "credit gear bonus must be positive");

			PlayerProfile profile = Profiles.get(player);
			profile.credits = 0L;
			CommissionBoard.State state = CommissionBoard.state(player);
			state.entries = new ArrayList<>(List.of(
					new CommissionBoard.Entry(CommissionBoard.Kind.KILL_ENEMY,
							1, 1, 300L, 0L, 0.0, false),
					new CommissionBoard.Entry(CommissionBoard.Kind.LOOT_CREDITS,
							1, 0, 0L, 0L, 0.0, false),
					new CommissionBoard.Entry(CommissionBoard.Kind.SELL,
							1, 0, 0L, 0L, 0.0, false)));

			long chosenSeed = 0L;
			long expected = -1L;
			for (long probe = 0L; probe < 1024L; probe++) {
				int base = CreditDrops.chestCredits(RandomSource.create(probe));
				long scaled = RewardBonuses.scaled(base, 1.0 + bonus);
				if (scaled > expected) {
					expected = scaled;
					chosenSeed = probe;
				}
			}
			helper.assertTrue(expected > 0L, "chest base credits must be positive");
			long paid = CreditDrops.awardChest(player, RandomSource.create(chosenSeed));
			helper.assertTrue(paid == expected,
					"chest payout must use the gear-scaled amount, expected " + expected
							+ ", got " + paid);
			helper.assertTrue(profile.credits == expected,
					"scaled credit payout must reach the profile");

			helper.assertTrue(CommissionBoard.apply(player, 0),
					"completed commission must remain claimable");
			helper.assertTrue(profile.credits == expected + 300L,
					"commission claim must pay its exact configured credits without channel 48");
		} finally {
			list.deop(player.nameAndId());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void dropRateBonusCapsChanceAndKeepsCountRange(GameTestHelper helper) {
		boolean raised = false;
		for (long seed = 0L; seed < 256L; seed++) {
			List<ItemStack> base = GearLoot.roll("chest", 50, seed, 1.0);
			List<ItemStack> boosted = GearLoot.roll("chest", 50, seed, 2.0);
			List<ItemStack> capped = GearLoot.roll("chest", 50, seed, 100.0);
			List<ItemStack> absurd = GearLoot.roll("chest", 50, seed, Double.MAX_VALUE);
			helper.assertTrue(capped.size() <= 2 && absurd.size() <= 2,
					"drop bonus must keep the decoded chest count cap for seed " + seed);
			helper.assertTrue(sameStacks(capped, absurd),
					"probability must clamp at 1 without changing later rolls for seed " + seed);
			if (base.isEmpty() && !boosted.isEmpty()) {
				raised = true;
			}
		}
		helper.assertTrue(raised, "a 2x rate multiplier must convert some base misses into drops");
		helper.succeed();
	}

	private static void equipChannel(GameTestHelper helper, ServerPlayer player, int channel) {

		int id = switch (channel) {
			case 46 -> 7;
			case 47 -> 42;
			case 48 -> 12;
			default -> throw new IllegalArgumentException("channel " + channel);
		};
		ItemDefinitions.Entry def = GameplayData.items().get(id);
		ItemStack stack = GearFactory.create(id, 1L);
		int custom = GearSlots.custom(def);
		if (custom >= 0) {
			helper.assertTrue(GearSlots.replace(player, custom, stack), "equip " + id);
		} else {
			player.setItemSlot(GearSlots.vanilla(def), stack);
		}
	}

	private static boolean sameStacks(List<ItemStack> first, List<ItemStack> second) {
		if (first.size() != second.size()) {
			return false;
		}
		for (int index = 0; index < first.size(); index++) {
			if (!ItemStack.matches(first.get(index), second.get(index))) {
				return false;
			}
		}
		return true;
	}
}
