package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

public final class CommissionTalentGameTest {
	/** Expose only the observed counter to the cross-package death integration test. */
	public static java.util.function.IntSupplier trackBladeHunt(ServerPlayer player) {
		var board = CommissionBoard.state(player);
		board.entries.set(0, CommissionBoardGameTest.fixture(CommissionBoard.Kind.HUNT, 5, 0, 10, 0, 0, false));
		return () -> board.entries.getFirst().progress();
	}

	@GameTest(maxTicks = 40)
	public void talentLevelMapsToThreeThroughSixTasks(GameTestHelper helper) {
		for (int level = 0; level <= 3; level++) {
			helper.assertTrue(CommissionBoard.taskTargetForLevel(level) == 3 + level,
					"talent level " + level + " must add one task per level");
		}
		helper.assertTrue(CommissionBoard.taskTargetForLevel(99) == 6,
				"task count must clamp at six");
		helper.assertTrue(CommissionBoard.MAX_TASKS == 6,
				"board maximum must remain six tasks");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void dynamicRowsPreserveBaseRerollIndexAndClaimMapping(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).current().level = 30;
		PlayerProfile profile = Profiles.get(player);
		profile.credits = 0L;
		profile.tech = 0L;
		CommissionBoard.State state = CommissionBoard.state(player);
		helper.assertTrue(CommissionBoard.size(player) == 7 && CommissionBoard.limit(player) == 3,
				"base board must offer six choices for three daily slots plus reroll");
		helper.assertTrue(CommissionBoard.label(player, CommissionBoard.REROLL_INDEX).getString()
						.contains("重掷"),
				"base reroll must remain at REROLL_INDEX");

		state.entries = new ArrayList<>(List.of(
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.SELL, 5, 0, 300L, 30L, 200.0, false),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.DISASSEMBLE, 5, 0, 300L, 30L, 200.0, false),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.HUNT, 5, 0, 300L, 30L, 200.0, false),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.HUNT, 5, 5, 700L, 60L, 500.0, false),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.SURVEY, 5, 0, 300L, 30L, 200.0, false),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.HUNT, 5, 0, 300L, 30L, 200.0, false)));
		helper.assertTrue(CommissionBoard.size(player) == 7, "six tasks plus reroll must expose seven rows");
		helper.assertTrue(CommissionBoard.label(player, 4).getString().contains("每日委托 " + state.entries.get(3).id()),
				"UI row 4 must map to task 4");
		helper.assertTrue(CommissionBoard.label(player, 6).getString().contains("每日委托 " + state.entries.get(5).id()),
				"UI row 6 must map to task 6");
		helper.assertTrue(CommissionBoard.apply(player, 4),
				"completed extra task shown at UI row 4 must be claimable");
		helper.assertTrue(state.entries.get(3).claimed(),
				"claiming UI row 4 must mark stored task index 3");
		helper.assertTrue(profile.credits == 700L && profile.tech == 60L,
				"extra task claim must pay its configured reward exactly once");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void oldThreeRowSaveExtendsWithoutDiscardingRows(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).current().level = 30;
		CommissionBoard.State state = CommissionBoard.state(player);
		List<CommissionBoard.Entry> old = new ArrayList<>(List.of(
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.SELL, 5, 4, 300L, 30L, 200.0, false),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.DISASSEMBLE, 5, 5, 300L, 30L, 200.0, false),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.HUNT, 5, 5, 700L, 60L, 500.0, true)));
		state.entries = new ArrayList<>(old);
		long day = state.day;
		long revision = state.revision;

		CommissionBoard.extendForLevel(state, player, day, revision, 3);
		helper.assertTrue(state.entries.size() == 8 && state.limit == 6, "three rows extend to six slots with eight choices");
		helper.assertTrue(state.entries.subList(0, 3).equals(old),
				"extension must preserve every existing row and its progress or claim");
		for (int i = 3; i < state.entries.size(); i++) {
			CommissionBoard.Entry added = state.entries.get(i);
			helper.assertTrue(!added.claimed() && added.progress() == 0,
					"newly added rows must start fresh");
		}
		assertKindCap(helper, state.entries);
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void rerollPreservesClaimedSlotsAndAvoidsDuplicateTargets(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).current().level = 30;
		PlayerProfile profile = Profiles.get(player);
		CommissionBoard.State state = CommissionBoard.state(player);
		CommissionBoard.Entry claimedA = CommissionBoardGameTest.fixture(
				CommissionBoard.Kind.SELL, 5, 5, 300L, 30L, 200.0, true);
		var sale = dev.g2xmc.data.WorkstationRules.COMMISSION.jobs().get(4902);
		var claimedB = CommissionBoard.offer(sale, 122, 2).select(true).withProgress(sale.required()).claim();
		state.entries = new ArrayList<>(List.of(
				claimedA,
				claimedB,
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.HUNT, 5, 2, 300L, 30L, 200.0, false).select(false),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.HUNT, 5, 1, 300L, 30L, 200.0, false).select(false),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.HUNT, 5, 0, 300L, 30L, 200.0, false).select(false),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.SURVEY, 5, 0, 300L, 30L, 200.0, false).select(false)));
		profile.credits = CommissionBoard.REROLL_COST;
		long revision = state.revision;

		helper.assertTrue(CommissionBoard.apply(player, CommissionBoard.REROLL_INDEX),
				"reroll with unclaimed rows must succeed");
		helper.assertTrue(profile.credits == 0L, "paid reroll must charge the configured fee");
		helper.assertTrue(state.revision == revision + 1L, "paid reroll must advance revision");
		helper.assertTrue(state.entries.get(0).equals(claimedA) && state.entries.get(1).equals(claimedB),
				"claimed slots must be preserved exactly");
		for (int i = 2; i < state.entries.size(); i++) {
			CommissionBoard.Entry entry = state.entries.get(i);
			helper.assertTrue(!entry.claimed() && entry.progress() == 0,
					"unclaimed slots must be rerolled to fresh progress");
		}
		assertKindCap(helper, state.entries);
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void allClaimedBoardRejectsRerollWithoutCharging(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		CommissionBoard.State state = CommissionBoard.state(player);
		state.entries = new ArrayList<>(List.of(
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.SELL, 5, 5, 300L, 30L, 200.0, true),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.DISASSEMBLE, 5, 5, 300L, 30L, 200.0, true),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.HUNT, 5, 5, 300L, 30L, 200.0, true)));
		List<CommissionBoard.Entry> before = List.copyOf(state.entries);
		long revision = state.revision;
		profile.credits = CommissionBoard.REROLL_COST;

		helper.assertFalse(CommissionBoard.apply(player, CommissionBoard.REROLL_INDEX),
				"an all-claimed board must reject reroll");
		helper.assertTrue(profile.credits == CommissionBoard.REROLL_COST,
				"a rejected reroll must not charge");
		helper.assertTrue(state.revision == revision, "a rejected reroll must not advance revision");
		helper.assertTrue(state.entries.equals(before), "a rejected reroll must not change rows");
		helper.succeed();
	}

	private static void assertKindCap(GameTestHelper helper, List<CommissionBoard.Entry> entries) {
		helper.assertTrue(entries.stream().map(CommissionBoard.Entry::id).distinct().count() == entries.size(),
				"only different IDs can repeat a kind without locations");
	}
}
