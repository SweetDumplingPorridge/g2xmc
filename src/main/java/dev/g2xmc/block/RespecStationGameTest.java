package dev.g2xmc.block;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.SkillProgression;
import dev.g2xmc.talent.TalentRules;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** WP5: respec charges once, refunds the recorded points, and preserves auto nodes. */
public final class RespecStationGameTest {
	@GameTest(maxTicks = 60)
	public void stoneRebuildsCorruptedBalancesFromTheCurrentCharacterLevel(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var profile = Profiles.get(player);
		var state = profile.current();
		state.level = 17;
		state.statePoints = 900;
		state.skillPoints = 0;
		helper.assertTrue(RespecStation.apply(player, RespecStation.STATS), "repair excess balance");
		helper.assertTrue(state.statePoints == 8 && state.skillPoints == 0, "repair only selected balance");
		helper.assertTrue(RespecStation.apply(player, RespecStation.TALENTS), "repair missing balance");
		helper.assertTrue(state.skillPoints == 18, "talents depend on G2 level");
		helper.assertFalse(RespecStation.apply(player, RespecStation.TALENTS), "repair must be idempotent");
		player.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void statsRespecChargesOnceAndRefusesWithoutTech(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		state.stats.clear();
		state.level = 5;
		state.stats.put("vit", 2);
		state.stats.put("pow", 1);
		state.statePoints = 1;
		profile.tech = 599;

		helper.assertTrue(RespecStation.size(player) == 2, "the station must expose two rows");
		String label = RespecStation.label(player, RespecStation.STATS).getString();
		helper.assertTrue(label.contains("3") && label.contains("600"),
				"the stat label must show refund 3 and cost 600, was " + label);
		helper.assertFalse(RespecStation.apply(player, RespecStation.STATS),
				"insufficient tech must refuse the stat respec");
		helper.assertTrue(state.stats.getOrDefault("vit", 0) == 2
						&& state.stats.getOrDefault("pow", 0) == 1,
				"a refused stat respec must leave allocated stats unchanged");
		helper.assertTrue(state.statePoints == 1 && profile.tech == 599,
				"a refused stat respec must not move points or tech");

		profile.tech = 700;
		helper.assertTrue(RespecStation.apply(player, RespecStation.STATS),
				"the stat respec must succeed with enough tech");
		helper.assertTrue(state.stats.isEmpty(), "allocated stats must be cleared");
		helper.assertTrue(state.statePoints == 4, "all 3 allocated points must be refunded, had "
				+ state.statePoints);
		helper.assertTrue(profile.tech == 100, "exactly 600 tech must be charged, had " + profile.tech);

		helper.assertFalse(RespecStation.apply(player, RespecStation.STATS),
				"a second stat respec must be refused");
		helper.assertTrue(state.statePoints == 4 && profile.tech == 100,
				"a repeated stat respec must not refund or charge again");
		helper.assertFalse(RespecStation.apply(player, 99), "an unknown row must be refused");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void talentRespecRefundsPaidPointsKeepsAutoAndDoesNotDoubleRefund(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		TalentDefinition manual = null;
		TalentDefinition auto = null;
		for (TalentDefinition def : GameplayData.talents().values()) {
			if (manual == null && def.layer() < TalentRules.LAYERS) {
				manual = def;
			}
			if (auto == null && def.layer() >= TalentRules.LAYERS) {
				auto = def;
			}
			if (manual != null && auto != null) {
				break;
			}
		}
		helper.assertTrue(manual != null && auto != null,
				"the formal talent table must contain a manual node and an auto node");

		state.skillPoints = 7;
		state.skills.clear();
		state.paid.clear();
		state.talents.clear();
		state.skills.put("aya_ultimate", 3);
		state.paid.put("aya_ultimate", 3);
		state.talents.put(manual.id(), 2);
		state.talents.put(auto.id(), 1);
		state.talents.put("unknown_future_talent", 2);
		profile.tech = 500;

		int refund = 3 + 2 * Math.max(0, manual.costPerLevel());
		state.level = 6 + refund;
		String label = RespecStation.label(player, RespecStation.TALENTS).getString();
		helper.assertTrue(label.contains(String.valueOf(refund)) && label.contains("200"),
				"the talent label must show the recorded refund and two billable entries, was " + label);
		helper.assertTrue(RespecStation.apply(player, RespecStation.TALENTS),
				"the talent and skill respec must succeed");
		helper.assertTrue(state.skills.isEmpty() && state.paid.isEmpty(),
				"learned skills and their paid ledger must be cleared together");
		helper.assertTrue(state.talentLevel(manual.id()) == 0, "manual talent levels must be cleared");
		helper.assertTrue(state.talentLevel(auto.id()) == 1,
				"the automatic layer-11 node must be preserved");
		helper.assertTrue(state.talentLevel("unknown_future_talent") == 2,
				"unknown future talent entries must be preserved without a refund");
		helper.assertTrue(state.skillPoints == 7 + refund,
				"only recorded paid points must be refunded, expected " + (7 + refund)
						+ " had " + state.skillPoints);
		helper.assertTrue(profile.tech == 300,
				"two refundable entries must cost 200 tech, had " + profile.tech);

		helper.assertFalse(RespecStation.apply(player, RespecStation.TALENTS),
				"a second talent respec must be refused");
		helper.assertTrue(state.talentLevel(auto.id()) == 1,
				"the automatic node must survive a repeated respec");
		helper.assertTrue(state.talentLevel("unknown_future_talent") == 2,
				"unknown future talent entries must survive a repeated respec");
		helper.assertTrue(state.skillPoints == 7 + refund && profile.tech == 300,
				"a repeated talent respec must not refund or charge again");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void ultimateUpgradeRespecRefundsCumulativePaidPoints(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.active = "aya";
		CharacterState state = profile.current();
		state.skills.clear();
		state.paid.clear();
		state.level = 9;
		state.skillPoints = 10;
		profile.tech = 100;

		int cost = SkillProgression.levelCost("aya_ultimate");
		for (int level = 1; level <= SkillProgression.ULTIMATE_MAX_LEVEL; level++) {
			helper.assertTrue(SkillProgression.unlock(player, "aya_ultimate")
							== SkillProgression.Result.UNLOCKED,
					"ultimate tier " + level + " must unlock");
			helper.assertTrue(state.skillLevel("aya_ultimate") == level,
					"ultimate must be level " + level + ", was " + state.skillLevel("aya_ultimate"));
		}
		int spent = cost * 3;
		helper.assertTrue(state.skillPoints == 10 - spent,
				"three ultimate tiers must spend " + spent + " points, left " + state.skillPoints);
		helper.assertTrue(state.paid.getOrDefault("aya_ultimate", -1) == spent,
				"paid ledger must accumulate all " + spent + " points, was "
						+ state.paid.get("aya_ultimate"));

		String label = RespecStation.label(player, RespecStation.TALENTS).getString();
		helper.assertTrue(label.contains("返还 " + spent) && label.contains("100"),
				"the respec label must show cumulative refund " + spent + " and 100 tech, was " + label);
		helper.assertTrue(RespecStation.apply(player, RespecStation.TALENTS),
				"the ultimate skill respec must succeed");
		helper.assertTrue(state.skills.isEmpty() && state.paid.isEmpty(),
				"the respec must clear the upgraded skill and its cumulative ledger");
		helper.assertTrue(state.skillPoints == 10,
				"the respec must refund all " + spent + " paid points, had " + state.skillPoints);
		helper.assertTrue(profile.tech == 0,
				"one skill entry must cost 100 tech, had " + profile.tech);

		helper.assertFalse(RespecStation.apply(player, RespecStation.TALENTS),
				"a repeated respec must be refused");
		helper.assertTrue(state.skillPoints == 10 && profile.tech == 0,
				"a repeated respec must not refund or charge again");
		helper.assertTrue(state.skills.isEmpty() && state.paid.isEmpty(),
				"a repeated respec must leave the skill state cleared");
		helper.succeed();
	}
}
