package dev.g2xmc.loot;

import java.util.HashSet;
import java.util.Set;

import dev.g2xmc.data.FormalS08FoodTable;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** D147: S08 drop eligibility and inclusive 0..lastIndex food selection prototype. */
public final class S08FoodDropGameTest {
	@GameTest(maxTicks = 40)
	public void s08FoodDropRequiresTalentAndReadyAndRollsOneOfEleven(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
			S08FoodTalent talent = Profiles.s08FoodTalent(player);

			helper.assertFalse(S08FoodDrop.roll(talent, true, 0L).selected(),
					"an unarmed player must not receive the S08 food drop");
			helper.assertFalse(S08FoodDrop.roll(talent, false, 0L).selected(),
					"an unarmed player with the talent off must not receive the drop");

			for (int kill = 1; kill < 10; kill++) {
				helper.assertFalse(talent.recordEnemyKill(3),
						"level 3 must not arm before the 10th kill, failed at " + kill);
			}
			helper.assertTrue(talent.recordEnemyKill(3) && talent.readyForFoodDrop(),
					"the 10th level-3 kill must arm the S08 drop");
			helper.assertFalse(S08FoodDrop.roll(talent, false, 7L).selected(),
					"an armed player with the talent off must not receive the drop");
			helper.assertTrue(talent.readyForFoodDrop() && talent.cacheValue() == 1,
					"a refused roll must leave the armed state untouched");

			Set<Integer> observed = new HashSet<>();
			for (long seed = 0; seed < 64; seed++) {
				S08FoodDrop.Result first = S08FoodDrop.roll(talent, true, seed);
				S08FoodDrop.Result again = S08FoodDrop.roll(talent, true, seed);
				helper.assertTrue(first.selected() && first.equals(again),
						"the same seed must deterministically select the same S08 food");
				helper.assertTrue(FormalS08FoodTable.current().contains(first.foodGlobalId()),
						"the selected food must come from the formal 11-row S08 table, got "
								+ first.foodGlobalId());
				helper.assertTrue(first.foodGlobalId() != 667,
						"S08 selection must never return excluded id 667");
				observed.add(first.foodGlobalId());
				helper.assertTrue(talent.readyForFoodDrop() && talent.cacheValue() == 1,
						"rolling must not clear readiness; the next kill owns that reset");
			}
			helper.assertTrue(observed.size() > 1,
					"seeded S08 rolls must vary across seeds, saw " + observed);
			helper.assertTrue(observed.size() <= FormalS08FoodTable.EXPECTED_SIZE,
					"observed foods must stay within the 11-entry table");

			helper.assertFalse(talent.recordEnemyKill(3),
					"the kill after an armed S08 drop must clear readiness");
			helper.assertTrue(talent.cacheValue() == 2,
					"after the drop kill the S08 count must restart at 2");
			helper.assertFalse(S08FoodDrop.roll(talent, true, 0L).selected(),
					"an unarmed player must again receive no S08 food drop");

			boolean rejected = false;
			try {
				new S08FoodDrop.Result(true, 0);
			} catch (IllegalArgumentException expectedFailure) {
				rejected = true;
			}
			helper.assertTrue(rejected, "a selected result with id 0 must be rejected");
			rejected = false;
			try {
				new S08FoodDrop.Result(false, 668);
			} catch (IllegalArgumentException expectedFailure) {
				rejected = true;
			}
			helper.assertTrue(rejected, "an unselected result carrying an id must be rejected");
		} finally {
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
		}
		helper.succeed();
	}
}
