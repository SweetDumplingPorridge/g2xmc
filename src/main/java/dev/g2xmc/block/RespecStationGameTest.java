package dev.g2xmc.block;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.talent.TalentRules;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** WP5: respec charges once, refunds the recorded points, and preserves auto nodes. */
public final class RespecStationGameTest {
	@GameTest(maxTicks = 60)
	public void statsRespecChargesOnceAndRefusesWithoutTech(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		state.stats.clear();
		state.stats.put("vit", 2);
		state.stats.put("pow", 1);
		state.statePoints = 2;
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
		helper.assertTrue(state.statePoints == 2 && profile.tech == 599,
				"a refused stat respec must not move points or tech");

		profile.tech = 700;
		helper.assertTrue(RespecStation.apply(player, RespecStation.STATS),
				"the stat respec must succeed with enough tech");
		helper.assertTrue(state.stats.isEmpty(), "allocated stats must be cleared");
		helper.assertTrue(state.statePoints == 5, "all 3 allocated points must be refunded, had "
				+ state.statePoints);
		helper.assertTrue(profile.tech == 100, "exactly 600 tech must be charged, had " + profile.tech);

		helper.assertFalse(RespecStation.apply(player, RespecStation.STATS),
				"a second stat respec must be refused");
		helper.assertTrue(state.statePoints == 5 && profile.tech == 100,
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
		state.skills.put("wind_dash", 1);
		state.paid.put("wind_dash", 2);
		state.talents.put(manual.id(), 2);
		state.talents.put(auto.id(), 1);
		state.talents.put("unknown_future_talent", 2);
		profile.tech = 500;

		int refund = 2 + 2 * Math.max(0, manual.costPerLevel());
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
}
