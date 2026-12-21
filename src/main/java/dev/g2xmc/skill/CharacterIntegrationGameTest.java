package dev.g2xmc.skill;

import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.data.CharacterActions;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.SkillDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.Vec3;

public final class CharacterIntegrationGameTest {
	private static final List<String> ADAPTATION_CHARACTERS = List.of("nue", "res", "ten", "yuk");

	private record ExpectedAction(String characterId, String actionId, String effect, int cooldownTicks) {
	}

	private static final List<ExpectedAction> ADAPTATION_ACTIONS = List.of(
			new ExpectedAction("nue", "mc_nue_step", "wind_dash", 180),
			new ExpectedAction("nue", "mc_nue_burst", "wind_blade", 200),
			new ExpectedAction("res", "mc_res_bolt", "wind_blade", 180),
			new ExpectedAction("res", "mc_res_barrier", "iron_wall", 480),
			new ExpectedAction("ten", "mc_ten_quickdraw", "wind_blade", 180),
			new ExpectedAction("ten", "mc_ten_keystone", "shield_bash", 300),
			new ExpectedAction("yuk", "mc_yuk_snowfall", "wind_blade", 180),
			new ExpectedAction("yuk", "mc_yuk_veil", "iron_wall", 480));


	private static void resetPlayer(ServerPlayer player) {
		Profiles.set(player, new PlayerProfile());
	}

	private static void unlock(GameTestHelper helper, ServerPlayer player, String characterId, String skillId) {
		PlayerProfile profile = Profiles.get(player);
		profile.active = characterId;
		profile.current().skillPoints = Math.max(profile.current().skillPoints, 1);
		SkillProgression.Result result = SkillProgression.unlock(player, skillId);
		helper.assertTrue(result == SkillProgression.Result.UNLOCKED,
				"unlock " + skillId + " for " + characterId + " must succeed, got " + result);
	}

	private static String otherCharacter(String id) {
		for (String candidate : ADAPTATION_CHARACTERS) {
			if (!candidate.equals(id)) {
				return candidate;
			}
		}
		throw new AssertionError("no other adaptation character for " + id);
	}

	private static double movedDistanceSquared(ServerPlayer player, Vec3 origin) {
		double dx = player.getX() - origin.x;
		double dy = player.getY() - origin.y;
		double dz = player.getZ() - origin.z;
		return dx * dx + dy * dy + dz * dz;
	}

