package dev.g2xmc.player;

import java.util.Optional;

import dev.g2xmc.block.PersonalStorage;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

public final class ResearchGameTest {
	@GameTest(maxTicks = 80)
	public void documentNeedsRealActiveTerminalAndRoomForWholeReward(GameTestHelper h) {
		var level = h.getLevel();
		var server = level.getServer();
		var list = server.getPlayerList();
		var p = h.makeMockServerPlayerInLevel();
		var profile = Profiles.get(p);
		var hand = InteractionHand.MAIN_HAND;
		p.setItemInHand(hand, new ItemStack(G2Items.catalogueItem(1391), 2));
		var local = new BlockPos(2, 1, 2);
		var pos = h.absolutePos(local);
		p.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
		var original = CampPurchases.data(server);
		var data = new CampSavedData();
		try {
			server.getDataStorage().set(CampSavedData.TYPE, data);
			data.registerCamp(level.dimension(), pos.getX(), pos.getY(), pos.getZ());
			profile.tech = 10L;
			h.setBlock(local, G2Blocks.CAMP_TERMINAL);
			h.assertTrue(TechDataUse.use(p, level, hand) == InteractionResult.FAIL, "admin only");
			list.op(p.nameAndId(), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
			CombatState.set(p.getUUID(), true);
			h.assertTrue(TechDataUse.use(p, level, hand) == InteractionResult.FAIL, "combat locked");
			CombatState.clear(p.getUUID());
			h.assertTrue(profile.tech == 10 && p.getItemInHand(hand).getCount() == 2, "no debit on denial");
			h.assertTrue(TechDataUse.use(p, level, hand) == InteractionResult.SUCCESS
					&& profile.tech == 2510 && p.getItemInHand(hand).getCount() == 1, "one document for 2500");
			profile.tech = Long.MAX_VALUE - 100;
			h.assertTrue(TechDataUse.use(p, level, hand) == InteractionResult.FAIL
					&& p.getItemInHand(hand).getCount() == 1, "no partial reward");
			profile.tech = 0;
			h.setBlock(local, net.minecraft.world.level.block.Blocks.AIR);
			h.assertTrue(TechDataUse.use(p, level, hand) == InteractionResult.FAIL
					&& profile.tech == 0 && p.getItemInHand(hand).getCount() == 1, "terminal removed");
		} finally {
			CombatState.clear(p.getUUID());
			server.getDataStorage().set(CampSavedData.TYPE, original);
			list.deop(p.nameAndId());
		}
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void successfulSpendingCountsOnceAndFullBalanceDefersGrant(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var profile = Profiles.get(p);
		var list = h.getLevel().getServer().getPlayerList();
		list.op(p.nameAndId(), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		try {
			profile.credits = 0;
			profile.tech = Long.MAX_VALUE - 10;
			int index = PersonalStorage.size(p) - 1;
			h.assertTrue(!PersonalStorage.apply(p, index) && CreditSpendReward.current(p) == 0,
					"rejected transaction must not advance spending");
			profile.credits = PersonalStorage.upgradeCost();
			h.assertTrue(PersonalStorage.apply(p, index) && profile.credits == 0, "upgrade charges credits");
			h.assertTrue(!CreditSpendReward.claimed(p) && profile.tech == Long.MAX_VALUE - 10,
					"defer instead of truncating reward");
			profile.tech = 100;
			CreditSpendReward.tryPending(p);
			h.assertTrue(CreditSpendReward.claimed(p) && profile.tech == 600, "one full reward");
			CreditSpendReward.record(p, 2000);
			h.assertTrue(profile.tech == 600, "threshold must not repeat");
		} finally {
			list.deop(p.nameAndId());
		}
		h.succeed();
	}
}
