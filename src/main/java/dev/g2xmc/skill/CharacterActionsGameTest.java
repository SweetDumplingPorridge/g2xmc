package dev.g2xmc.skill;

import java.util.List;

import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.data.CharacterActions;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class CharacterActionsGameTest {
	private static final List<String> CHARACTER_IDS = List.of("aya", "mmj", "nue", "res", "ten", "yuk");

	private static void assertCooldown(GameTestHelper helper, String id, int ticks) {
		helper.assertTrue(Skills.of(id).cooldownTicks() == ticks, id + " base cooldown");
	}

	@GameTest(maxTicks = 60)
	public void characterActionsExposeOneActiveAndOneUltimateForEveryCharacter(GameTestHelper helper) {
		CharacterActions actions = CharacterActions.current();
		helper.assertTrue(actions.characters().size() == 6, "all six characters must be present");
		helper.assertTrue(actions.layout().slots().size() == 2,
				"layout must expose the active and ultimate slots");

		for (String id : CHARACTER_IDS) {
			CharacterActions.CharacterEntry entry = actions.character(id);
			List<CharacterActions.Action> characterActions = actions.actionsOf(id);
			List<String> expected = List.of(id + "_active", id + "_ultimate");
			helper.assertTrue(entry != null && characterActions.size() == 2,
					id + " must have exactly an active and an ultimate action");
			helper.assertTrue(characterActions.stream()
					.map(CharacterActions.Action::id).toList().equals(expected),
					id + " action ids must be " + expected);
			helper.assertTrue(Characters.of(id).skills().equals(expected),
					id + " runtime skills must match character actions: " + Characters.of(id).skills());
			for (int slot = 0; slot < 2; slot++) {
				CharacterActions.Action action = characterActions.get(slot);
				helper.assertTrue(action.slot() == slot,
						action.id() + " must stay in slot " + slot);
				helper.assertTrue(action.effect().equals(action.id()),
						action.id() + " effect must share the skill id");
				Skills.Def skill = Skills.of(action.id());
				helper.assertTrue(skill != null, "Skills.of missing action " + action.id());
				helper.assertTrue(skill.id().equals(action.id()),
						"skill id drift for " + action.id());
				helper.assertTrue(skill.owner().equals(id),
						"skill owner drift for " + action.id());
				helper.assertTrue(skill.name().equals(action.name()),
						"skill name drift for " + action.id());
				helper.assertTrue(skill.cooldownTicks() == action.cooldownTicks(),
						"skill cooldown drift for " + action.id());
			}
		}

		assertCooldown(helper, "aya_active", 1200);
		assertCooldown(helper, "aya_ultimate", 18000);
		assertCooldown(helper, "mmj_active", 3000);
		assertCooldown(helper, "mmj_ultimate", 18000);
		assertCooldown(helper, "nue_active", 1000);
		assertCooldown(helper, "nue_ultimate", 18000);
		assertCooldown(helper, "res_active", 1200);
		assertCooldown(helper, "res_ultimate", 1200);
		assertCooldown(helper, "ten_active", 1500);
		assertCooldown(helper, "ten_ultimate", 18000);
		assertCooldown(helper, "yuk_ultimate", 30000);
		helper.assertTrue(Skills.of("yuk_active").cooldownTicks() == 0,
				"yuk_active is the no-cooldown channel and must not carry a real cooldown");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void castRequiresCombatModeUnlockAndOwnership(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			var profile = Profiles.get(player);
			profile.active = "nue";
			helper.assertTrue(SkillProgression.unlock(player, "nue_active") == SkillProgression.Result.UNLOCKED,
					"unlock control");
			helper.assertFalse(SkillExecutor.cast(player, "nue_active"), "outside combat");
			WeaponSlots.setCombat(player, true);
			helper.assertFalse(SkillExecutor.cast(player, "nue_ultimate"), "locked ultimate");
			helper.assertFalse(SkillExecutor.cast(player, "aya_active"), "wrong owner");
			helper.assertTrue(SkillExecutor.remainingCooldowns(player).isEmpty(), "refusal started cooldown");
			helper.assertTrue(SkillExecutor.cast(player, "nue_active") && NueKit.hidden(player), "stealth control");
			helper.assertTrue(SkillProgression.unlock(player, "nue_ultimate") == SkillProgression.Result.UNLOCKED,
					"unlock ultimate");
			helper.assertTrue(SkillExecutor.cast(player, "nue_ultimate") && NueKit.abyssActive(player), "abyss control");
		} finally {
			KitRuntime.clear(player);
			WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void everyCharacterActionCastsThroughTheRealExecutorWithItsOwnCooldown(GameTestHelper helper) {
		for (String owner : CHARACTER_IDS) {
			for (var action : CharacterActions.current().actionsOf(owner)) {
				ServerPlayer player = helper.makeMockServerPlayerInLevel();
				String id = action.id();
				try {
					Profiles.get(player).active = owner;
					SkillTargetingGameTest.faceOpenLane(helper, player);
					WeaponSlots.setCombat(player, true);
					CombatResources.refillFresh(player);
					helper.assertTrue(SkillProgression.unlock(player, id) == SkillProgression.Result.UNLOCKED, id);
					double before = CombatResources.stamina(player);
					double pain = CombatResources.pain(player);
					double shield = CombatResources.shield(player);
					helper.assertTrue(SkillExecutor.cast(player, id), id + " cast");
					helper.assertFalse(KitRuntime.scene(player).equals(dev.g2xmc.net.MotionCuePayload.CAST_END),
							id + " accepted cast must show a skill view");
					double cost = switch (id) {
						case "aya_active" -> 30;
						case "res_active" -> 20;
						case "yuk_active" -> 5;
						default -> 0;
					};
					helper.assertTrue(Math.abs(before - CombatResources.stamina(player) - cost) < 1e-5,
							id + " stamina cost");
					helper.assertTrue(CombatResources.pain(player) == pain && CombatResources.shield(player) == shield,
							id + " unexpectedly changed pain or shield");
					int ticks = action.cooldownTicks();
					helper.assertTrue(SkillExecutor.remaining(player, id) == ticks, id + " timer");
					var snapshot = SkillExecutor.remainingCooldowns(player);
					helper.assertTrue(snapshot.equals(ticks == 0 ? java.util.Map.of() : java.util.Map.of(id, ticks)),
							id + " wrong cooldown snapshot " + snapshot);
					boolean toggle = id.equals("mmj_active");
					helper.assertTrue(SkillExecutor.cast(player, id) == toggle, id + " second press");
					helper.assertTrue(KitRuntime.scene(player).equals(dev.g2xmc.net.MotionCuePayload.CAST_END) == id.equals("mmj_active"),
							id + " only guard release ends the view immediately, laser must show recovery");
					helper.assertTrue(SkillExecutor.remaining(player, id) == ticks, id + " second press changed timer");
					if (id.equals("mmj_active")) {
						helper.assertFalse(MmjKit.guarding(player) || SkillExecutor.cast(player, id), "guard bypassed timer");
					}
					if (id.equals("yuk_active")) {
						helper.assertTrue(YukKit.laser(player), "repeat cancelled the charge");
						SkillExecutor.releaseBeam(player);
						helper.assertFalse(YukKit.laser(player), "laser did not turn off");
						helper.assertTrue(KitRuntime.scene(player).equals(dev.g2xmc.net.MotionCuePayload.RECOVER),
								"release must start recovery");
					}
				} finally {
					KitRuntime.clear(player);
					WeaponSlots.setCombat(player, false);
					player.discard();
				}
			}
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void eachUltimatePurchasesThreeDistinctTiers(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		for (String owner : CHARACTER_IDS) {
			var profile = Profiles.get(player);
			profile.active = owner;
			profile.current().skillPoints = 4;
			String id = owner + "_ultimate";
			helper.assertTrue(KitTools.rank(player) == 0, id + " must start locked");
			for (int rank = 1; rank <= 3; rank++) {
				helper.assertTrue(SkillProgression.unlock(player, id) == SkillProgression.Result.UNLOCKED, id);
				helper.assertTrue(KitTools.rank(player) == rank && profile.current().paid.get(id) == rank,
						id + " wrong rank or paid amount");
			}
			helper.assertTrue(SkillProgression.unlock(player, id) == SkillProgression.Result.MAX_LEVEL
					&& profile.current().skillPoints == 1, id + " charged for a fourth rank");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void passiveAttributesAreIdempotentAndRemovedOnSwitch(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		for (String id : CHARACTER_IDS) {
			Profiles.get(player).active = id;
			Characters.applyPassive(player);
			Characters.applyPassive(player);
			double speed = id.equals("aya") ? 0.1025 : 0.1;
			helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1e-6,
					id + " movement modifier");
			helper.assertTrue(player.getAttributeValue(Attributes.MAX_HEALTH) == 20
					&& player.getAttributeValue(Attributes.ARMOR) == 0, id + " unexpected passive attributes");
		}
		helper.succeed();
	}
}
