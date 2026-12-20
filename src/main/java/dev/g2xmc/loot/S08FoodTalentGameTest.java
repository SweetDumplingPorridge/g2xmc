package dev.g2xmc.loot;

import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** D145: S08 food-guarantee kill counter state, transitions and persistence. */
public final class S08FoodTalentGameTest {
	@GameTest(maxTicks = 40)
	public void s08FoodTalentCountsThresholdsAndPersists(GameTestHelper helper) {
		ServerPlayer first = helper.makeMockServerPlayerInLevel();
		ServerPlayer second = helper.makeMockServerPlayerInLevel();
		try {
			helper.assertTrue(S08FoodTalent.thresholdForLevel(0) == 30
							&& S08FoodTalent.thresholdForLevel(1) == 30
							&& S08FoodTalent.thresholdForLevel(2) == 20
							&& S08FoodTalent.thresholdForLevel(3) == 10
							&& S08FoodTalent.thresholdForLevel(4) == 10,
					"S08 threshold must be clamp(40 - level*10, 10, 30)");

			Profiles.setS08FoodTalent(first, new S08FoodTalent());
			Profiles.setS08FoodTalent(second, new S08FoodTalent());
			S08FoodTalent levelOne = Profiles.s08FoodTalent(first);
			helper.assertTrue(levelOne.cacheValue() == 0 && !levelOne.readyForFoodDrop(),
					"a fresh player must start at cache 0 and not be armed");
			for (int kill = 1; kill < 30; kill++) {
				helper.assertFalse(levelOne.recordEnemyKill(1),
						"level 1 must not arm before the 30th kill, failed at " + kill);
			}
			helper.assertTrue(levelOne.cacheValue() == 29 && !levelOne.readyForFoodDrop(),
					"29 kills must leave cache 29 and not armed, got " + levelOne.cacheValue());
			helper.assertTrue(levelOne.recordEnemyKill(1),
					"the 30th level-1 kill must arm the guaranteed food drop");
			helper.assertTrue(levelOne.cacheValue() == S08FoodTalent.READY_SENTINEL
							&& levelOne.readyForFoodDrop(),
					"arming must write the saved sentinel 1 and set ready");
			helper.assertFalse(levelOne.recordEnemyKill(1),
					"the next kill after an armed drop must clear readiness");
			helper.assertTrue(levelOne.cacheValue() == 2 && !levelOne.readyForFoodDrop(),
					"after an armed kill the next cycle must count from 2, got " + levelOne.cacheValue());
			for (int kill = 0; kill < 27; kill++) {
				helper.assertFalse(levelOne.recordEnemyKill(1),
						"cycle from cache 2 must not arm before its 28th kill, failed at " + kill);
			}
			helper.assertTrue(levelOne.recordEnemyKill(1)
							&& levelOne.cacheValue() == S08FoodTalent.READY_SENTINEL
							&& levelOne.readyForFoodDrop(),
					"28 more kills from cache 2 must arm again at cache 1");

			S08FoodTalent levelTwo = new S08FoodTalent();
			for (int kill = 1; kill < 20; kill++) {
				helper.assertFalse(levelTwo.recordEnemyKill(2),
						"level 2 must not arm before the 20th kill, failed at " + kill);
			}
			helper.assertTrue(levelTwo.recordEnemyKill(2) && levelTwo.cacheValue() == 1,
					"the 20th level-2 kill must arm at sentinel 1");
			helper.assertFalse(levelTwo.recordEnemyKill(2),
					"the kill after arming must clear the level-2 ready flag");
			helper.assertTrue(levelTwo.cacheValue() == 2, "level-2 post-arm cycle must restart at 2");

			S08FoodTalent levelThree = new S08FoodTalent();
			for (int kill = 1; kill < 10; kill++) {
				helper.assertFalse(levelThree.recordEnemyKill(3),
						"level 3 must not arm before the 10th kill, failed at " + kill);
			}
			helper.assertTrue(levelThree.recordEnemyKill(3) && levelThree.cacheValue() == 1,
					"the 10th level-3 kill must arm at sentinel 1");
			helper.assertFalse(levelThree.recordEnemyKill(3),
					"the kill after arming must clear the level-3 ready flag");
			helper.assertTrue(levelThree.cacheValue() == 2, "level-3 post-arm cycle must restart at 2");
			boolean levelThreeRearmed = false;
			for (int kill = 0; kill < 8; kill++) {
				levelThreeRearmed = levelThree.recordEnemyKill(3);
			}
			helper.assertTrue(levelThreeRearmed && levelThree.cacheValue() == 1,
					"level 3 must arm again after 8 kills starting from cache 2");

			Tag pending = S08FoodTalent.CODEC.encodeStart(NbtOps.INSTANCE, levelOne).getOrThrow();
			helper.assertTrue(pending instanceof IntTag
							&& ((IntTag) pending).value() == S08FoodTalent.READY_SENTINEL,
					"the codec must persist the single original cache integer");
			S08FoodTalent reloaded = S08FoodTalent.CODEC.parse(NbtOps.INSTANCE, pending).getOrThrow();
			helper.assertTrue(reloaded.cacheValue() == 1 && reloaded.readyForFoodDrop(),
					"loading saved cache 1 must restore the armed state");
			S08FoodTalent nearThreshold = new S08FoodTalent();
			for (int kill = 0; kill < 29; kill++) {
				nearThreshold.recordEnemyKill(1);
			}
			Tag nearSaved = S08FoodTalent.CODEC.encodeStart(NbtOps.INSTANCE, nearThreshold).getOrThrow();
			S08FoodTalent nearReloaded = S08FoodTalent.CODEC.parse(NbtOps.INSTANCE, nearSaved).getOrThrow();
			helper.assertTrue(nearReloaded.cacheValue() == 29 && !nearReloaded.readyForFoodDrop(),
					"a saved non-sentinel count must reload as an unarmed count");
			helper.assertTrue(S08FoodTalent.CODEC.parse(NbtOps.INSTANCE, IntTag.valueOf(-1)).isError(),
					"a negative saved cache must be rejected");

			Profiles.setS08FoodTalent(first, reloaded);
			helper.assertTrue(Profiles.s08FoodTalent(first).readyForFoodDrop(),
					"the reloaded attachment must remain armed on the player");
			helper.assertTrue(Profiles.s08FoodTalent(second).cacheValue() == 0
							&& !Profiles.s08FoodTalent(second).readyForFoodDrop(),
					"another player must not see the first player's S08 state");
			Profiles.s08FoodTalent(second).recordEnemyKill(1);
			helper.assertTrue(Profiles.s08FoodTalent(first).cacheValue() == 1
							&& Profiles.s08FoodTalent(second).cacheValue() == 1,
					"players must have independent cached counts");
		} finally {
			Profiles.setS08FoodTalent(first, new S08FoodTalent());
			Profiles.setS08FoodTalent(second, new S08FoodTalent());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void freshPlayerAttachmentUsesOriginalDefaultOne(GameTestHelper helper) {
		ServerPlayer fresh = helper.makeMockServerPlayerInLevel();
		try {
			S08FoodTalent attachment = Profiles.s08FoodTalent(fresh);
			helper.assertTrue(attachment.cacheValue() == S08FoodTalent.ORIGINAL_SAVED_DEFAULT
							&& attachment.readyForFoodDrop(),
					"fresh attachment must use original GG_save_D CDO default cache1/ready");
			Tag saved = S08FoodTalent.CODEC.encodeStart(NbtOps.INSTANCE, attachment).getOrThrow();
			S08FoodTalent reloaded = S08FoodTalent.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
			helper.assertTrue(reloaded.cacheValue() == 1 && reloaded.readyForFoodDrop(),
					"default one must survive codec round-trip as ready");
			boolean negativeRejected = false;
			try {
				S08FoodTalent.restored(-1);
			} catch (IllegalArgumentException expectedFailure) {
				negativeRejected = true;
			}
			helper.assertTrue(negativeRejected, "restored(-1) must reject negative saved cache");
			helper.assertTrue(S08FoodTalent.restored(0).cacheValue() == 0
							&& !S08FoodTalent.restored(0).readyForFoodDrop(),
					"restored(0) must remain an unarmed zero-state fixture");
		} finally {
			Profiles.setS08FoodTalent(fresh, new S08FoodTalent());
		}
		helper.succeed();
	}
}
