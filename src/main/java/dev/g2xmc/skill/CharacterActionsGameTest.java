package dev.g2xmc.skill;

import java.util.List;

import dev.g2xmc.character.Characters;
import dev.g2xmc.data.CharacterActions;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** WP6 regression: CharacterActions drives the real Characters/Skills/SkillExecutor paths. */
public final class CharacterActionsGameTest {

	private static void unlock(GameTestHelper helper, ServerPlayer player, String characterId, String skillId) {
		PlayerProfile profile = Profiles.get(player);
		profile.active = characterId;
		profile.current().skillPoints = 100;
		SkillProgression.Result result = SkillProgression.unlock(player, skillId);
		helper.assertTrue(result == SkillProgression.Result.UNLOCKED,
				"unlock " + skillId + " for " + characterId + " must succeed, got " + result);
	}

	private static void resetPlayer(ServerPlayer player) {
		Profiles.set(player, new PlayerProfile());
	}

	private static double movedDistanceSquared(ServerPlayer player, Vec3 origin) {
		double dx = player.getX() - origin.x;
		double dy = player.getY() - origin.y;
		double dz = player.getZ() - origin.z;
		return dx * dx + dy * dy + dz * dz;
	}

	@GameTest(maxTicks = 40)
	public void characterActionsDriveTheThreePlusTwoRuntimeLayout(GameTestHelper helper) {
		CharacterActions actions = CharacterActions.current();
		helper.assertTrue(actions.characters().size() == 6, "all six characters must be present");
		helper.assertTrue(actions.layout().slots().stream()
				.map(CharacterActions.LayoutSlot::key).toList()
				.equals(List.of("R", "V", "N")),
				"layout must stay R/V/N");
		helper.assertTrue(actions.actionsOf("aya").size() == 3, "aya must have three slots");
		for (String id : List.of("mmj", "nue", "res", "ten", "yuk")) {
			helper.assertTrue(actions.actionsOf(id).size() == 2, id + " must have two slots");
		}

		for (CharacterActions.CharacterEntry entry : actions.characters()) {
			List<String> expected = entry.actions().stream()
					.map(CharacterActions.Action::id).toList();
			Characters.Def character = Characters.of(entry.id());
			helper.assertTrue(character.skills().equals(expected),
					entry.id() + " runtime skills must match CharacterActions: " + character.skills());
			for (CharacterActions.Action action : entry.actions()) {
				Skills.Def skill = Skills.of(action.id());
				helper.assertTrue(skill != null, "Skills.of missing action " + action.id());
				helper.assertTrue(skill.id().equals(action.id()), "skill id drift for " + action.id());
				helper.assertTrue(skill.owner().equals(entry.id()), "skill owner drift for " + action.id());
				helper.assertTrue(skill.name().equals(action.name()), "skill name drift for " + action.id());
				helper.assertTrue(skill.cooldownTicks() == action.cooldownTicks(),
						"skill cooldown drift for " + action.id());
			}
		}

		helper.assertTrue(Characters.of("aya").skills().subList(0, 2)
				.equals(List.of("wind_dash", "wind_blade")), "aya R/V identities must stay unchanged");
		helper.assertTrue(Characters.of("mmj").skills()
				.equals(List.of("iron_wall", "shield_bash")), "mmj must keep its legacy pair");
		helper.assertTrue(Skills.of("wind_dash").cooldownTicks() == 160, "wind_dash cooldown drift");
		helper.assertTrue(Skills.of("wind_blade").cooldownTicks() == 120, "wind_blade cooldown drift");
		helper.assertTrue(Skills.of("iron_wall").cooldownTicks() == 400, "iron_wall cooldown drift");
		helper.assertTrue(Skills.of("shield_bash").cooldownTicks() == 200, "shield_bash cooldown drift");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void legacySkillsKeepTheirCooldownsEffectsAndUnlocks(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "aya", "wind_dash");
			dev.g2xmc.skill.SkillTargetingGameTest.faceOpenLane(helper, player);
			Vec3 origin = player.position();
			helper.assertTrue(SkillExecutor.cast(player, "wind_dash"), "wind_dash cast failed");
			helper.assertTrue(movedDistanceSquared(player, origin) > 1.0,
					"wind_dash must keep its dash effect");
			helper.assertTrue(SkillExecutor.remaining(player, "wind_dash") == 160,
					"wind_dash cooldown must stay 160");
			helper.assertFalse(SkillExecutor.cast(player, "wind_dash"),
					"second wind_dash inside cooldown must be rejected");

			unlock(helper, player, "aya", "wind_blade");
			helper.assertTrue(SkillExecutor.cast(player, "wind_blade"), "wind_blade cast failed");
			helper.assertTrue(SkillExecutor.remaining(player, "wind_blade") == 120,
					"wind_blade cooldown must stay 120");

			unlock(helper, player, "mmj", "iron_wall");
			helper.assertTrue(SkillExecutor.cast(player, "iron_wall"), "iron_wall cast failed");
			helper.assertTrue(player.getEffect(MobEffects.ABSORPTION) != null,
					"iron_wall must keep its absorption effect");
			helper.assertTrue(SkillExecutor.remaining(player, "iron_wall") == 400,
					"iron_wall cooldown must stay 400");

			unlock(helper, player, "mmj", "shield_bash");
			helper.assertTrue(SkillExecutor.cast(player, "shield_bash"), "shield_bash cast failed");
			helper.assertTrue(SkillExecutor.remaining(player, "shield_bash") == 200,
					"shield_bash cooldown must stay 200");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 160)
	public void everyCharacterActionCastsThroughTheRealExecutorWithItsOwnCooldown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Vec3 anchor = player.position();
			for (CharacterActions.CharacterEntry entry : CharacterActions.current().characters()) {
				for (CharacterActions.Action action : entry.actions()) {
					unlock(helper, player, entry.id(), action.id());
					helper.assertTrue(SkillExecutor.cast(player, action.id()),
							"cast failed for " + action.id());
					helper.assertTrue(SkillExecutor.remaining(player, action.id()) == action.cooldownTicks(),
							"cooldown for " + action.id() + " must match CharacterActions");
					helper.assertTrue(SkillExecutor.remainingCooldowns(player)
							.getOrDefault(action.id(), -1) == action.cooldownTicks(),
							"remainingCooldowns must report " + action.id());
					helper.assertFalse(SkillExecutor.cast(player, action.id()),
							"second cast must be rejected on cooldown for " + action.id());
					player.teleportTo(anchor.x, anchor.y, anchor.z);
				}
			}
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void characterActionEffectsUseTheExistingExecutors(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "nue", "mc_nue_step");
			Vec3 origin = player.position();
			helper.assertTrue(SkillExecutor.cast(player, "mc_nue_step"), "mc_nue_step cast failed");
			helper.assertTrue(movedDistanceSquared(player, origin) > 1.0,
					"mc_nue_step must reuse the wind_dash effect");
			player.teleportTo(origin.x, origin.y, origin.z);

