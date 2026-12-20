package dev.g2xmc.loot;

import dev.g2xmc.data.FormalS08FoodTable;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** D153: S08 death-order preview checks drop before counting and next kill clears. */
public final class S08FoodDeathOrderGameTest {
	@GameTest(maxTicks = 40)
	public void s08DeathOrderChecksDropBeforeCountingAndNextKillClears(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
			PlayerProfile profile = Profiles.get(player);
			profile.current().talents.put(S08FoodService.TALENT_ID, 3);

			for (int kill = 1; kill < 10; kill++) {
				S08FoodDrop.Result early = S08FoodService.previewEnemyDeath(player, 11L);
				helper.assertFalse(early.selected(),
						"an unarmed kill must not drop S08 food, failed at " + kill);
				helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == kill
								&& !S08FoodService.foodDropDue(player),
						"pre-armed kills must count up without becoming due at " + kill);
			}
			S08FoodDrop.Result thresholdKill = S08FoodService.previewEnemyDeath(player, 11L);
			helper.assertFalse(thresholdKill.selected(),
					"the threshold kill itself must not drop: original checks drop before counting");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 1
							&& S08FoodService.foodDropDue(player),
					"the threshold kill must arm the next kill after checking drop");
			S08FoodDrop.Result nextKill = S08FoodService.previewEnemyDeath(player, 11L);
			helper.assertTrue(nextKill.selected()
							&& FormalS08FoodTable.current().contains(nextKill.foodGlobalId()),
					"the kill after arming must return one formal S08 food candidate");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 2
							&& !Profiles.s08FoodTalent(player).readyForFoodDrop()
							&& !S08FoodService.foodDropDue(player),
					"the dropping kill must clear readiness and restart cache at 2");
			S08FoodDrop.Result afterDrop = S08FoodService.previewEnemyDeath(player, 11L);
			helper.assertFalse(afterDrop.selected(),
					"the next preview kill after a drop must not select another food");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 3
							&& !S08FoodService.foodDropDue(player),
					"the next preview kill must continue counting to cache 3, got "
							+ Profiles.s08FoodTalent(player).cacheValue());

			profile.current().talents.put(S08FoodService.TALENT_ID, 0);
			for (int kill = 0; kill < 3; kill++) {
				helper.assertFalse(S08FoodService.previewEnemyDeath(player, 3L).selected(),
						"a character without survival_008 must never drop");
			}
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 3
							&& !Profiles.s08FoodTalent(player).readyForFoodDrop()
							&& !S08FoodService.talentOn(player),
					"inactive talent preview deaths must leave the existing cache untouched");
		} finally {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
		}
		helper.succeed();
	}
}
