package dev.g2xmc.skill;

import java.util.List;
import java.util.Map;

import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.data.CharacterActions;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

public final class CharacterIntegrationGameTest {
	private static final List<String> ROSTER = List.of("mmj", "nue", "res", "ten", "yuk");

	private static void resetPlayer(ServerPlayer player) {
		KitRuntime.clear(player);
		Profiles.set(player, new PlayerProfile());
	}

	private static String otherCharacter(String id) {
		for (String candidate : ROSTER) {
			if (!candidate.equals(id)) {
				return candidate;
			}
		}
		throw new AssertionError("no other adaptation character for " + id);
	}

	@GameTest(maxTicks = 120)
	public void charactersSpendPointsOnlyForTheirOwnUnlocks(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			for (String id : ROSTER) {
				resetPlayer(player);
				PlayerProfile profile = Profiles.get(player);
				profile.active = id;
				CharacterActions.Action first = CharacterActions.current().actionsOf(id).get(0);
				CharacterActions.Action second = CharacterActions.current().actionsOf(id).get(1);
				dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
				int starterPoints = profile.current().skillPoints;
				helper.assertTrue(starterPoints == 2, id + " starter skill points must stay 2, was " + starterPoints);

				helper.assertFalse(SkillExecutor.cast(player, first.id()),
						first.id() + " must be locked before purchase");
				helper.assertTrue(SkillExecutor.remaining(player, first.id()) == 0,
						"a locked cast must not start a cooldown");

				String other = otherCharacter(id);
				CharacterActions.Action otherFirst = CharacterActions.current().actionsOf(other).get(0);
				profile.active = other;
				int otherPoints = profile.current().skillPoints;
				helper.assertTrue(SkillProgression.unlock(player, first.id()) == SkillProgression.Result.NOT_OWNER,
						first.id() + " must not unlock while " + other + " is active");
				helper.assertTrue(profile.current().skillPoints == otherPoints,
						"a rejected owner unlock must not spend points");
				helper.assertFalse(SkillProgression.isUnlocked(player, first.id()),
						"a rejected owner unlock must not unlock the skill");
				helper.assertFalse(SkillExecutor.cast(player, first.id()),
						"a non-owner must not cast " + first.id());
				helper.assertTrue(SkillExecutor.remaining(player, first.id()) == 0,
						"a rejected non-owner cast must not start a cooldown");

				profile.active = id;
				CharacterState state = profile.current();
				helper.assertTrue(SkillProgression.unlock(player, first.id()) == SkillProgression.Result.UNLOCKED,
						"first " + id + " unlock must succeed");
				helper.assertTrue(state.skillPoints == starterPoints - 1,
						first.id() + " unlock must spend exactly one point, left " + state.skillPoints);
				helper.assertTrue(state.skillLevel(first.id()) == 1, first.id() + " must be level 1 after unlock");
				helper.assertTrue(Integer.valueOf(1).equals(state.paid.get(first.id())),
						first.id() + " must record the paid price 1, was " + state.paid.get(first.id()));
				helper.assertTrue(SkillProgression.isUnlocked(player, first.id()),
						first.id() + " must read unlocked after purchase");

				helper.assertTrue(SkillProgression.unlock(player, first.id())
						== SkillProgression.Result.ALREADY_UNLOCKED, "duplicate unlock must be refused");
				helper.assertTrue(state.skillPoints == starterPoints - 1,
						"duplicate unlock must not spend another point");
				helper.assertTrue(Integer.valueOf(1).equals(state.paid.get(first.id())),
						"duplicate unlock must not overwrite the paid ledger");

				helper.assertTrue(SkillProgression.unlock(player, second.id()) == SkillProgression.Result.UNLOCKED,
						"second " + id + " unlock must succeed");
				helper.assertTrue(state.skillPoints == starterPoints - 2,
						second.id() + " unlock must spend one point, left " + state.skillPoints);
				helper.assertTrue(Integer.valueOf(1).equals(state.paid.get(second.id())),
						second.id() + " must record the paid price 1");
				helper.assertTrue(CharacterSwitch.spentSkillPoints(
						Map.copyOf(state.skills), Map.copyOf(state.paid)) == 2,
						id + " paid ledger must report two spent points");

				resetPlayer(player);
				profile = Profiles.get(player);
				profile.active = id;
				state = profile.current();
				state.skillPoints = 0;
				helper.assertTrue(SkillProgression.unlock(player, first.id()) == SkillProgression.Result.NO_POINTS,
						"unlock without points must be refused");
				helper.assertTrue(state.skillPoints == 0 && state.skillLevel(first.id()) == 0
						&& !state.paid.containsKey(first.id()),
						"an unaffordable unlock must not change points, levels or ledger");
				helper.assertFalse(SkillProgression.isUnlocked(player, first.id()),
						"an unaffordable unlock must not unlock the skill");
				helper.assertFalse(SkillExecutor.cast(player, first.id()),
						"an unaffordable skill must stay uncastable");
				helper.assertTrue(SkillProgression.unlock(player, otherFirst.id())
						== SkillProgression.Result.NOT_OWNER,
						"ownership must be checked before points for " + otherFirst.id());
				helper.assertTrue(state.skillPoints == 0,
						"a non-owner unlock must not mint points");
			}
		} finally {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 160)
	public void characterPaidUnlockLedgerIsRefundedOnCharacterSwitch(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			for (String id : ROSTER) {
				resetPlayer(player);
				PlayerProfile profile = Profiles.get(player);
				profile.active = id;
				profile.current().skillPoints = 3;
				CharacterActions.Action first = CharacterActions.current().actionsOf(id).get(0);
				CharacterActions.Action second = CharacterActions.current().actionsOf(id).get(1);
				helper.assertTrue(SkillProgression.unlock(player, first.id())
						== SkillProgression.Result.UNLOCKED, first.id() + " unlock failed");
				helper.assertTrue(SkillProgression.unlock(player, second.id())
						== SkillProgression.Result.UNLOCKED, second.id() + " unlock failed");

				CharacterState state = profile.of(id);
				helper.assertTrue(state.skillPoints == 1, id + " must have spent two of three points");
				helper.assertTrue(Integer.valueOf(1).equals(state.paid.get(first.id()))
						&& Integer.valueOf(1).equals(state.paid.get(second.id())),
						id + " must record both paid entries");
				helper.assertTrue(CharacterSwitch.spentSkillPoints(
						Map.copyOf(state.skills), Map.copyOf(state.paid)) == 2,
						id + " spent ledger must be two points");

				helper.assertTrue(CharacterSwitch.switchTo(player, "aya", true)
						== CharacterSwitch.Result.SWITCHED, "switching away from " + id + " failed");
				helper.assertTrue(state.skillPoints == 1 && state.skillLevel(first.id()) == 1
						&& state.skillLevel(second.id()) == 1
						&& Integer.valueOf(1).equals(state.paid.get(first.id()))
						&& Integer.valueOf(1).equals(state.paid.get(second.id())),
						"switching away must leave " + id + "'s paid unlocks untouched");

				helper.assertTrue(CharacterSwitch.switchTo(player, id, true)
						== CharacterSwitch.Result.SWITCHED, "switching back to " + id + " failed");
				helper.assertTrue(state.skillPoints == 3,
						"switching back must refund the recorded two points, got " + state.skillPoints);
				helper.assertTrue(state.skills.isEmpty() && state.paid.isEmpty(),
						"the refund must clear " + id + "'s levels and paid ledger together");
				helper.assertFalse(SkillProgression.isUnlocked(player, first.id()),
						"the refunded skill must be locked again");

				helper.assertTrue(SkillProgression.unlock(player, first.id())
						== SkillProgression.Result.UNLOCKED, "re-unlock after refund failed");
				helper.assertTrue(state.skillPoints == 2 && Integer.valueOf(1).equals(state.paid.get(first.id())),
						"re-unlocking after a refund must charge one point again");
			}
		} finally {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void switchDropsEffectsButDoesNotRefreshPaidCooldown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			var profile = Profiles.get(player);
			profile.active = "nue";
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			helper.assertTrue(SkillProgression.unlock(player, "nue_active") == SkillProgression.Result.UNLOCKED,
					"failed to purchase stealth");
			helper.assertTrue(SkillExecutor.cast(player, "nue_active") && NueKit.hidden(player), "must enter stealth");
			long left = SkillExecutor.remaining(player, "nue_active");
			helper.assertTrue(left == 1000, "expected full stealth cooldown");
			helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", true) == CharacterSwitch.Result.SWITCHED,
					"switch away");
			helper.assertTrue(SkillExecutor.remainingCooldowns(player).isEmpty(), "wrong cooldown owner");
			helper.assertTrue(CharacterSwitch.switchTo(player, "nue", true) == CharacterSwitch.Result.SWITCHED,
					"switch back");
			helper.assertFalse(NueKit.hidden(player), "stealth must not resume after a switch");
			helper.assertTrue(SkillProgression.unlock(player, "nue_active") == SkillProgression.Result.UNLOCKED,
					"refunded action must be buyable again");
			helper.assertTrue(SkillExecutor.remaining(player, "nue_active") == left, "switch refreshed cooldown");
			helper.assertFalse(SkillExecutor.cast(player, "nue_active"), "repurchase cannot bypass cooldown");
		} finally {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			resetPlayer(player);
		}
		helper.succeed();
	}
}
