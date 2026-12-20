package dev.g2xmc.loot;

import java.util.List;

import dev.g2xmc.data.CatalogueItem;
import dev.g2xmc.data.FormalS08FoodTable;
import dev.g2xmc.data.GameplayData;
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
						new FoodBackpackSelection.Candidate(998, 998, 0, 1)),
				"non-food main class must not qualify as food");
		helper.assertFalse(FoodBackpackSelection.isConsumableFood(
						new FoodBackpackSelection.Candidate(999, 999, 1, 0)),
				"non-use food class must not qualify as food");
		for (int excluded : FoodBackpackSelection.EXCLUDED_SPECIAL_INDEX_STATES) {
			helper.assertFalse(FoodBackpackSelection.isConsumableFood(
							new FoodBackpackSelection.Candidate(excluded, excluded, 1, 1)),
					"special excluded index " + excluded + " must not be consumable as food");
		}
		for (int foodId : FormalS08FoodTable.EXPECTED_GLOBAL_IDS) {
			helper.assertTrue(!FoodBackpackSelection.EXCLUDED_SPECIAL_INDEX_STATES.contains(foodId),
					"S08 food id must not be in the original special exclusion array: " + foodId);
			helper.assertTrue(FoodBackpackSelection.isConsumableFood(
							new FoodBackpackSelection.Candidate(foodId, foodId, 1, 1)),
					"S08 food id must qualify under the original main/use ordinals: " + foodId);
			helper.assertTrue(FoodBackpackSelection.firstConsumableFoodIndex(
							List.of(new FoodBackpackSelection.Candidate(foodId, foodId, 1, 1))) == 0,
					"single S08 food candidate must be selected at index 0: " + foodId);
		}

		List<FoodBackpackSelection.Candidate> mixed = List.of(
				new FoodBackpackSelection.Candidate(998, 998, 0, 1),
				new FoodBackpackSelection.Candidate(999, 999, 1, 0),
				new FoodBackpackSelection.Candidate(40, 40, 1, 1),
				new FoodBackpackSelection.Candidate(668, 668, 1, 1),
				new FoodBackpackSelection.Candidate(672, 672, 1, 1));
		helper.assertTrue(FoodBackpackSelection.firstConsumableFoodIndex(mixed) == 3,
				"first non-excluded main1/use1 food in backpack order must be selected");
		helper.assertTrue(FoodBackpackSelection.firstConsumableFoodIndex(
						List.of(new FoodBackpackSelection.Candidate(625, 625, 1, 1),
								new FoodBackpackSelection.Candidate(668, 668, 1, 1),
								new FoodBackpackSelection.Candidate(672, 672, 1, 1))) == 1,
				"excluded 625 must be skipped before later S08 food candidates");
		helper.assertTrue(FoodBackpackSelection.firstConsumableFoodIndex(List.of()) == -1,
				"empty backpack must report no consumable food");
		helper.assertTrue(FoodBackpackSelection.firstConsumableFoodIndex(
						List.of(new FoodBackpackSelection.Candidate(40, 40, 1, 1),
								new FoodBackpackSelection.Candidate(625, 625, 1, 1))) == -1,
				"only excluded special items must report no consumable food");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void backpackRemovalDeletesFirstMatchingEntryOnly(GameTestHelper helper) {
		List<FoodBackpackSelection.Candidate> backpack = List.of(
				new FoodBackpackSelection.Candidate(998, 998, 0, 1),
				new FoodBackpackSelection.Candidate(668, 668, 1, 1),
				new FoodBackpackSelection.Candidate(672, 672, 1, 1),
				new FoodBackpackSelection.Candidate(668, 668, 1, 1));
		FoodBackpackSelection.RemovalResult removed =
				FoodBackpackSelection.removeFirstByItemIndex(backpack, 668);
		helper.assertTrue(removed.removed() && removed.removedBackpackIndex() == 1
						&& removed.remaining().equals(List.of(
								new FoodBackpackSelection.Candidate(998, 998, 0, 1),
								new FoodBackpackSelection.Candidate(672, 672, 1, 1),
								new FoodBackpackSelection.Candidate(668, 668, 1, 1))),
				"removal must delete the first matching item_index row and keep the duplicate");
		helper.assertTrue(backpack.size() == 4
						&& backpack.get(1).itemIndexState() == 668 && backpack.get(1).itemIndex() == 668,
				"preview removal must leave the original backpack input unchanged");

		FoodBackpackSelection.RemovalResult missing =
				FoodBackpackSelection.removeFirstByItemIndex(backpack, 714);
		helper.assertTrue(!missing.removed() && missing.removedBackpackIndex() == -1
						&& missing.remaining().equals(backpack),
				"missing item_index must report no removal and unchanged remaining rows");
		helper.assertTrue(FoodBackpackSelection.removeFirstByItemIndex(List.of(), 668).equals(
						new FoodBackpackSelection.RemovalResult(false, -1, List.of())),
				"empty backpack must report no removal");

		boolean rejected = false;
		try {
			new FoodBackpackSelection.RemovalResult(false, -2, List.of());
		} catch (IllegalArgumentException expectedFailure) {
			rejected = true;
		}
		helper.assertTrue(rejected, "RemovalResult(false, negative != -1) must be rejected");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void excludedSpecialStatesAreQualitySixEquipmentInFormalCatalogue(GameTestHelper helper) {
		int[] expectedExcluded = {40, 168, 197, 216, 225, 256, 266, 625};
		for (int itemIndexState : expectedExcluded) {
			helper.assertTrue(
					FoodBackpackSelection.EXCLUDED_SPECIAL_INDEX_STATES.contains(itemIndexState),
					"excluded special id " + itemIndexState
							+ " must remain in the original exclusion list");
			String catalogueId = "eq_%04d".formatted(itemIndexState);
			CatalogueItem item = GameplayData.catalogue().item(catalogueId);
			helper.assertTrue(item != null && item.sourceRow() == itemIndexState,
					"excluded special id " + itemIndexState
							+ " must correspond to catalogue equipment row " + catalogueId);
			helper.assertTrue(item.quality() == 6,
					"excluded special id " + itemIndexState
							+ " must have catalogue quality 6 (original rarity NewEnumerator7)");
		}
		for (int foodId : FormalS08FoodTable.EXPECTED_GLOBAL_IDS) {
			helper.assertTrue(GameplayData.catalogue().item("eq_%04d".formatted(foodId)) == null,
					"S08 food id must not collide with catalogue equipment row: " + foodId);
		}
		CatalogueItem fifteen = GameplayData.catalogue().item("eq_0015");
		helper.assertTrue(fifteen != null && fifteen.sourceRow() == 15 && fifteen.quality() == 6,
				"eq_0015 must be a quality-6 catalogue equipment negative control");
		helper.assertFalse(FoodBackpackSelection.EXCLUDED_SPECIAL_INDEX_STATES.contains(15),
				"id 15 must not be in the explicit exclusion list");
		helper.assertTrue(FoodBackpackSelection.isConsumableFood(
						new FoodBackpackSelection.Candidate(15, 15, 1, 1)),
				"same quality-6 but non-excluded id must remain eligible under the filter");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void removalUsesStoredItemIndexNotCatalogueState(GameTestHelper helper) {
		List<FoodBackpackSelection.Candidate> rows = List.of(
				new FoodBackpackSelection.Candidate(668, 101, 1, 1),
				new FoodBackpackSelection.Candidate(668, 202, 1, 1));
		helper.assertTrue(FoodBackpackSelection.firstConsumableFoodIndex(rows) == 0,
				"both rows must pass candidate filtering by state 668");

		FoodBackpackSelection.RemovalResult second =
				FoodBackpackSelection.removeFirstByItemIndex(rows, 202);
		helper.assertTrue(second.removed() && second.removedBackpackIndex() == 1
						&& second.remaining().equals(List.of(
								new FoodBackpackSelection.Candidate(668, 101, 1, 1))),
				"requesting stored removal key 202 must remove second row and keep first 668-state row");
		FoodBackpackSelection.RemovalResult byState =
				FoodBackpackSelection.removeFirstByItemIndex(rows, 668);
		helper.assertTrue(!byState.removed() && byState.remaining().equals(rows),
				"catalogue state 668 must not be treated as removal key when stored keys are 101/202");
		FoodBackpackSelection.RemovalResult first =
				FoodBackpackSelection.removeFirstByItemIndex(rows, 101);
		helper.assertTrue(first.removed() && first.removedBackpackIndex() == 0
						&& first.remaining().equals(List.of(
								new FoodBackpackSelection.Candidate(668, 202, 1, 1))),
				"requesting stored removal key 101 must remove first row and keep second");
		helper.succeed();
	}
}
