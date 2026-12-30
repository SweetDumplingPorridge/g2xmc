package dev.g2xmc.block;

import dev.g2xmc.event.G2Events;
import dev.g2xmc.block.CommissionBoard.Entry;
import dev.g2xmc.block.CommissionBoard.Kind;
import dev.g2xmc.talent.TalentProgression;
import java.util.List;
import net.minecraft.nbt.NbtOps;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

public final class CommissionDayGameTest {
	@GameTest(maxTicks = 60)
	public void onlineTickGrantsEachObservedNewDayOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertFalse(dev.g2xmc.command.G2Permissions.admin(player.createCommandSourceStack()),
				"the daily fixture must be an ordinary player");
		PlayerProfile profile = Profiles.get(player);
		profile.tech = 0L;
		int talent = Math.max(0, Math.min(3,
				profile.current().talentLevel(CommissionBoard.DAILY_TECH_TALENT)));
		long perDay = CommissionBoard.BASE_DAILY_TECH
				+ CommissionBoard.TALENT_DAILY_TECH * talent;
		CommissionBoard.State state = CommissionBoard.state(player);
		long today = Math.floorDiv(player.level().getOverworldClockTime(),
				CommissionBoard.TICKS_PER_DAY);

		state.day = today - 1L;
		state.dailyTechDay = today - 1L;
		G2Events.tickCommissions(helper.getLevel().getServer());
		helper.assertTrue(profile.tech == perDay,
				"online tick must pay the new day once while connected");
		G2Events.tickCommissions(helper.getLevel().getServer());
		helper.assertTrue(profile.tech == perDay,
				"later ticks on the same day must deduplicate");

