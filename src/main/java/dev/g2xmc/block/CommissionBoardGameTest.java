// src/main/java/dev/g2xmc/block/CommissionBoardGameTest.java
package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

public final class CommissionBoardGameTest {
	@GameTest(maxTicks = 40)
	public void boardExposesThreeCommissionsAndPaidReroll(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(CommissionBoard.size(player) == 4 && CommissionBoard.limit(player) == 3,
				"expected three eligible offers, a reroll and three daily slots, got " + CommissionBoard.size(player));
		for (int i = 0; i < CommissionBoard.ENTRIES; i++) {
			String text = CommissionBoard.label(player, i).getString();
			helper.assertTrue(!text.isBlank(), "commission label " + i + " is blank");
		}
		String reroll = CommissionBoard.label(player, CommissionBoard.REROLL_INDEX).getString();
		helper.assertTrue(reroll.contains("200"), "reroll label must advertise the 200 credit cost");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void claimRequiresCompletionPaysOnceAndRejectsDuplicates(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.credits = 0L;
		profile.tech = 0L;
		CommissionBoard.state(player);
		List<CommissionBoard.Entry> entries =
				List.copyOf(CommissionBoard.state(player).entries);
		CommissionBoard.Entry first = entries.get(0);

		helper.assertFalse(CommissionBoard.apply(player, 0),
				"an unfinished commission must not be claimable");
		helper.assertTrue(profile.credits == 0L && profile.tech == 0L,
				"a refused claim must not pay");

		for (CommissionBoard.Entry entry : entries.subList(0, CommissionBoard.ENTRIES)) {
			complete(player, entry);
		}
		helper.assertTrue(CommissionBoard.apply(player, 0),
				"the completed first commission should be claimable");
		helper.assertTrue(profile.credits == first.creditReward(),
				"credits reward mismatch: expected " + first.creditReward()
						+ ", got " + profile.credits);
		helper.assertTrue(profile.tech == first.techReward(),
				"tech reward mismatch: expected " + first.techReward()
						+ ", got " + profile.tech);

		long creditsAfter = profile.credits;
		long techAfter = profile.tech;
		complete(player, first);
		helper.assertFalse(CommissionBoard.apply(player, 0),
				"a second claim must be rejected");
		helper.assertTrue(profile.credits == creditsAfter && profile.tech == techAfter,
				"a duplicate claim must not pay again");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void rerollValidatesPaymentAndResetsProgress(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).current().level = 30;
		PlayerProfile profile = Profiles.get(player);
		CommissionBoard.state(player);
		CommissionBoard.State state = CommissionBoard.state(player);
		long day = state.day;
		long revision = state.revision;
		List<CommissionBoard.Entry> before = List.copyOf(state.entries);

		profile.credits = CommissionBoard.REROLL_COST - 1L;
		helper.assertFalse(CommissionBoard.apply(player, CommissionBoard.REROLL_INDEX),
				"reroll must fail when credits are below the cost");
		helper.assertTrue(profile.credits == CommissionBoard.REROLL_COST - 1L,
				"a refused reroll must not charge");
		helper.assertTrue(state.entries.equals(before),
				"a refused reroll must not change the commissions");

		profile.credits = CommissionBoard.REROLL_COST;
		helper.assertTrue(CommissionBoard.apply(player, CommissionBoard.REROLL_INDEX),
				"reroll should succeed with exactly enough credits");
		helper.assertTrue(profile.credits == 0L,
				"reroll must charge exactly 200 credits, left " + profile.credits);
		helper.assertTrue(state.revision == revision + 1L,
				"reroll must advance the revision so the roll changes");
		for (CommissionBoard.Entry entry : state.entries) {
			helper.assertTrue(entry.progress() == 0 && !entry.claimed(),
					"rerolled commissions must start fresh");
		}

		state.day = day - 1L;
		profile.credits = 0L;
		helper.assertTrue(CommissionBoard.apply(player, CommissionBoard.REROLL_INDEX),
				"a day rollover click should perform a free refresh");
		helper.assertTrue(profile.credits == 0L,
				"a day rollover refresh must not charge");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void rerollPreservesClaimedEntriesAndRefusesWhenAllClaimed(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).current().level = 30;
		PlayerProfile profile = Profiles.get(player);
		profile.credits = 0L;
		profile.tech = 0L;
		CommissionBoard.State state = CommissionBoard.state(player);
		CommissionBoard.Entry first = state.entries.get(0);
		complete(player, first);
		helper.assertTrue(CommissionBoard.apply(player, 0),
				"the first completed commission should be claimable");
		CommissionBoard.Entry claimed = state.entries.get(0);
		helper.assertTrue(claimed.claimed(), "claimed flag must be set");

		profile.credits = CommissionBoard.REROLL_COST;
		helper.assertTrue(CommissionBoard.apply(player, CommissionBoard.REROLL_INDEX),
				"reroll should still refresh the two unclaimed slots");
		helper.assertTrue(profile.credits == 0L,
				"reroll must charge exactly 200 credits");
		helper.assertTrue(state.entries.get(0).equals(claimed),
				"a reroll must preserve the claimed entry exactly");
		for (int i = 1; i < CommissionBoard.ENTRIES; i++) {
			CommissionBoard.Entry entry = state.entries.get(i);
			helper.assertTrue(!entry.claimed() && entry.progress() == 0,
					"unclaimed slots must start fresh after reroll");
		}

		for (int i = 1; i < CommissionBoard.ENTRIES; i++) {
			CommissionBoard.Entry entry = state.entries.get(i);
			complete(player, entry);
			helper.assertTrue(CommissionBoard.apply(player, i),
					"the remaining commission " + i + " should be claimable");
		}
		long techAfterAll = profile.tech;
		helper.assertTrue(profile.credits > 0L, "claims must pay credits");
		profile.credits = CommissionBoard.REROLL_COST;
		helper.assertFalse(CommissionBoard.apply(player, CommissionBoard.REROLL_INDEX),
				"an all-claimed board must reject reroll");
		helper.assertTrue(profile.credits == CommissionBoard.REROLL_COST,
				"a refused reroll must not charge");
		helper.assertTrue(profile.tech == techAfterAll,
				"a refused reroll must not change tech");
		for (int i = 0; i < CommissionBoard.ENTRIES; i++) {
			helper.assertTrue(state.entries.get(i).claimed(),
					"all claimed commissions must stay claimed");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void persistentStateCodecRoundTripsProgressClaimsAndRevision(GameTestHelper helper) {
		CommissionBoard.State state = new CommissionBoard.State();
		state.day = 42L;
		state.revision = 2L;
		state.entries = new ArrayList<>(List.of(
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.SELL,
						25, 7, 1500L, 120L, 1200.0, false),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.DISASSEMBLE,
						5, 5, 300L, 30L, 200.0, true),
				CommissionBoardGameTest.fixture(CommissionBoard.Kind.HUNT,
						12, 12, 700L, 60L, 500.0, false)
		));

		Tag encoded = CommissionBoard.State.CODEC.encodeStart(NbtOps.INSTANCE, state)
				.getOrThrow();
		CommissionBoard.State decoded = CommissionBoard.State.CODEC
				.parse(NbtOps.INSTANCE, encoded).getOrThrow();

		helper.assertTrue(decoded.day == state.day, "day did not survive codec round-trip");
		helper.assertTrue(decoded.revision == state.revision,
				"revision did not survive codec round-trip");
		helper.assertTrue(decoded.entries.equals(state.entries),
				"entries did not survive codec round-trip");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void claimedCommissionSurvivesReloadAndRejectsReplay(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.credits = 0L;
		profile.tech = 0L;
		CommissionBoard.State state = CommissionBoard.state(player);
		List<CommissionBoard.Entry> entries = List.copyOf(state.entries);
		CommissionBoard.Entry target = entries.get(0);
		for (CommissionBoard.Entry entry : entries.subList(0, CommissionBoard.ENTRIES)) {
			complete(player, entry);
		}
		helper.assertTrue(CommissionBoard.apply(player, 0),
				"a completed commission must be claimable");
		helper.assertTrue(profile.credits == target.creditReward()
						&& profile.tech == target.techReward(),
				"claim must pay the configured credits and tech once");

		CommissionBoard.State persisted = player.getAttached(CommissionBoard.ATTACHMENT);
		helper.assertTrue(persisted != null && persisted.entries.get(0).claimed(),
				"the claimed flag must be stored in the persistent attachment state");
		Tag saved = CommissionBoard.State.CODEC.encodeStart(NbtOps.INSTANCE, persisted)
				.getOrThrow();
		CommissionBoard.State reloaded = CommissionBoard.State.CODEC
				.parse(NbtOps.INSTANCE, saved).getOrThrow();
		helper.assertTrue(reloaded.entries.get(0).claimed(),
				"the claimed flag must survive a save/reload codec round-trip");
		player.setAttached(CommissionBoard.ATTACHMENT, reloaded);

		long creditsAfter = profile.credits;
		long techAfter = profile.tech;
		helper.assertFalse(CommissionBoard.apply(player, 0),
				"a reloaded claimed commission must still reject a replay");
		helper.assertTrue(profile.credits == creditsAfter && profile.tech == techAfter,
				"a reloaded duplicate claim must not pay again");
		helper.succeed();
	}

	static void complete(ServerPlayer player, CommissionBoard.Entry entry) {
		if (!entry.accepted()) {
			int index = CommissionBoard.state(player).entries.indexOf(entry);
			// A duplicate claim test intentionally reports the old, already paid job again.
			if (index >= 0 && !CommissionBoard.select(player, CommissionBoard.row(index)))
				throw new AssertionError("Could not select offer " + index);
		}
		if (entry.kind() == CommissionBoard.Kind.HUNT) {
			for (int i = 0; i < entry.required(); i++) {
				CommissionBoard.onKillEvent(player, dev.g2xmc.entity.Variant.MELEE);
			}
		} else {
			CommissionBoard.progress(player, entry.kind(), entry.required());
		}
	}

	static CommissionBoard.Entry fixture(CommissionBoard.Kind kind, int required, int progress, long credits,
			long tech, double exp, boolean claimed) {
		var job = dev.g2xmc.data.WorkstationRules.COMMISSION.jobs().values().stream()
				.filter(j -> CommissionBoard.Kind.of(j.id()) == kind).findFirst().orElseThrow();
		var pay = new dev.g2xmc.data.WorkstationRules.Reward((int) exp, credits, tech, 0, 1, 1);
		return new CommissionBoard.Entry(job.id(), 55L, 1, required, progress, pay, claimed, true, java.util.Optional.empty());
	}
}