			unlock(helper, player, "res", "mc_res_barrier");
			helper.assertTrue(SkillExecutor.cast(player, "mc_res_barrier"), "mc_res_barrier cast failed");
			helper.assertTrue(player.getEffect(MobEffects.ABSORPTION) != null,
					"mc_res_barrier must reuse the iron_wall effect");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void passiveAttributesFollowCharacterActionsAndKeepLegacyValues(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = Profiles.get(player);
			// Mock login already applied Aya. Compare each passive with unmodified base attributes.
			double baseSpeed = player.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
			double baseHealth = player.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
			double baseArmor = player.getAttribute(Attributes.ARMOR).getBaseValue();

			for (CharacterActions.CharacterEntry entry : CharacterActions.current().characters()) {
				profile.active = entry.id();
				Characters.applyPassive(player);
				double speedPercent = 0.0;
				double healthFlat = 0.0;
				double armorFlat = 0.0;
				for (CharacterActions.PassiveEffect effect : entry.passive().effects()) {
					switch (effect.channel()) {
						case "movement_speed_percent" -> speedPercent += effect.value();
						case "max_health_flat" -> healthFlat += effect.value();
						case "armor_flat" -> armorFlat += effect.value();
						default -> helper.assertTrue(false, "unknown passive channel " + effect.channel());
					}
				}
				double expectedSpeed = baseSpeed * (1.0 + speedPercent);
				double expectedHealth = baseHealth + healthFlat;
				double expectedArmor = baseArmor + armorFlat;
				double actualSpeed = player.getAttribute(Attributes.MOVEMENT_SPEED).getValue();
				double actualHealth = player.getAttribute(Attributes.MAX_HEALTH).getValue();
				double actualArmor = player.getAttribute(Attributes.ARMOR).getValue();
				helper.assertTrue(Math.abs(actualSpeed - expectedSpeed) < 1e-6,
						entry.id() + " movement speed drift: " + actualSpeed + " vs " + expectedSpeed);
				helper.assertTrue(Math.abs(actualHealth - expectedHealth) < 1e-6,
						entry.id() + " max health drift: " + actualHealth + " vs " + expectedHealth);
				helper.assertTrue(Math.abs(actualArmor - expectedArmor) < 1e-6,
						entry.id() + " armor drift: " + actualArmor + " vs " + expectedArmor);
			}

			profile.active = "aya";
			Characters.applyPassive(player);
			helper.assertTrue(Math.abs(player.getAttribute(Attributes.MOVEMENT_SPEED).getValue()
					- baseSpeed * 1.10) < 1e-6, "aya legacy swift_wind must stay +10% movement speed");
			profile.active = "mmj";
			Characters.applyPassive(player);
			helper.assertTrue(Math.abs(player.getAttribute(Attributes.MAX_HEALTH).getValue()
					- (baseHealth + 4.0)) < 1e-6, "mmj legacy stone_guard must stay +4 max health");
			helper.assertTrue(Math.abs(player.getAttribute(Attributes.ARMOR).getValue()
					- (baseArmor + 2.0)) < 1e-6, "mmj legacy stone_guard must stay +2 armor");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void specialFeastShortensTheAyaThirdSlotCooldown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = Profiles.get(player);
			profile.active = "aya";
			profile.current().skillPoints = 100;
			profile.current().talents.put(SkillExecutor.SPECIAL_FEAST_TALENT_ID, 1);
			helper.assertTrue(SkillProgression.unlock(player, "aya_hammer")
					== SkillProgression.Result.UNLOCKED, "aya_hammer unlock failed");
			helper.assertTrue(SkillExecutor.cast(player, "aya_hammer"), "aya_hammer cast failed");
			long before = SkillExecutor.remaining(player, "aya_hammer");
			int reduction = SkillExecutor.specialFeastCooldownReduction(
					Skills.of("aya_hammer").cooldownTicks());
			SkillExecutor.onSpecialFoodConsumed(player);
			helper.assertTrue(SkillExecutor.remaining(player, "aya_hammer") == before - reduction,
					"special_003 must shorten the third slot like the legacy slots");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}
}
