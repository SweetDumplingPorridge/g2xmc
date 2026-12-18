package dev.g2xmc.player;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** D113: the disassembly quote/apply test chain, with a fixture-owned fixed value. */
public final class DisassemblyGameTest {
	@GameTest(maxTicks = 40)
	public void quoteAndDismantleAreAtomicForAllowedInvalidAndZeroOutput(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Disassembly.Rule rule = new Disassembly.Rule(G2Items.JUNK_VALUABLE, 5L);

		player.getInventory().setItem(0, new ItemStack(G2Items.JUNK_VALUABLE, 3));
		Disassembly.Quote quote = Disassembly.quote(player, 0, 2, rule);
		helper.assertTrue(quote.count() == 2 && quote.scrap() == 10L,
				"the fixture quote must be 2 items -> 10 scrap, was " + quote);
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 3,
				"quote must not mutate the stack");

		long before = Economy.get(Profiles.get(player), EconomyRules.Currency.SCRAP);
		Disassembly.Result result = Disassembly.dismantle(player, 0, 2, rule);
		helper.assertTrue(result.applied() && result.consumed() == 2 && result.scrap() == 10L,
				"the allowed fixture request must dismantle 2 items for 10 scrap");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 1,
				"the stack must shrink by exactly the quoted count");
		helper.assertTrue(Economy.get(Profiles.get(player), EconomyRules.Currency.SCRAP)
				== before + 10L,
				"the player must receive exactly the quoted scrap");

		player.getInventory().setItem(0, new ItemStack(G2Items.AMMO_RECYCLABLE, 1));
		long beforeInvalid = Economy.get(Profiles.get(player), EconomyRules.Currency.SCRAP);
		Disassembly.Result invalid = Disassembly.dismantle(player, 0, 1, rule);
		helper.assertTrue(invalid.status() == Disassembly.Status.INVALID_INPUT,
				"a different item must be refused");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 1,
				"an invalid input must not consume the stack");
		helper.assertTrue(Economy.get(Profiles.get(player), EconomyRules.Currency.SCRAP)
				== beforeInvalid, "an invalid input must not credit scrap");

		player.getInventory().setItem(0, new ItemStack(G2Items.JUNK_VALUABLE, 1));
		Disassembly.Rule zeroRule = new Disassembly.Rule(G2Items.JUNK_VALUABLE, 0L);
		long beforeZero = Economy.get(Profiles.get(player), EconomyRules.Currency.SCRAP);
		helper.assertTrue(Disassembly.quote(player, 0, 1, zeroRule).empty(),
				"a zero-output rule must produce an empty quote");
		Disassembly.Result zero = Disassembly.dismantle(player, 0, 1, zeroRule);
		helper.assertTrue(zero.status() == Disassembly.Status.ZERO_OUTPUT,
				"a zero-output rule must be refused");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 1,
				"zero output must not consume the stack");
		helper.assertTrue(Economy.get(Profiles.get(player), EconomyRules.Currency.SCRAP)
				== beforeZero, "zero output must not credit scrap");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void balanceOverflowRejectsWholeRequestWithoutDeducting(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Disassembly.Rule rule = new Disassembly.Rule(G2Items.JUNK_VALUABLE, 5L);
		PlayerProfile profile = Profiles.get(player);

		profile.scrap = Long.MAX_VALUE - 5;
		player.getInventory().setItem(0, new ItemStack(G2Items.JUNK_VALUABLE, 1));
		Disassembly.Result exact = Disassembly.dismantle(player, 0, 1, rule);
		helper.assertTrue(exact.applied() && exact.scrap() == 5L,
				"balance Long.MAX_VALUE-5 must accept a 5-scrap dismantle");
		helper.assertTrue(player.getInventory().getItem(0).isEmpty(),
				"the accepted overflow-boundary request must consume the item");
		helper.assertTrue(profile.scrap == Long.MAX_VALUE,
				"the accepted request must credit exactly 5, was " + profile.scrap);

		for (long balance : new long[] {Long.MAX_VALUE - 1, Long.MAX_VALUE}) {
			profile.scrap = balance;
			player.getInventory().setItem(0, new ItemStack(G2Items.JUNK_VALUABLE, 1));
			Disassembly.Result refused = Disassembly.dismantle(player, 0, 1, rule);
			helper.assertTrue(refused.status() == Disassembly.Status.BALANCE_FULL,
					"balance " + balance + " must reject as BALANCE_FULL, was " + refused);
			helper.assertTrue(player.getInventory().getItem(0).getCount() == 1,
					"a full balance must not consume the item");
			helper.assertTrue(profile.scrap == balance,
					"a full balance must stay unchanged, was " + profile.scrap);
		}
		helper.succeed();
	}
}
