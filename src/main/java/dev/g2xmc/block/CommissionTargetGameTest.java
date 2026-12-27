// src/main/java/dev/g2xmc/block/CommissionTargetGameTest.java
package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

public final class CommissionTargetGameTest {
	@GameTest(maxTicks = 40)
	public void boardExposesThreeCommissionsAndPaidReroll(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(CommissionBoard.size(player) == 7 && CommissionBoard.limit(player) == 3,
				"expected six offers, a reroll and three daily slots, got " + CommissionBoard.size(player));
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
			CommissionBoardGameTest.complete(player, entry);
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
		CommissionBoardGameTest.complete(player, first);
		helper.assertFalse(CommissionBoard.apply(player, 0),
				"a second claim must be rejected");
		helper.assertTrue(profile.credits == creditsAfter && profile.tech == techAfter,
				"a duplicate claim must not pay again");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void rerollValidatesPaymentAndResetsProgress(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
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

	@GameTest(maxTicks = 40)
	public void persistentStateCodecRoundTripsProgressClaimsAndRevision(GameTestHelper helper) {
		CommissionBoard.State state = new CommissionBoard.State();
		state.day = 42L;
		state.revision = 2L;
		state.entries = new ArrayList<>(List.of(
				new CommissionBoard.Entry(CommissionBoard.Kind.SELL,
						25, 7, 1500L, 120L, 1200.0, false),
				new CommissionBoard.Entry(CommissionBoard.Kind.DISASSEMBLE,
						5, 5, 300L, 30L, 200.0, true),
				new CommissionBoard.Entry(CommissionBoard.Kind.ELITE,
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
			CommissionBoardGameTest.complete(player, entry);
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

	@GameTest(maxTicks = 40)
	public void legacyEntryKeepsTargetCompatibilityAndAllSixKindsExist(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		CommissionBoard.State state = CommissionBoard.state(player);
		CommissionBoard.Entry legacy = new CommissionBoard.Entry(
				CommissionBoard.Kind.KILL_TARGET, 5, 0, 300L, 30L, 200.0, false);
		helper.assertTrue(legacy.target().isEmpty(),
				"legacy seven-argument entry must default to an empty target");
		state.entries.set(0, legacy);
		helper.assertTrue(CommissionBoard.label(player, 0).getString().contains("指定侵染怪"),
				"legacy target commission must remain visible");
		Tag legacyTag = CommissionBoard.State.CODEC.encodeStart(NbtOps.INSTANCE, state)
				.getOrThrow();
		CommissionBoard.State legacyDecoded = CommissionBoard.State.CODEC
				.parse(NbtOps.INSTANCE, legacyTag).getOrThrow();
		helper.assertTrue(legacyDecoded.entries.get(0).kind() == CommissionBoard.Kind.KILL_TARGET
						&& legacyDecoded.entries.get(0).target().isEmpty(),
				"legacy target commission must survive codec without being dropped");

		state.entries.set(0, new CommissionBoard.Entry(CommissionBoard.Kind.KILL_TARGET,
				"ENDERMAN", 5, 0, 300L, 30L, 200.0, false));
		helper.assertTrue(CommissionBoard.label(player, 0).getString().contains("末影人"),
				"explicit target must be displayed on the commission");

		helper.assertTrue(CommissionBoard.Kind.values().length == 6,
				"all six commission kinds must remain available");
		helper.assertTrue(CommissionBoard.Target.values().length == 6,
				"target commissions must offer the six required body types");
		Set<CommissionBoard.Kind> displayed = EnumSet.noneOf(CommissionBoard.Kind.class);
		for (CommissionBoard.Kind kind : CommissionBoard.Kind.values()) {
			helper.assertTrue(!kind.display().isBlank(), "kind label must not be blank: " + kind);
			displayed.add(kind);
		}
		for (CommissionBoard.Target target : CommissionBoard.Target.values()) {
			helper.assertTrue(!target.display().isBlank(), "target label must not be blank: " + target);
		}
		helper.assertTrue(displayed.size() == 6, "every commission kind must have a distinct entry");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void progressUsesReportedAmountsAndNeverIssuesCurrency(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.credits = 0L;
		CommissionBoard.State state = CommissionBoard.state(player);
		state.entries = new ArrayList<>(List.of(
				new CommissionBoard.Entry(CommissionBoard.Kind.KILL_ENEMY,
						10, 0, 300L, 30L, 200.0, false),
				new CommissionBoard.Entry(CommissionBoard.Kind.LOOT_CREDITS,
						10, 0, 300L, 30L, 200.0, false),
				new CommissionBoard.Entry(CommissionBoard.Kind.DISASSEMBLE,
						3, 0, 300L, 30L, 200.0, false)
		));

		CommissionBoard.progress(player, CommissionBoard.Kind.KILL_ENEMY, 4);
		helper.assertTrue(state.entries.get(0).progress() == 4,
				"KILL_ENEMY must advance by reported kill-credit amount");
		CommissionBoard.progress(player, CommissionBoard.Kind.LOOT_CREDITS, 20);
		helper.assertTrue(state.entries.get(1).progress() == 10,
				"LOOT_CREDITS must advance by looted credit amount and cap at required");
		CommissionBoard.progress(player, CommissionBoard.Kind.DISASSEMBLE, 2);
		helper.assertTrue(state.entries.get(2).progress() == 2,
				"DISASSEMBLE must advance by dismantled item count");

		state.entries.set(0, new CommissionBoard.Entry(CommissionBoard.Kind.SELL,
				2, 0, 300L, 30L, 200.0, false));
		CommissionBoard.progress(player, CommissionBoard.Kind.SELL, 1);
		helper.assertTrue(state.entries.get(0).progress() == 1, "SELL must advance by sold count");
		CommissionBoard.progress(player, CommissionBoard.Kind.SELL, 5);
		helper.assertTrue(state.entries.get(0).progress() == 2,
				"SELL must cap at the required count");
		helper.assertTrue(profile.credits == 0L,
				"progress events must not issue credits");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void realBodiesAdvanceOnlyTheirOwnHunt(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var state = CommissionBoard.state(player);
		var types = List.of(dev.g2xmc.entity.G2Entities.NECROMORPH, dev.g2xmc.entity.G2Entities.NECROMORPH_SKELETON,
				dev.g2xmc.entity.G2Entities.NECROMORPH_SPIDER, dev.g2xmc.entity.G2Entities.NECROMORPH_CREEPER,
				dev.g2xmc.entity.G2Entities.NECROMORPH_ENDERMAN, dev.g2xmc.entity.G2Entities.NECROMORPH_BRUTE);
		var targets = List.of("ZOMBIE", "SKELETON", "SPIDER", "CREEPER", "ENDERMAN", "BRUTE");
		var why = net.minecraft.world.entity.EntitySpawnReason.EVENT;
		for (int i = 0; i < types.size(); i++) {
			state.entries = new ArrayList<>(List.of(new CommissionBoard.Entry(CommissionBoard.Kind.KILL_TARGET,
					targets.get(i), 4, 0, 300L, 30L, 200.0, false)));
			for (var vanilla : List.of(net.minecraft.world.entity.EntityTypes.ZOMBIE,
					net.minecraft.world.entity.EntityTypes.RAVAGER, net.minecraft.world.entity.EntityTypes.SKELETON)) {
				var mob = vanilla.create(helper.getLevel(), why);
				CommissionBoard.onKill(player, mob);
				mob.discard();
			}
			helper.assertTrue(state.entries.getFirst().progress() == 0, "vanilla kill advanced " + targets.get(i));
			for (int j = 0; j < types.size(); j++) {
				var mob = types.get(j).create(helper.getLevel(), why);
				CommissionBoard.onKill(player, mob);
				mob.discard();
				helper.assertTrue(state.entries.getFirst().progress() == (j < i ? 0 : 1),
						"wrong credit for " + targets.get(j) + " on " + targets.get(i));
			}
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void onKillOnlyAdvancesMatchingTargetAndElite(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		CommissionBoard.State state = CommissionBoard.state(player);
		state.entries = new ArrayList<>(List.of(
				new CommissionBoard.Entry(CommissionBoard.Kind.KILL_TARGET,
						"ZOMBIE", 2, 0, 300L, 30L, 200.0, false),
				new CommissionBoard.Entry(CommissionBoard.Kind.ELITE,
						2, 0, 300L, 30L, 200.0, false),
				new CommissionBoard.Entry(CommissionBoard.Kind.SELL,
						2, 0, 300L, 30L, 200.0, false)
		));

		CommissionBoard.progress(player, CommissionBoard.Kind.KILL_TARGET, 9);
		CommissionBoard.progress(player, CommissionBoard.Kind.ELITE, 9);
		helper.assertTrue(state.entries.get(0).progress() == 0
						&& state.entries.get(1).progress() == 0,
				"generic progress must not bypass kill-specific reporting");

		CommissionBoard.onKillEvent(player, "ZOMBIE", false);
		helper.assertTrue(state.entries.get(0).progress() == 1
						&& state.entries.get(1).progress() == 0
						&& state.entries.get(2).progress() == 0,
				"ordinary zombie kill must advance only the matching target entry");
		CommissionBoard.onKillEvent(player, "SKELETON", true);
		helper.assertTrue(state.entries.get(0).progress() == 1
						&& state.entries.get(1).progress() == 1,
				"wrong-body elite must advance only the elite entry");
		CommissionBoard.onKillEvent(player, "ZOMBIE", true);
		helper.assertTrue(state.entries.get(0).progress() == 2
						&& state.entries.get(1).progress() == 2,
				"matching elite must advance target and elite once each");
		CommissionBoard.onKillEvent(player, "ZOMBIE", true);
		helper.assertTrue(state.entries.get(0).progress() == 2
						&& state.entries.get(1).progress() == 2,
				"completed kill entries must remain capped");
		helper.assertTrue(state.entries.get(2).progress() == 0,
				"kill events must not advance a sell entry");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void dailyTechIsPaidOncePerDayAndRerollDoesNotDuplicate(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		// JOIN has already run onDaily for this ordinary player.
		helper.assertTrue(profile.tech >= CommissionBoard.BASE_DAILY_TECH, "login must grant daily tech");
		profile.credits = 0L;
		int talent = Math.max(0, Math.min(3,
				profile.current().talentLevel(CommissionBoard.DAILY_TECH_TALENT)));
		long perDay = CommissionBoard.BASE_DAILY_TECH
				+ CommissionBoard.TALENT_DAILY_TECH * talent;

		CommissionBoard.onDaily(player);
		helper.assertTrue(profile.tech == perDay,
				"daily tech mismatch: expected " + perDay + ", got " + profile.tech);
		CommissionBoard.onDaily(player);
		helper.assertTrue(profile.tech == perDay,
				"same-day daily tech must be granted only once");

		profile.credits = CommissionBoard.REROLL_COST;
		helper.assertTrue(CommissionBoard.apply(player, CommissionBoard.REROLL_INDEX),
				"paid reroll must succeed");
		helper.assertTrue(profile.tech == perDay,
				"paid reroll must not grant daily tech again");

		CommissionBoard.State state = CommissionBoard.state(player);
		long today = Math.floorDiv(player.level().getOverworldClockTime(),
				CommissionBoard.TICKS_PER_DAY);
		state.day = today - 1L;
		state.dailyTechDay = today - 1L;
		CommissionBoard.onDaily(player);
		helper.assertTrue(profile.tech == perDay * 2L,
				"a new world day must grant daily tech exactly once");
		CommissionBoard.onDaily(player);
		helper.assertTrue(profile.tech == perDay * 2L,
				"repeated refresh on the same new day must stay deduplicated");
		helper.succeed();
	}
}
