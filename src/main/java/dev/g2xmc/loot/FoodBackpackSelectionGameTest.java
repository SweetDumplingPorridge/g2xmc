package dev.g2xmc.loot;

import java.util.List;

import dev.g2xmc.data.FormalS08FoodTable;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** D167: static original food backpack candidate filter/order preview. */
public final class FoodBackpackSelectionGameTest {
	@GameTest(maxTicks = 40)
	public void foodBackpackSelectionMatchesOriginalFilterAndOrder(GameTestHelper helper) {
		helper.assertTrue(FoodBackpackSelection.EXCLUDED_SPECIAL_INDEX_STATES.equals(
						List.of(40, 168, 197, 216, 225, 256, 266, 625)),
				"excluded special item states must match the original 8-entry array");

		helper.assertFalse(FoodBackpackSelection.isConsumableFood(
						new FoodBackpackSelection.Candidate(998, 0, 1)),
				"non-food main class must not qualify as food");
		helper.assertFalse(FoodBackpackSelection.isConsumableFood(
						new FoodBackpackSelection.Candidate(999, 1, 0)),
				"non-use food class must not qualify as food");
		for (int excluded : FoodBackpackSelection.EXCLUDED_SPECIAL_INDEX_STATES) {
			helper.assertFalse(FoodBackpackSelection.isConsumableFood(
							new FoodBackpackSelection.Candidate(excluded, 1, 1)),
					"special excluded index " + excluded + " must not be consumable as food");
		}
		for (int foodId : FormalS08FoodTable.EXPECTED_GLOBAL_IDS) {
			helper.assertTrue(!FoodBackpackSelection.EXCLUDED_SPECIAL_INDEX_STATES.contains(foodId),
					"S08 food id must not be in the original special exclusion array: " + foodId);
			helper.assertTrue(FoodBackpackSelection.isConsumableFood(
							new FoodBackpackSelection.Candidate(foodId, 1, 1)),
					"S08 food id must qualify under the original main/use ordinals: " + foodId);
			helper.assertTrue(FoodBackpackSelection.firstConsumableFoodIndex(
							List.of(new FoodBackpackSelection.Candidate(foodId, 1, 1))) == 0,
					"single S08 food candidate must be selected at index 0: " + foodId);
		}

		List<FoodBackpackSelection.Candidate> mixed = List.of(
				new FoodBackpackSelection.Candidate(998, 0, 1),
				new FoodBackpackSelection.Candidate(999, 1, 0),
				new FoodBackpackSelection.Candidate(40, 1, 1),
				new FoodBackpackSelection.Candidate(668, 1, 1),
				new FoodBackpackSelection.Candidate(672, 1, 1));
		helper.assertTrue(FoodBackpackSelection.firstConsumableFoodIndex(mixed) == 3,
				"first non-excluded main1/use1 food in backpack order must be selected");
		helper.assertTrue(FoodBackpackSelection.firstConsumableFoodIndex(
						List.of(new FoodBackpackSelection.Candidate(625, 1, 1),
								new FoodBackpackSelection.Candidate(668, 1, 1),
								new FoodBackpackSelection.Candidate(672, 1, 1))) == 1,
				"excluded 625 must be skipped before later S08 food candidates");
		helper.assertTrue(FoodBackpackSelection.firstConsumableFoodIndex(List.of()) == -1,
				"empty backpack must report no consumable food");
		helper.assertTrue(FoodBackpackSelection.firstConsumableFoodIndex(
						List.of(new FoodBackpackSelection.Candidate(40, 1, 1),
								new FoodBackpackSelection.Candidate(625, 1, 1))) == -1,
				"only excluded special items must report no consumable food");
		helper.succeed();
	}
}
