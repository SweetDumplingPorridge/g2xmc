package dev.g2xmc.loot;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** D168: static composition preview of food selection, heal amount, reset_HP_step and tooltip percent. */
public final class FoodUsePreviewGameTest {
	@GameTest(maxTicks = 40)
	public void foodUsePreviewComposesSelectionHealAndPercent(GameTestHelper helper) {
		List<FoodBackpackSelection.Candidate> backpack = List.of(
				new FoodBackpackSelection.Candidate(998, 998, 0, 1),
				new FoodBackpackSelection.Candidate(40, 40, 1, 1),
				new FoodBackpackSelection.Candidate(668, 668, 1, 1),
				new FoodBackpackSelection.Candidate(672, 672, 1, 1));

		FoodUsePreview.Preview normal = FoodUsePreview.previewUse(
				backpack, 90.0, 100.0, 0.0, 0.0, 0.0, false, true, false, false, false);
		helper.assertTrue(normal.consumed() && normal.backpackIndex() == 2
						&& close(normal.healAmount(), 5.0)
						&& normal.application().applied() && close(normal.application().hp(), 95.0)
						&& normal.displayedPercent() == 5,
				"default food use must select 668, heal 5, apply to 95 and show 5%");

		FoodUsePreview.Preview empty = FoodUsePreview.previewUse(
				List.of(), 90.0, 100.0, 0.0, 0.0, 0.0, false, true, false, false, false);
		helper.assertTrue(!empty.consumed() && empty.backpackIndex() == -1
						&& close(empty.healAmount(), 0.0)
						&& !empty.application().applied() && close(empty.application().hp(), 90.0)
						&& empty.displayedPercent() == 0,
				"empty backpack must consume nothing and preview no heal/percent");

		FoodUsePreview.Preview onlyExcluded = FoodUsePreview.previewUse(
				List.of(new FoodBackpackSelection.Candidate(40, 40, 1, 1),
						new FoodBackpackSelection.Candidate(625, 625, 1, 1)),
				90.0, 100.0, 0.0, 0.0, 0.0, false, true, false, false, false);
		helper.assertTrue(!onlyExcluded.consumed() && onlyExcluded.backpackIndex() == -1
						&& close(onlyExcluded.healAmount(), 0.0),
				"only excluded special items must consume nothing");

		FoodUsePreview.Preview down = FoodUsePreview.previewUse(
				backpack, 90.0, 100.0, 0.0, 0.0, 0.0, false, true, true, false, false);
		helper.assertTrue(down.consumed() && down.backpackIndex() == 2
						&& close(down.healAmount(), 5.0)
						&& !down.application().applied() && close(down.application().hp(), 90.0)
						&& down.displayedPercent() == 5,
				"food selection happens before reset_HP_step; down gate blocks HP application only");
		FoodUsePreview.Preview notLocal = FoodUsePreview.previewUse(
				backpack, 90.0, 100.0, 0.0, 0.0, 0.0, false, false, false, false, false);
		helper.assertTrue(!notLocal.consumed() && notLocal.backpackIndex() == -1
						&& close(notLocal.healAmount(), 0.0)
						&& !notLocal.application().applied() && close(notLocal.application().hp(), 90.0)
						&& notLocal.displayedPercent() == 0,
				"not locally controlled must not select/consume/heal (original gate inside item_use_and_destroy_food)");
		FoodUsePreview.Preview getUp = FoodUsePreview.previewUse(
				backpack, 90.0, 100.0, 0.0, 0.0, 0.0, false, true, false, true, false);
		FoodUsePreview.Preview tenDown = FoodUsePreview.previewUse(
				backpack, 90.0, 100.0, 0.0, 0.0, 0.0, false, true, false, false, true);
		helper.assertTrue(!getUp.application().applied() && !tenDown.application().applied(),
				"get-up animation and TEN down skill gates must block HP application");

		FoodUsePreview.Preview s3 = FoodUsePreview.previewUse(
				backpack, 90.0, 100.0, 0.0, 0.0, 0.0, true, true, false, false, false);
		helper.assertTrue(s3.consumed() && close(s3.healAmount(), 7.0)
						&& close(s3.application().hp(), 97.0) && s3.displayedPercent() == 7,
				"S3_on must make preview heal 7 to 97 and show 7%");

		FoodUsePreview.Preview bonuses = FoodUsePreview.previewUse(
				backpack, 90.0, 100.0, 0.1, 0.05, 0.05, false, true, false, false, false);
		helper.assertTrue(close(bonuses.healAmount(), 6.0)
						&& close(bonuses.application().hp(), 96.0) && bonuses.displayedPercent() == 6,
				"additive bonuses must make preview heal 6 to 96 and show 6%");
		FoodUsePreview.Preview bonusesS3 = FoodUsePreview.previewUse(
				backpack, 90.0, 100.0, 0.1, 0.05, 0.05, true, true, false, false, false);
		helper.assertTrue(close(bonusesS3.healAmount(), 8.4)
						&& close(bonusesS3.application().hp(), 98.4) && bonusesS3.displayedPercent() == 8,
				"additive bonuses plus S3_on must preview 8.4 heal to 98.4 and round display to 8%");
		FoodUsePreview.Preview capped = FoodUsePreview.previewUse(
				backpack, 98.0, 100.0, 0.0, 0.0, 0.0, false, true, false, false, false);
		helper.assertTrue(capped.consumed() && close(capped.healAmount(), 5.0)
						&& capped.application().applied() && close(capped.application().hp(), 100.0),
				"preview must clamp HP result to HP_max when consuming food near full health");

		expectRejected(helper, "consumed=false requires backpackIndex == -1", () ->
				new FoodUsePreview.Preview(false, -2, 0.0,
						new S08FoodHeal.ResetResult(false, 90.0), 0));
		expectRejected(helper, "consumed=true requires backpackIndex >= 0", () ->
				new FoodUsePreview.Preview(true, -1, 0.0,
						new S08FoodHeal.ResetResult(false, 90.0), 0));
		expectRejected(helper, "application must not be null", () ->
				new FoodUsePreview.Preview(false, -1, 0.0, null, 0));
		expectRejected(helper, "currentHp must be finite", () ->
				FoodUsePreview.previewUse(List.of(), Double.NaN, 100.0, 0.0, 0.0, 0.0,
						false, true, false, false, false));
		expectRejected(helper, "hpMax must be >= 0", () ->
				FoodUsePreview.previewUse(List.of(), 90.0, -1.0, 0.0, 0.0, 0.0,
						false, true, false, false, false));
		expectRejected(helper, "food_Heal_skill_gain% must be finite", () ->
				FoodUsePreview.previewUse(List.of(), 90.0, 100.0, Double.NaN, 0.0, 0.0,
						false, true, false, false, false));
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void foodUsePreviewStaticGateCoversAllThirtyTwoCombinations(GameTestHelper helper) {
		List<FoodBackpackSelection.Candidate> backpack = new ArrayList<>(List.of(
				new FoodBackpackSelection.Candidate(668, 668, 1, 1)));
		List<FoodBackpackSelection.Candidate> before = List.copyOf(backpack);
		FoodUsePreview.Preview legacy = FoodUsePreview.previewUse(
				backpack, 90.0, 100.0, 0.0, 0.0, 0.0, false, true, false, false, false);

		for (int mask = 0; mask < 32; mask++) {
			FoodUsePreview.UseGate gate = new FoodUsePreview.UseGate(
					(mask & 1) != 0, (mask & 2) != 0, (mask & 4) != 0,
					(mask & 8) != 0, (mask & 16) != 0);
			boolean expectedCanUse = mask == 0;
			helper.assertTrue(FoodUsePreview.canUseFood(gate) == expectedCanUse,
					"gate mask " + mask + " must have can_use=" + expectedCanUse);
			FoodUsePreview.Preview preview = FoodUsePreview.previewUse(
					backpack, 90.0, 100.0, 0.0, 0.0, 0.0, false, true, false, false, false, gate);
			if (expectedCanUse) {
				helper.assertTrue(preview.equals(legacy) && preview.consumed()
								&& preview.backpackIndex() == 0
								&& close(preview.healAmount(), 5.0)
								&& preview.application().applied()
								&& close(preview.application().hp(), 95.0)
								&& preview.displayedPercent() == 5,
						"all-false gate must preserve the legacy preview and consume/heal 5");
			} else {
				helper.assertTrue(!preview.consumed() && preview.backpackIndex() == -1
								&& close(preview.healAmount(), 0.0)
								&& !preview.application().applied()
								&& close(preview.application().hp(), 90.0)
								&& preview.displayedPercent() == 0,
						"gate mask " + mask + " must reject without healing or consuming");
				helper.assertTrue(backpack.equals(before),
						"gate mask " + mask + " must not remove or alter a backpack item");
			}
		}
		expectRejected(helper, "gate must not be null", () -> FoodUsePreview.canUseFood(null));
		helper.succeed();
	}

	private static void expectRejected(GameTestHelper helper, String needle, Runnable action) {
		boolean rejected = false;
		String message = "";
		try {
			action.run();
		} catch (IllegalArgumentException expectedFailure) {
			rejected = true;
			message = expectedFailure.getMessage() == null ? "" : expectedFailure.getMessage();
		}
		helper.assertTrue(rejected, "invalid preview input must be rejected: " + needle);
		helper.assertTrue(message.contains(needle),
				"rejection should mention '" + needle + "', got: " + message);
	}

	private static boolean close(double actual, double expected) {
		return Math.abs(actual - expected) < 1e-9;
	}
}