		state.day = today - 1L;
		state.dailyTechDay = today - 1L;
		G2Events.tickCommissions(helper.getLevel().getServer());
		helper.assertTrue(profile.tech == perDay * 2L,
				"a later observed day must pay again without relogging");
		G2Events.tickCommissions(helper.getLevel().getServer());
		helper.assertTrue(profile.tech == perDay * 2L,
				"the same day must still deduplicate for an ordinary player");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void offersAreInertAndAnAcceptedJobSurvivesRerollAndDayChange(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		Profiles.get(p).current().level = 30;
		var profile = Profiles.get(p);
		var board = CommissionBoard.state(p);
		if (board.entries.getFirst().kind() == Kind.HUNT) java.util.Collections.swap(board.entries, 0, 1);
		var job = board.entries.getFirst();
		h.assertTrue(board.entries.size() == 6 && board.limit == 3, "six offers and three base slots");
		CommissionBoard.progress(p, job.kind(), 999);
		h.assertTrue(board.entries.stream().noneMatch(e -> e.accepted() || e.progress() > 0),
				"actions before acceptance must not count");
		h.assertTrue(CommissionBoard.select(p, 0), "take first offer");
		CommissionBoard.progress(p, job.kind(), 2);
		var partial = board.entries.getFirst();
		h.assertTrue(partial.active() && partial.progress() == 2, "partial progress");
		profile.credits = CommissionBoard.REROLL_COST;
		h.assertTrue(CommissionBoard.select(p, CommissionBoard.REROLL_INDEX), "refresh idle offers only");
		h.assertTrue(profile.credits == 0 && board.entries.getFirst().equals(partial), "keep progress");
		var encoded = CommissionBoard.State.CODEC.encodeStart(NbtOps.INSTANCE, board).getOrThrow();
		var restored = CommissionBoard.State.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
		p.setAttached(CommissionBoard.ATTACHMENT, restored);
		restored.day -= 4;
		CommissionBoard.onDaily(p);
		h.assertTrue(restored.entries.getFirst().equals(partial), "accepted quest survives reload and missed days");
		h.assertTrue(CommissionBoard.select(p, 0), "abandon");
		h.assertTrue(!restored.entries.getFirst().accepted() && restored.entries.getFirst().progress() == 0,
				"abandon frees a slot and clears only its progress");
		h.assertTrue(CommissionBoard.select(p, 0), "take again");
		CommissionBoard.progress(p, job.kind(), Integer.MAX_VALUE);
		CommissionBoard.flush(p);
		h.assertTrue(restored.entries.getFirst().claimed() && profile.credits == job.creditReward(), "automatic payout");
		h.assertFalse(CommissionBoard.select(p, 0), "cannot undo payment");
		CommissionBoard.sync(p);
		CommissionBoard.flush(p);
		h.assertTrue(profile.credits == job.creditReward(), "paid only once");
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void skillRanksExpandTodaysQuotaAndTopUpResearchOnlyOnce(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var profile = Profiles.get(p);
		profile.current().level = 30;
		profile.current().skillPoints = 31;
		CommissionBoard.onDaily(p);
		var board = CommissionBoard.state(p);
		var offers = List.copyOf(board.entries);
		long baseline = profile.tech;
		for (String id : List.of("battle_004", "battle_005"))
			for (int n = 0; n < 3; n++) h.assertTrue(TalentProgression.spend(p, id) == TalentProgression.Result.SPENT, id);
		for (int n = 1; n <= 3; n++) {
			h.assertTrue(TalentProgression.spend(p, "support_035") == TalentProgression.Result.SPENT, "learn " + n);
			CommissionBoard.onDaily(p);
			CommissionBoard.onDaily(p);
			h.assertTrue(board.limit == 3 + n && profile.tech == baseline + n * 100, "one payment per new rank");
			h.assertTrue(board.entries.subList(0, offers.size()).equals(offers), "published rows preserved");
		}
		h.assertTrue(board.entries.size() == 8, "eight possible choices");
		profile.current().talents.remove("support_035");
		CommissionBoard.onDaily(p);
		h.assertTrue(board.limit == 6 && profile.tech == baseline + 300, "respec cannot confiscate rewards");
		profile.current().talents.put("support_035", 3);
		CommissionBoard.onDaily(p);
		h.assertTrue(profile.tech == baseline + 300, "respec cannot duplicate rewards either");
		board.day--;
		board.dailyTechDay--;
		CommissionBoard.onDaily(p);
		h.assertTrue(profile.tech == baseline + 600 + CommissionBoard.BASE_DAILY_TECH, "new day gives full tier");
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void oneDailyBudgetAcrossCharactersAndBonusExactlyOnce(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		Profiles.get(p).current().level = 30;
		var profile = Profiles.get(p);
		var state = CommissionBoard.state(p);
		long credits = profile.credits, tech = profile.tech;
		for (int i = 0; i < 3; i++) {
			h.assertTrue(CommissionBoard.select(p, CommissionBoard.row(i)), "select " + i);
			Entry entry = state.entries.get(i);
			credits += entry.creditReward();
			tech += entry.techReward();
			CommissionBoardGameTest.complete(p, entry);
		}
		h.assertFalse(CommissionBoard.select(p, 4), "fourth job is locked");
		CommissionBoard.flush(p);
		h.assertTrue(CommissionBoard.paid(p) == 3 && profile.credits == credits && profile.tech == tech + 500,
				"three payouts and one research bonus");
		h.assertFalse(CommissionBoard.select(p, 3), "no paid reroll after quota");
		profile.current().talents.put("support_035", 3);
		CommissionBoard.onDaily(p);
		for (int i = 3; i < 6; i++) {
			h.assertTrue(CommissionBoard.select(p, CommissionBoard.row(i)), "talent slot " + i);
			Entry entry = state.entries.get(i);
			credits += entry.creditReward();
			tech += entry.techReward();
			CommissionBoardGameTest.complete(p, entry);
			CommissionBoard.flush(p);
		}
		h.assertTrue(CommissionBoard.paid(p) == 6 && profile.credits == credits && profile.tech == tech + 500 + 300,
				"six payments, single bonus, three talent increments");
		dev.g2xmc.character.CharacterSwitch.switchTo(p, "mmj", false);
		h.assertTrue(profile.active.equals("mmj") && CommissionBoard.paid(p) == 6, "shared completion count");
		h.assertFalse(CommissionBoard.select(p, 7), "seventh locked on the other character");
		state.day--;
		CommissionBoard.onDaily(p);
		h.assertTrue(CommissionBoard.paid(p) == 0 && CommissionBoard.limit(p) == 3,
				"only the new active build sets tomorrow's base limit");
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void carriedJobsCannotOverpayAfterLosingTalent(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		Profiles.get(p).current().level = 30;
		var profile = Profiles.get(p);
		profile.current().talents.put("support_035", 3);
		var state = CommissionBoard.state(p);
		for (int i = 0; i < 6; i++) h.assertTrue(CommissionBoard.select(p, CommissionBoard.row(i)), "take " + i);
		profile.current().talents.clear();
		state.day--;
		CommissionBoard.onDaily(p);
		h.assertTrue(state.limit == 3 && state.entries.stream().filter(Entry::active).count() == 6, "all six carried");
		for (var e : List.copyOf(state.entries)) CommissionBoardGameTest.complete(p, e);
		CommissionBoard.flush(p);
		h.assertTrue(CommissionBoard.paid(p) == 3 && state.entries.stream().filter(Entry::active).count() == 3,
				"one tick cannot exceed the shared cap");
		state.day--;
		CommissionBoard.onDaily(p);
		CommissionBoard.flush(p);
		h.assertTrue(CommissionBoard.paid(p) == 3 && state.entries.stream().noneMatch(Entry::active),
				"queued jobs auto-pay once when capacity returns");
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void bonusAndThirdRewardAreAtomicWhenBalanceIsFull(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var profile = Profiles.get(p);
		var state = CommissionBoard.state(p);
		for (int i = 0; i < 3; i++) {
			CommissionBoard.select(p, i);
			CommissionBoardGameTest.complete(p, state.entries.get(i));
		}
		h.assertTrue(CommissionBoard.apply(p, 0) && CommissionBoard.apply(p, 1), "first two settled");
		var last = state.entries.get(2);
		profile.tech = Long.MAX_VALUE - last.techReward() - CommissionBoard.BONUS + 1;
		long before = profile.credits;
		CommissionBoard.flush(p);
		h.assertTrue(CommissionBoard.paid(p) == 2 && profile.credits == before, "no partial payout");
		profile.tech--;
		CommissionBoard.onDaily(p);
		CommissionBoard.flush(p);
		h.assertTrue(profile.tech == Long.MAX_VALUE && CommissionBoard.paid(p) == 3
				&& profile.credits == before + last.creditReward(), "retry pays exactly once");
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void noFeeForPermutingAllEligibleBeginnerOffers(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var profile = Profiles.get(p);
		profile.credits = 1000;
		profile.current().talents.put("support_035", 3);
		var state = CommissionBoard.state(p);
		var before = List.copyOf(state.entries);
		h.assertTrue(before.size() == 3, "one actual ID per beginner activity");
		h.assertFalse(CommissionBoard.select(p, CommissionBoard.REROLL_INDEX), "nothing new to offer");
		h.assertTrue(before.equals(state.entries) && profile.credits == 1000, "nothing charged or moved");
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void originalPoolGatesAndEligibleBodies(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var profile = Profiles.get(p);
		var state = CommissionBoard.state(p);
		for (int level : List.of(1, 14, 15, 19, 20, 29, 30, 100)) {
			profile.current().level = level;
			state.day--;
			CommissionBoard.onDaily(p);
			h.assertTrue(state.entries.size() == (level < 15 ? 3 : 6), "offer count at " + level);
			h.assertTrue(state.entries.stream().map(Entry::id).distinct().count() == state.entries.size(), "duplicate ID");
			h.assertTrue(state.entries.stream().map(Entry::kind).distinct().count() == 3, "diverse candidates");
			h.assertTrue(state.entries.stream().allMatch(e -> e.id() >= 4500 && e.id() % 100 <= (level >= 30 ? 3 : level >= 15 ? 2 : 1)),
					"out of level or missing site");
		}
		var level = h.getLevel();
		var mob = dev.g2xmc.entity.G2Entities.NECROMORPH.spawn(level,
				h.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)), net.minecraft.world.entity.EntitySpawnReason.EVENT);
		h.assertTrue(mob != null, "spawn infected");
		for (int i = 0; i < 2; i++) {
			var job = dev.g2xmc.data.WorkstationRules.COMMISSION.jobs().get(4501 + i);
			state.entries.set(i, CommissionBoard.offer(job, i, job.stars()).select(true).withProgress(job.required() - 1));
		}
		dev.g2xmc.entity.Necromorphs.makeElite(mob);
		mob.hurtServer(level, level.damageSources().playerAttack(p), 1000.0f);
		h.assertTrue(!mob.isAlive() && state.entries.get(0).progress() == 100 && state.entries.get(1).progress() == 200,
				"credit a matching elite death to both accepted jobs once");
		CommissionBoard.flush(p);
		h.assertTrue(CommissionBoard.paid(p) == 2, "two matching rewards");
		h.succeed();
	}
}
