// src/main/java/dev/g2xmc/block/CommissionBoardBoundaryGameTest.java
package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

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
		return new CommissionBoard.Entry(kind, required, progress, credits, tech, 0.0, false);
	}

	private static CommissionBoard.Entry targetEntry(int required, int progress) {
		return new CommissionBoard.Entry(CommissionBoard.Kind.KILL_TARGET, "ZOMBIE",
				required, progress, 0L, 0L, 0.0, false);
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
				entry(CommissionBoard.Kind.LOOT_CREDITS, 1, 0, 300L, 30L),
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
	public void allSixCommissionKindsAdvanceOnlyThroughTheirOwnTriggers(
			GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.credits = 0L;
		profile.tech = 0L;
		CommissionBoard.State state = install(player,
				entry(CommissionBoard.Kind.KILL_ENEMY, 10, 0, 0L, 0L),
				entry(CommissionBoard.Kind.LOOT_CREDITS, 10, 0, 0L, 0L),
				entry(CommissionBoard.Kind.DISASSEMBLE, 10, 0, 0L, 0L));

		CommissionBoard.progress(player, CommissionBoard.Kind.KILL_ENEMY, 3);
		CommissionBoard.progress(player, CommissionBoard.Kind.LOOT_CREDITS, 4);
		CommissionBoard.progress(player, CommissionBoard.Kind.DISASSEMBLE, 2);
		helper.assertTrue(state.entries.get(0).progress() == 3,
				"KILL_ENEMY must advance by obtained credits, not event count");
		helper.assertTrue(state.entries.get(1).progress() == 4,
				"LOOT_CREDITS must advance by obtained credits, not event count");
		helper.assertTrue(state.entries.get(2).progress() == 2,
				"DISASSEMBLE must advance by the dismantled item count");

		state.entries = new ArrayList<>(List.of(
				entry(CommissionBoard.Kind.SELL, 10, 0, 0L, 0L),
				targetEntry(10, 0),
				entry(CommissionBoard.Kind.ELITE, 10, 0, 0L, 0L)));

		CommissionBoard.progress(player, CommissionBoard.Kind.SELL, 5);
		CommissionBoard.progress(player, CommissionBoard.Kind.KILL_TARGET, 9);
		CommissionBoard.progress(player, CommissionBoard.Kind.ELITE, 9);
		helper.assertTrue(state.entries.get(1).progress() == 0
						&& state.entries.get(2).progress() == 0,
				"generic progress must not trigger target or elite kills");

		CommissionBoard.onKillEvent(player, "ZOMBIE", false);
		helper.assertTrue(state.entries.get(1).progress() == 1
						&& state.entries.get(2).progress() == 0,
				"a matching ordinary kill must advance only KILL_TARGET");
		CommissionBoard.onKillEvent(player, "SKELETON", true);
		helper.assertTrue(state.entries.get(1).progress() == 1
						&& state.entries.get(2).progress() == 1,
				"an elite kill of another body must advance only ELITE");
		CommissionBoard.onKillEvent(player, "ZOMBIE", true);
		helper.assertTrue(state.entries.get(1).progress() == 2
						&& state.entries.get(2).progress() == 2,
				"a matching elite kill must advance both matching kinds once");
		helper.assertTrue(state.entries.get(0).progress() == 5,
				"kill triggers must not advance SELL");
		CommissionBoard.progress(player, CommissionBoard.Kind.SELL, 99);
		helper.assertTrue(state.entries.get(0).progress() == 10,
				"progress must cap at the commission requirement");
		helper.assertTrue(profile.credits == 0L && profile.tech == 0L,
				"progress triggers must never issue currency");
		helper.succeed();
	}
}
