// src/main/java/dev/g2xmc/block/CommissionBoardBoundaryGameTest.java
package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.g2xmc.data.WorkstationRules;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.loot.GearLoot;

public final class CommissionBoardBoundaryGameTest {
	private static CommissionBoard.State install(ServerPlayer player,
			CommissionBoard.Entry... entries) {
		if (entries.length != CommissionBoard.ENTRIES) {
			throw new IllegalArgumentException("expected exactly " + CommissionBoard.ENTRIES
					+ " commissions, got " + entries.length);
		}
		CommissionBoard.State state = CommissionBoard.state(player);
		state.entries = new ArrayList<>(List.of(entries));
		return state;
	}

	private static CommissionBoard.Entry entry(CommissionBoard.Kind kind, int required,
			int progress, long credits, long tech) {
		return CommissionBoardGameTest.fixture(kind, required, progress, credits, tech, 0.0, false);
	}

		private static long today(ServerPlayer player) {
		return Math.floorDiv(player.level().getOverworldClockTime(),
				CommissionBoard.TICKS_PER_DAY);
	}

	@GameTest(maxTicks = 60)
	public void dailyRewardNearLongMaxIsRejectedWithoutConsumingTheDay(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		CommissionBoard.State state = CommissionBoard.state(player);
		long today = today(player);
		state.dailyTechDay = today - 1L;
		int talent = Math.max(0, Math.min(3,
				profile.current().talentLevel(CommissionBoard.DAILY_TECH_TALENT)));
		long reward = CommissionBoard.BASE_DAILY_TECH
				+ CommissionBoard.TALENT_DAILY_TECH * (long) talent;
		long shortByOne = Long.MAX_VALUE - reward + 1L;
		profile.tech = shortByOne;

		CommissionBoard.onDaily(player);
		helper.assertTrue(profile.tech == shortByOne,
				"an overflowing daily reward must leave tech unchanged");
		helper.assertTrue(state.dailyTechDay != today,
				"a rejected daily reward must not consume the daily marker");

		profile.tech = 0L;
		CommissionBoard.onDaily(player);
		helper.assertTrue(profile.tech == reward,
				"the same day must remain claimable after room is available");
		helper.assertTrue(state.dailyTechDay == today,
				"a successful daily reward must consume the daily marker");
		CommissionBoard.onDaily(player);
		helper.assertTrue(profile.tech == reward,
				"the daily reward must still pay at most once per day");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void claimRejectsLongOverflowAtomicallyAndStillPreventsDoubleClaim(
			GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		CommissionBoard.State state = install(player,
				entry(CommissionBoard.Kind.SELL, 1, 1, 300L, 30L),
				entry(CommissionBoard.Kind.SURVEY, 1, 0, 300L, 30L),
				entry(CommissionBoard.Kind.DISASSEMBLE, 1, 0, 300L, 30L));

		profile.credits = Long.MAX_VALUE;
		profile.tech = 0L;
		helper.assertFalse(CommissionBoard.apply(player, 0),
				"credit overflow must reject the claim");
		helper.assertTrue(profile.credits == Long.MAX_VALUE && profile.tech == 0L,
				"a refused claim must pay neither credits nor tech");
		helper.assertFalse(state.entries.get(0).claimed(),
				"a refused claim must not consume the commission");

		profile.credits = 0L;
		profile.tech = Long.MAX_VALUE;
		helper.assertFalse(CommissionBoard.apply(player, 0),
				"tech overflow must reject the claim");
		helper.assertTrue(profile.credits == 0L && profile.tech == Long.MAX_VALUE,
				"a tech overflow must not partially pay credits");
		helper.assertFalse(state.entries.get(0).claimed(),
				"a tech-overflow refusal must not consume the commission");

		profile.credits = Long.MAX_VALUE - 300L;
		profile.tech = Long.MAX_VALUE - 30L;
		helper.assertTrue(CommissionBoard.apply(player, 0),
				"exact headroom up to Long.MAX_VALUE must be claimable");
		helper.assertTrue(profile.credits == Long.MAX_VALUE
						&& profile.tech == Long.MAX_VALUE,
				"a boundary claim must reach Long.MAX_VALUE exactly");
		helper.assertTrue(state.entries.get(0).claimed(),
				"a successful claim must consume the commission");

		profile.credits = 0L;
		profile.tech = 0L;
		helper.assertFalse(CommissionBoard.apply(player, 0),
				"a second claim must be rejected even after balances are reset");
		helper.assertTrue(profile.credits == 0L && profile.tech == 0L,
				"a duplicate claim must not pay again");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void allSixCommissionKindsAdvanceOnlyThroughTheirOwnTriggers(GameTestHelper helper) {
		var p = helper.makeMockServerPlayerInLevel();
		for (var kind : CommissionBoard.Kind.values()) {
			var state = install(p, entry(kind, 10, 0, 0, 0),
					entry(CommissionBoard.Kind.SELL, 10, 0, 0, 0), entry(CommissionBoard.Kind.DISASSEMBLE, 10, 0, 0, 0));
			CommissionBoard.progress(p, kind, 4);
			int expected = kind == CommissionBoard.Kind.SELL || kind == CommissionBoard.Kind.DISASSEMBLE ? 4 : 0;
			helper.assertTrue(state.entries.getFirst().progress() == expected, "value receipt rejected for " + kind);
			CommissionBoard.onKillEvent(p, dev.g2xmc.entity.Variant.RANGED);
			helper.assertTrue(state.entries.getFirst().progress() == (kind == CommissionBoard.Kind.HUNT ? 1 : expected), "kill source " + kind);
			CommissionBoard.progress(p, CommissionBoard.Kind.SELL, Long.MAX_VALUE);
			CommissionBoard.progress(p, CommissionBoard.Kind.DISASSEMBLE, -1);
			helper.assertTrue(state.entries.get(1).progress() == 10 && state.entries.get(2).progress()
					== (kind == CommissionBoard.Kind.DISASSEMBLE ? 4 : 0), "clamp and no cross-credit");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void fullBagRetainsActualRollsAcrossTwoReloadsAndOnlyPaysOnce(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var wallet = Profiles.get(p);
		var state = CommissionBoard.state(p);
		var job = WorkstationRules.COMMISSION.jobs().get(4503);
		var quote = CommissionBoard.offer(job, 7717L, 3).select(true).withProgress(job.required());
		state.entries.set(0, quote);
		for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
		wallet.credits = 0;
		wallet.tech = 0;
		wallet.scrap = Long.MAX_VALUE - quote.pay().scrap() + 1;
		double before = wallet.current().exp;
		h.assertFalse(CommissionBoard.apply(p, 0), "would overflow scrap");
		h.assertTrue(state.pending.isEmpty() && state.entries.getFirst().equals(quote)
				&& wallet.credits == 0 && wallet.tech == 0 && wallet.current().exp == before, "no partial payout");
		wallet.scrap = 0;
		h.assertTrue(CommissionBoard.apply(p, 0) && state.pending.size() == 3, "hold all three pieces");
		var goods = state.pending.stream().map(ItemStack::copy).toList();
		for (var stack : goods) h.assertTrue(EquipmentQuality.of(stack).orElseThrow() == EquipmentQuality.EPIC
				&& !dev.g2xmc.player.RecallLoss.unique(stack), "wrong quality or unique");
		var ops = p.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
		for (int i = 0; i < 2; i++) {
			var nbt = CommissionBoard.State.CODEC.encodeStart(ops, state).getOrThrow();
			state = CommissionBoard.State.CODEC.parse(ops, nbt).getOrThrow();
			p.setAttached(CommissionBoard.ATTACHMENT, state);
			h.assertFalse(CommissionBoard.apply(p, 0), "replaying a paid claim");
			p.getInventory().setItem(i, ItemStack.EMPTY);
			CommissionBoard.onOpen(p);
			h.assertTrue(ItemStack.matches(goods.get(i), p.getInventory().getItem(i))
					&& state.pending.size() == 2 - i, "changed pending stack");
		}
		state.day--;
		p.getInventory().setItem(2, ItemStack.EMPTY);
		CommissionBoard.onOpen(p);
		h.assertTrue(ItemStack.matches(goods.getLast(), p.getInventory().getItem(2)) && state.pending.isEmpty()
				&& CommissionBoard.paid(p) == 0, "last stack or quota lost on rollover");
		h.assertTrue(wallet.credits == 2500 && wallet.tech == 450 && wallet.scrap == 1500, "rolled or credited twice");
		h.succeed();
	}

	@GameTest(maxTicks = 60)
	public void everyQuoteAndRewardSurvivesCodecAndHasALegalDeterministicItem(GameTestHelper h) {
		var ops = h.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
		int count = 0;
		for (var job : WorkstationRules.COMMISSION.jobs().values()) {
			for (int tier = 1; tier <= job.rewards().size(); tier++) {
				var e = CommissionBoard.offer(job, ++count, job.rewards().size() == 1 ? job.stars() : tier);
				var nbt = CommissionBoard.Entry.CODEC.encodeStart(ops, e).getOrThrow();
				h.assertTrue(CommissionBoard.Entry.CODEC.parse(ops, nbt).getOrThrow().equals(e), "quote " + e.id());
				var stack = GearLoot.dailyReward(e.quality(), e.instance());
				h.assertTrue(!stack.isEmpty() && EquipmentQuality.of(stack).orElseThrow().code() == e.pay().item() + 1
						&& !dev.g2xmc.player.RecallLoss.unique(stack)
						&& ItemStack.matches(stack, GearLoot.dailyReward(e.quality(), e.instance())), "pool " + e.id());
			}
		}
		h.assertTrue(count == 18, "full reward table");
		h.succeed();
	}
}
