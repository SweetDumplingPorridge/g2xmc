package dev.g2xmc.loot;

import dev.g2xmc.data.FormalS08FoodTable;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** D149: S08 service uses active survival_008 talent level for counter/eligibility composition. */
public final class S08FoodServiceGameTest {
	@GameTest(maxTicks = 40)
	public void s08FoodServiceUsesActiveTalentLevelAndGatesEligibility(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
			PlayerProfile profile = Profiles.get(player);

			helper.assertTrue(S08FoodService.level(player) == 0 && !S08FoodService.talentOn(player),
					"a fresh character must have survival_008 at level 0 and off");
			helper.assertTrue(S08FoodService.threshold(player) == 30,
					"level 0 must still resolve the base threshold formula to 30");
			helper.assertFalse(S08FoodService.recordEnemyKill(player),
					"a character without survival_008 must not advance the S08 counter");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 0,
					"an inactive S08 talent must leave the attachment cache untouched");
			helper.assertFalse(S08FoodService.foodDropDue(player),
					"a character without survival_008 must never be due");
			helper.assertFalse(S08FoodService.rollFoodDrop(player, 1L).selected(),
					"a character without survival_008 must not roll a food");

			profile.current().talents.put(S08FoodService.TALENT_ID, 1);
			helper.assertTrue(S08FoodService.level(player) == 1 && S08FoodService.talentOn(player)
							&& S08FoodService.threshold(player) == 30,
					"survival_008 level 1 must map to threshold 30");
			for (int kill = 1; kill < 30; kill++) {
				helper.assertFalse(S08FoodService.recordEnemyKill(player),
						"level 1 must not arm before the 30th service kill, failed at " + kill);
			}
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 29
							&& !S08FoodService.foodDropDue(player),
					"29 level-1 service kills must leave cache 29 and not due");
			helper.assertTrue(S08FoodService.recordEnemyKill(player),
					"the 30th level-1 service kill must arm the drop");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 1
							&& S08FoodService.foodDropDue(player),
					"arming through the service must set cache 1 and make food due");
			S08FoodDrop.Result rolled = S08FoodService.rollFoodDrop(player, 5L);
			helper.assertTrue(rolled.selected()
							&& FormalS08FoodTable.current().contains(rolled.foodGlobalId()),
					"an active armed character must roll from the formal S08 food table");
			helper.assertTrue(Profiles.s08FoodTalent(player).readyForFoodDrop()
							&& Profiles.s08FoodTalent(player).cacheValue() == 1,
					"service rolling must not consume readiness or cache");
			helper.assertFalse(S08FoodService.recordEnemyKill(player),
					"the service kill after an armed drop must clear readiness");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 2
							&& !S08FoodService.foodDropDue(player),
					"the post-arm service kill must restart the cache at 2");

			Profiles.setS08FoodTalent(player, new S08FoodTalent());
			profile.current().talents.put(S08FoodService.TALENT_ID, 2);
			helper.assertTrue(S08FoodService.threshold(player) == 20,
					"survival_008 level 2 must map to threshold 20");
			for (int kill = 1; kill < 20; kill++) {
				helper.assertFalse(S08FoodService.recordEnemyKill(player),
						"level 2 must not arm before the 20th service kill, failed at " + kill);
			}
			helper.assertTrue(S08FoodService.recordEnemyKill(player)
							&& Profiles.s08FoodTalent(player).cacheValue() == 1,
					"the 20th level-2 service kill must arm");

			Profiles.setS08FoodTalent(player, new S08FoodTalent());
			profile.current().talents.put(S08FoodService.TALENT_ID, 3);
			helper.assertTrue(S08FoodService.threshold(player) == 10,
					"survival_008 level 3 must map to threshold 10");
			for (int kill = 1; kill < 10; kill++) {
				helper.assertFalse(S08FoodService.recordEnemyKill(player),
						"level 3 must not arm before the 10th service kill, failed at " + kill);
			}
			helper.assertTrue(S08FoodService.recordEnemyKill(player)
							&& Profiles.s08FoodTalent(player).readyForFoodDrop(),
					"the 10th level-3 service kill must arm the state");
			profile.current().talents.put(S08FoodService.TALENT_ID, 0);
			helper.assertFalse(S08FoodService.talentOn(player) && S08FoodService.foodDropDue(player),
					"clearing the talent level must block drop eligibility even while armed");
			helper.assertFalse(S08FoodService.recordEnemyKill(player),
					"an inactive talent must ignore further service kills");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 1
							&& Profiles.s08FoodTalent(player).readyForFoodDrop(),
					"inactive talent kills must preserve the armed state");
			helper.assertFalse(S08FoodService.rollFoodDrop(player, 7L).selected(),
					"an inactive talent must not roll even when the attachment is armed");
			profile.current().talents.put(S08FoodService.TALENT_ID, 3);
			helper.assertTrue(S08FoodService.foodDropDue(player)
							&& S08FoodService.rollFoodDrop(player, 7L).selected(),
					"re-enabling the talent must expose the preserved armed state");
		} finally {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void freshDefaultOneAttachmentMakesFirstActiveDeathDue(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.set(player, new PlayerProfile());
			S08FoodTalent attachment = Profiles.s08FoodTalent(player);
			helper.assertTrue(attachment.cacheValue() == S08FoodTalent.ORIGINAL_SAVED_DEFAULT
							&& attachment.readyForFoodDrop(),
					"an unset fresh attachment must start at original default cache1/ready");
			helper.assertFalse(S08FoodService.foodDropDue(player),
					"level 0 must gate the fresh default-ready attachment off");

			Profiles.get(player).current().talents.put(S08FoodService.TALENT_ID, 3);
			helper.assertTrue(S08FoodService.foodDropDue(player),
					"activating level 3 must expose the fresh attachment's static readiness");
			S08FoodDrop.Result first = S08FoodService.previewEnemyDeath(player, 11L);
			helper.assertTrue(first.selected()
							&& FormalS08FoodTable.current().contains(first.foodGlobalId()),
					"the first active death under the static default1 model must return a formal food");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 2
							&& !Profiles.s08FoodTalent(player).readyForFoodDrop()
							&& !S08FoodService.foodDropDue(player),
					"the first active death must clear default readiness and restart at cache 2");

			for (int kill = 0; kill < 7; kill++) {
				S08FoodDrop.Result early = S08FoodService.previewEnemyDeath(player, 11L);
				helper.assertFalse(early.selected(),
						"post-default cycle must not drop before re-arming, failed at " + kill);
				helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 3 + kill
								&& !S08FoodService.foodDropDue(player),
						"post-default cycle must count to " + (3 + kill));
			}
			S08FoodDrop.Result arming = S08FoodService.previewEnemyDeath(player, 11L);
			helper.assertFalse(arming.selected(),
					"the kill that reaches threshold must not itself drop");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 1
							&& Profiles.s08FoodTalent(player).readyForFoodDrop()
							&& S08FoodService.foodDropDue(player),
					"the eighth post-default preview must arm cache1/ready");
			S08FoodDrop.Result next = S08FoodService.previewEnemyDeath(player, 11L);
			helper.assertTrue(next.selected()
							&& FormalS08FoodTable.current().contains(next.foodGlobalId()),
					"the kill after re-arming must return a formal food candidate");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 2
							&& !S08FoodService.foodDropDue(player),
					"the armed drop must restart the post-default cycle at cache 2");
		} finally {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
		}
		helper.succeed();
	}
}
