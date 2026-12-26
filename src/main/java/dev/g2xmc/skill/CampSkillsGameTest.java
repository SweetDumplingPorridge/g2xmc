package dev.g2xmc.skill;

import java.util.UUID;

import dev.g2xmc.block.RespecStation;
import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.character.Characters;

import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.talent.TalentRules;
import dev.g2xmc.world.camp.CampMenu;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityBindings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class CampSkillsGameTest {
	private static void resetPlayer(ServerPlayer player) {
		player.closeContainer();
		KitRuntime.clear(player);
		WeaponSlots.setCombat(player, false);
		Profiles.set(player, new PlayerProfile());
	}

	private static void clearUnlocks(PlayerProfile profile, int points) {
		for (String id : Characters.ids()) {
			CharacterState state = profile.of(id);
			state.skills.clear();
			state.paid.clear();
			state.skillPoints = points;
		}
	}

	private static void assertCampUnlocked(GameTestHelper helper, PlayerProfile profile, String context) {
		for (String characterId : Characters.ids()) {
			CharacterState state = profile.of(characterId);
			for (String skillId : Characters.of(characterId).skills()) {
				int expected = skillId.endsWith("_ultimate")
						? (state.level >= 90 ? 3 : state.level >= 60 ? 2 : state.level >= 30 ? 1 : 0) : 1;
				helper.assertTrue(state.skills.containsKey(skillId) == (expected > 0),
						context + ": locked skills must not have entries in the skill or payment ledger");
				helper.assertTrue(state.skillLevel(skillId) == expected,
						context + ": " + skillId + " must be level " + expected
								+ ", was " + state.skillLevel(skillId));
			}
			helper.assertTrue(state.paid.keySet().equals(state.skills.keySet())
					&& state.paid.values().stream().allMatch(cost -> cost == 0),
					context + ": auto-unlocked " + characterId + " skills must not create a paid ledger");
		}
	}

	@GameTest(maxTicks = 80)
	public void firstValidCampOpenUnlocksEveryCharacterWithoutTouchingSkillPoints(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		BlockPos relative = new BlockPos(2, 1, 2);
		BlockPos absolute = helper.absolutePos(relative);
		helper.setBlock(relative, G2Blocks.CAMP_TERMINAL);
		player.setPos(absolute.getX() + 0.5, absolute.getY() + 1, absolute.getZ() + 0.5);
		CampSavedData original = CampPurchases.data(server);
		try {
			server.getDataStorage().set(CampSavedData.TYPE, new CampSavedData());
			PlayerProfile profile = Profiles.get(player);
			profile.active = "aya";
			clearUnlocks(profile, 5);
			helper.assertFalse(profile.campVisited, "a fresh profile must not have visited a camp");

			UUID campId = FacilityBindings.activate(level, absolute);
			helper.assertTrue(campId != null, "fixture: the terminal must activate");
			helper.assertFalse(profile.campVisited, "mere activation must not count as opening the camp");
			player.setPos(absolute.getX() + 24.5, absolute.getY() + 1, absolute.getZ() + 0.5);
			helper.assertFalse(CampMenu.openFor(player, absolute, campId),
					"an active camp must reject an out-of-range open");
			helper.assertFalse(profile.campVisited, "a failed open must not count as visiting the camp");

			player.setPos(absolute.getX() + 0.5, absolute.getY() + 1, absolute.getZ() + 0.5);
			helper.useBlock(relative, player);
			helper.assertTrue(profile.campVisited, "the first valid open must set campVisited");
			helper.assertTrue(player.containerMenu instanceof CampMenu,
					"the first valid open must still open the real camp menu");
			assertCampUnlocked(helper, profile, "first camp open");
			for (String id : Characters.ids()) {
				helper.assertTrue(profile.of(id).skillPoints == 5,
						id + " skill points must not be added by the camp unlock");
			}

			SkillProgression.grantCampVisit(player);
			helper.assertTrue(profile.campVisited, "a repeated visit must stay visited");
			assertCampUnlocked(helper, profile, "repeated camp visit");
			for (String id : Characters.ids()) {
				helper.assertTrue(profile.of(id).skillPoints == 5,
						id + " repeated visit must not add skill points");
			}
		} finally {
			player.closeContainer();
			server.getDataStorage().set(CampSavedData.TYPE, original);
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void refreshDoesNothingBeforeTheFirstCampVisit(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = Profiles.get(player);
			profile.active = "aya";
			clearUnlocks(profile, 5);
			helper.assertFalse(profile.campVisited, "precondition: the profile has not visited a camp");
			SkillProgression.syncCampSkills(Profiles.get(player));
			helper.assertFalse(profile.campVisited, "refresh must not count as a camp visit");
			for (String id : Characters.ids()) {
				CharacterState state = profile.of(id);
				helper.assertTrue(state.skills.isEmpty() && state.paid.isEmpty() && state.skillPoints == 5,
						id + " skills must stay locked and points unchanged before a camp visit");
			}
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void refreshRestoresAllCharactersWithoutAddingSkillPoints(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = Profiles.get(player);
			profile.active = "aya";
			profile.campVisited = true;
			clearUnlocks(profile, 3);
			profile.of("aya").paid.put("aya_active", 2);
			profile.of("aya").level = 90;
			profile.of("mmj").level = 60;
			profile.of("res").level = 29;
			profile.of("ten").level = 59;
			profile.of("yuk").level = 30;
			profile.of("nue").level = 89;
			profile.of("mmj").skills.put("mmj_active", 0);
			SkillProgression.syncCampSkills(Profiles.get(player));
			assertCampUnlocked(helper, profile, "refresh");
			for (String id : Characters.ids()) {
				helper.assertTrue(profile.of(id).skillPoints == 3,
						id + " refresh must not add skill points");
			}
			SkillProgression.syncCampSkills(Profiles.get(player));
			assertCampUnlocked(helper, profile, "second refresh");
			for (String id : Characters.ids()) {
				helper.assertTrue(profile.of(id).skillPoints == 3,
						id + " a repeated refresh must not add skill points");
			}
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void allSixUltimatesAdvanceAtThirtySixtyNinety(GameTestHelper helper) {
		PlayerProfile profile = new PlayerProfile();
		profile.campVisited = true;
		for (int level : new int[]{1, 29, 30, 59, 60, 89, 90, 99, 1}) {
			for (String id : Characters.ids()) profile.of(id).level = level;
			SkillProgression.syncCampSkills(profile);
			assertCampUnlocked(helper, profile, "level " + level);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void characterSwitchKeepsCampSkillsAndAddsNoSkillPoints(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = Profiles.get(player);
			profile.active = "aya";
			profile.campVisited = true;
			for (String id : Characters.ids()) {
				profile.of(id).skillPoints = 4;
			}
			SkillProgression.syncCampSkills(Profiles.get(player));
			assertCampUnlocked(helper, profile, "precondition");

			helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", false)
							== CharacterSwitch.Result.SWITCHED,
					"switching to another camp-unlocked character must succeed");
			helper.assertTrue("mmj".equals(profile.active), "the active character must become mmj");
			assertCampUnlocked(helper, profile, "after switching to mmj");
			for (String id : Characters.ids()) {
				helper.assertTrue(profile.of(id).skillPoints == 4,
						id + " switching must not add or refund skill points");
			}

			helper.assertTrue(CharacterSwitch.switchTo(player, "aya", false)
							== CharacterSwitch.Result.SWITCHED,
					"switching back must succeed");
			assertCampUnlocked(helper, profile, "after switching back to aya");
			for (String id : Characters.ids()) {
				helper.assertTrue(profile.of(id).skillPoints == 4,
						id + " switching back must not add or refund skill points");
			}
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void respecAfterCampKeepsSkillsUnlockedAndBillsOnlyTalents(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = Profiles.get(player);
			profile.active = "aya";
			profile.campVisited = true;
			for (String id : Characters.ids()) {
				profile.of(id).skillPoints = 4;
			}
			SkillProgression.syncCampSkills(Profiles.get(player));
			assertCampUnlocked(helper, profile, "precondition");

			TalentDefinition manual = null;
			for (TalentDefinition def : GameplayData.talents().values()) {
				if (def.layer() < TalentRules.LAYERS && def.costPerLevel() > 0) {
					manual = def;
					break;
				}
			}
			helper.assertTrue(manual != null, "the formal talent table must contain a billable manual node");
			CharacterState aya = profile.of("aya");
			aya.level = 3 + manual.costPerLevel();
			aya.talents.put(manual.id(), 1);
			profile.tech = 100;

			helper.assertTrue(RespecStation.apply(player, RespecStation.TALENTS),
					"respec with one manual talent must succeed");
			helper.assertTrue(aya.talentLevel(manual.id()) == 0, "the manual talent must be cleared");
			helper.assertTrue(aya.skillPoints == 4 + Math.max(0, manual.costPerLevel()),
					"only the manual talent refund may add points, had " + aya.skillPoints);
			helper.assertTrue(profile.tech == 0,
					"auto-unlocked skills must not be billed as respec entries");
			assertCampUnlocked(helper, profile, "after respec");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}
}