	private static void assertStrike(GameTestHelper helper, ServerPlayer player, String actionId) {
		Zombie victim = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 5);
		player.setPos(victim.getX(), victim.getY(), victim.getZ() - 2.0);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);
		float before = victim.getHealth();
		helper.assertTrue(SkillExecutor.cast(player, actionId), actionId + " cast failed");
		helper.assertTrue(victim.getHealth() < before,
				actionId + " must damage a target in front, " + before + " -> " + victim.getHealth());
		victim.discard();
	}

	private static boolean entriesOwner(CharacterActions actions, ExpectedAction expected) {
		for (CharacterActions.CharacterEntry entry : actions.characters()) {
			if (entry.id().equals(expected.characterId())) {
				return entry.actions().stream().anyMatch(action -> action.id().equals(expected.actionId()));
			}
		}
		return false;
	}

	@GameTest(maxTicks = 60)
	public void threePlusTwoLayoutAndSkillTemplateResourcesStayNormal(GameTestHelper helper) {
		CharacterActions actions = CharacterActions.current();
		helper.assertTrue(actions.characters().size() == 6, "all six characters must be present");
		helper.assertTrue(actions.layout().slots().stream()
				.map(CharacterActions.LayoutSlot::key).toList().equals(List.of("R", "V", "N")),
				"layout must stay R/V/N");
		for (String id : ADAPTATION_CHARACTERS) {
			CharacterActions.CharacterEntry entry = actions.character(id);
			helper.assertTrue(entry != null, "missing adaptation character " + id);
			helper.assertTrue(entry.actions().size() == 2, id + " must keep exactly two slots");
			helper.assertTrue(entry.display().equals(id) && "id_fallback".equals(entry.displayOrigin()),
					id + " must keep its fallback display identity");
			helper.assertTrue(entry.passive().origin() == CharacterActions.Origin.MC_ADAPTATION
					&& entry.passive().configurable() && entry.passive().id().startsWith("mc_"),
					id + " passive must stay configurable mc_adaptation");
			helper.assertTrue(entry.unmappedAssets().isEmpty(), id + " has no decoded assets to leave unmapped");
			for (int slot = 0; slot < 2; slot++) {
				CharacterActions.Action action = entry.actions().get(slot);
				helper.assertTrue(action.slot() == slot, id + " slot index drifted at " + slot);
				helper.assertTrue(action.origin() == CharacterActions.Origin.MC_ADAPTATION
						&& action.configurable() && action.id().startsWith("mc_"),
						action.id() + " must stay configurable mc_adaptation");
				helper.assertTrue(action.sourceAssets().isEmpty(),
						action.id() + " must not claim a decoded asset");
				helper.assertTrue(GameplayData.skill(action.id()) == null,
						action.id() + " must not be inserted into the legacy skills.json table");
			}
		}

		List<String> allSkills = actions.characters().stream()
				.flatMap(entry -> entry.actions().stream())
				.map(CharacterActions.Action::id)
				.toList();
		helper.assertTrue(allSkills.size() == 13 && Set.copyOf(allSkills).size() == 13,
				"3 + 5 * 2 slots must produce 13 unique skills, got " + allSkills);
		helper.assertTrue(Skills.all().keySet().equals(Set.copyOf(allSkills)),
				"Skills.all must contain exactly the CharacterActions ids");

		for (CharacterActions.CharacterEntry entry : actions.characters()) {
			List<String> expected = entry.actions().stream()
					.map(CharacterActions.Action::id)
					.toList();
			int expectedSlots = entry.id().equals("aya") ? 3 : 2;
			helper.assertTrue(entry.actions().size() == expectedSlots,
					entry.id() + " must have " + expectedSlots + " slots");
			Characters.Def character = Characters.of(entry.id());
			helper.assertTrue(character.skills().equals(expected),
					entry.id() + " runtime skills must match CharacterActions: " + character.skills());
			helper.assertTrue(SkillLayout.ordered(character.skills()).equals(expected),
					entry.id() + " layout order must equal the declared order");
			helper.assertTrue(SkillLayout.keySlotCount(character.skills().size()) == expectedSlots,
					entry.id() + " bound key count must match the 3+2 layout");
			for (int slot = 0; slot < expectedSlots; slot++) {
				helper.assertTrue(SkillLayout.skillAt(character.skills(), slot).equals(expected.get(slot)),
						entry.id() + " slot " + slot + " drifted");
				helper.assertTrue(SkillLayout.hasBoundKey(slot),
						entry.id() + " slot " + slot + " must have a bound key");
			}
			helper.assertTrue(SkillLayout.skillAt(character.skills(), expectedSlots) == null,
					entry.id() + " must not invent another character slot");
			helper.assertFalse(SkillLayout.hasBoundKey(3), "no fourth key is bound");
			for (CharacterActions.Action action : entry.actions()) {
				Skills.Def skill = Skills.of(action.id());
				helper.assertTrue(skill != null, "Skills.of missing action " + action.id());
				helper.assertTrue(skill.id().equals(action.id()), "skill id drift for " + action.id());
				helper.assertTrue(skill.owner().equals(entry.id()), "skill owner drift for " + action.id());
				helper.assertTrue(skill.name().equals(action.name()), "skill name drift for " + action.id());
				helper.assertTrue(skill.cooldownTicks() == action.cooldownTicks(),
						"skill cooldown drift for " + action.id());

				SkillDefinition definition = Skills.definition(action.id());
				SkillDefinition template = GameplayData.skill(action.effect());
				helper.assertTrue(definition != null && template != null,
						"skill definition or effect template missing for " + action.id());
				helper.assertTrue(definition.id().equals(action.id()), "definition id drift for " + action.id());
				helper.assertTrue(definition.name().equals(action.name()), "definition name drift for " + action.id());
				helper.assertTrue(definition.owner().equals(entry.id()), "definition owner drift for " + action.id());
				helper.assertTrue(definition.cooldownTicks() == action.cooldownTicks(),
						"definition cooldown drift for " + action.id());
				helper.assertTrue(definition.cost() == template.cost(), "cost drift for " + action.id());
				helper.assertTrue(definition.power() == template.power(), "power drift for " + action.id());
				helper.assertTrue(definition.maxLevel() == template.maxLevel(),
						"max level drift for " + action.id());
				helper.assertTrue(definition.gainPerLevel() == template.gainPerLevel(),
						"gain per level drift for " + action.id());
				helper.assertTrue(definition.unlockLevel() == template.unlockLevel(),
						"unlock level drift for " + action.id());
				helper.assertTrue(definition.skillPointCost() == template.skillPointCost(),
						"skill point cost drift for " + action.id());
				helper.assertTrue(definition.sourceAsset().equals(
						action.sourceAssets().isEmpty() ? "" : action.sourceAssets().getFirst()),
						"source asset drift for " + action.id());
			}
		}

		for (ExpectedAction expected : ADAPTATION_ACTIONS) {
			CharacterActions.Action action = actions.action(expected.actionId());
			helper.assertTrue(action != null, "missing adaptation action " + expected.actionId());
			helper.assertTrue(entriesOwner(actions, expected), "owner drift for " + expected.actionId());
			helper.assertTrue(action.effect().equals(expected.effect()),
					"effect drift for " + expected.actionId());
			helper.assertTrue(action.cooldownTicks() == expected.cooldownTicks(),
					"cooldown drift for " + expected.actionId());
			helper.assertTrue(Skills.of(expected.actionId()).cooldownTicks() == expected.cooldownTicks(),
					"runtime cooldown drift for " + expected.actionId());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void adaptationCharactersSpendPointsOnlyForTheirOwnUnlocks(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			for (String id : ADAPTATION_CHARACTERS) {
				resetPlayer(player);
				PlayerProfile profile = Profiles.get(player);
				profile.active = id;
				CharacterActions.Action first = CharacterActions.current().actionsOf(id).get(0);
				CharacterActions.Action second = CharacterActions.current().actionsOf(id).get(1);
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
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 160)
	public void adaptationCharactersKeepExactCooldownsAndCombatResources(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			for (String id : ADAPTATION_CHARACTERS) {
				resetPlayer(player);
				PlayerProfile profile = Profiles.get(player);
				profile.active = id;
				profile.current().skillPoints = 10;
				List<CharacterActions.Action> actions = CharacterActions.current().actionsOf(id);
				for (CharacterActions.Action action : actions) {
					helper.assertTrue(SkillProgression.unlock(player, action.id())
							== SkillProgression.Result.UNLOCKED, action.id() + " unlock failed");
				}
				double staminaBefore = CombatResources.stamina(player);
				double shieldBefore = CombatResources.shield(player);
				double painBefore = CombatResources.pain(player);
				Vec3 anchor = player.position();

				for (CharacterActions.Action action : actions) {
					helper.assertTrue(SkillExecutor.remaining(player, action.id()) == 0,
							action.id() + " must start ready");
					helper.assertTrue(SkillExecutor.cast(player, action.id()), action.id() + " cast failed");
					helper.assertTrue(SkillExecutor.remaining(player, action.id()) == action.cooldownTicks(),
							action.id() + " cooldown must be " + action.cooldownTicks()
									+ ", was " + SkillExecutor.remaining(player, action.id()));
					helper.assertTrue(SkillExecutor.remainingCooldowns(player)
							.getOrDefault(action.id(), -1) == action.cooldownTicks(),
							"remainingCooldowns must report " + action.id());
					helper.assertFalse(SkillExecutor.cast(player, action.id()),
							"a second " + action.id() + " inside cooldown must be refused");
					helper.assertTrue(Math.abs(CombatResources.stamina(player) - staminaBefore) < 1e-9,
							action.id() + " must not consume stamina");
					helper.assertTrue(Math.abs(CombatResources.shield(player) - shieldBefore) < 1e-9,
							action.id() + " must not consume shield");
					helper.assertTrue(Math.abs(CombatResources.pain(player) - painBefore) < 1e-9,
							action.id() + " must not add pain");
					player.teleportTo(anchor.x, anchor.y, anchor.z);
				}

				Map<String, Integer> pending = SkillExecutor.remainingCooldowns(player);
				helper.assertTrue(pending.size() == 2,
						id + " must report both live cooldowns, got " + pending);
				for (CharacterActions.Action action : actions) {
					helper.assertTrue(pending.getOrDefault(action.id(), -1) == action.cooldownTicks(),
							id + " must keep both slot cooldowns live");
				}

				// Aya has not cast in this test. Earlier iterations did use the
				// other adaptation characters, whose own live timers must survive.
				profile.active = "aya";
				helper.assertTrue(SkillExecutor.remainingCooldowns(player).isEmpty(),
						"another character must not see " + id + " cooldowns");
				profile.active = id;
				helper.assertTrue(SkillExecutor.remainingCooldowns(player).equals(pending),
						"switching back must restore only the current character's timers");
			}
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 240)
	public void adaptationCharactersReuseExistingEffectExecutors(GameTestHelper helper) {
		for (ExpectedAction expected : ADAPTATION_ACTIONS) {
			ServerPlayer player = helper.makeMockServerPlayerInLevel();
			unlock(helper, player, expected.characterId(), expected.actionId());
			switch (expected.effect()) {
				case "wind_dash" -> {
					Vec3 origin = player.position();
					helper.assertTrue(SkillExecutor.cast(player, expected.actionId()),
							expected.actionId() + " cast failed");
					helper.assertTrue(movedDistanceSquared(player, origin) > 1.0,
							expected.actionId() + " must reuse the wind_dash movement effect");
				}
				case "wind_blade" -> assertStrike(helper, player, expected.actionId());
				case "shield_bash" -> assertStrike(helper, player, expected.actionId());
				case "iron_wall" -> {
					helper.assertTrue(SkillExecutor.cast(player, expected.actionId()),
							expected.actionId() + " cast failed");
					helper.assertTrue(player.getEffect(MobEffects.ABSORPTION) != null,
							expected.actionId() + " must reuse the iron_wall absorption effect");
					helper.assertTrue(player.getEffect(MobEffects.RESISTANCE) != null,
							expected.actionId() + " must reuse the iron_wall resistance effect");
				}
				default -> helper.assertTrue(false, "unexpected effect " + expected.effect());
			}
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 160)
	public void adaptationCharacterPaidUnlockLedgerIsRefundedOnCharacterSwitch(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			for (String id : ADAPTATION_CHARACTERS) {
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
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void ayaThirdSlotKeepsPaidUnlockCooldownAndShieldBash(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = Profiles.get(player);
			profile.active = "aya";
			profile.current().skillPoints = 5;
			for (String skillId : List.of("wind_dash", "wind_blade", "aya_hammer")) {
				helper.assertTrue(SkillProgression.unlock(player, skillId)
						== SkillProgression.Result.UNLOCKED, skillId + " unlock failed");
			}
			CharacterState aya = profile.of("aya");
			helper.assertTrue(aya.skillPoints == 2, "three slots must spend three points");
			helper.assertTrue(Integer.valueOf(1).equals(aya.paid.get("aya_hammer")),
					"aya_hammer must record its paid price");
			helper.assertTrue(Characters.of("aya").skills()
					.equals(List.of("wind_dash", "wind_blade", "aya_hammer")),
					"aya must keep its three-slot skill list");

			Zombie victim = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 5);
			player.setPos(victim.getX(), victim.getY(), victim.getZ() - 2.0);
			player.setYRot(0.0f);
			player.setYHeadRot(0.0f);
			player.setXRot(0.0f);
			float before = victim.getHealth();
			helper.assertTrue(SkillExecutor.cast(player, "aya_hammer"), "aya_hammer cast failed");
			helper.assertTrue(victim.getHealth() < before,
					"aya_hammer must reuse the shield_bash damage effect");
			helper.assertTrue(SkillExecutor.remaining(player, "aya_hammer") == 240,
					"aya_hammer cooldown must stay 240");
			helper.assertFalse(SkillExecutor.cast(player, "aya_hammer"),
					"a second aya_hammer inside cooldown must be refused");
			victim.discard();

			helper.assertTrue(CharacterSwitch.switchTo(player, "nue", true)
					== CharacterSwitch.Result.SWITCHED, "switching away from aya failed");
			helper.assertTrue(CharacterSwitch.switchTo(player, "aya", true)
					== CharacterSwitch.Result.SWITCHED, "switching back to aya failed");
			aya = profile.of("aya");
			helper.assertTrue(aya.skillPoints == 5,
					"aya must refund the three paid slot points, got " + aya.skillPoints);
			helper.assertTrue(aya.skills.isEmpty() && aya.paid.isEmpty(),
					"aya's refund must clear all three slot levels and ledger entries");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}
}
