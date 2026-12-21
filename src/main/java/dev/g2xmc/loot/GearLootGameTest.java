package dev.g2xmc.loot;

import java.util.List;

import dev.g2xmc.data.FormalQualityWeights;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** WP4 B5: fixed-seed quality loot, level gates and real equipment components. */
public final class GearLootGameTest {
	@GameTest(maxTicks = 100)
	public void rollIsDeterministicAndBuildsRealEquipment(GameTestHelper helper) {
		long seed = 12345L;
		for (String cohort : List.of("small", "normal", "big", "chest")) {
			List<ItemStack> first = GearLoot.roll(cohort, 50, seed);
			List<ItemStack> second = GearLoot.roll(cohort, 50, seed);
			helper.assertTrue(first.size() == second.size(),
					cohort + " must return the same stack count for a fixed seed");
			if ("big".equals(cohort)) {
				helper.assertTrue(!first.isEmpty() && first.size() <= 18,
						"big cohort must roll 1..18 items, got " + first.size());
			}
			for (int index = 0; index < first.size(); index++) {
				ItemStack one = first.get(index);
				ItemStack two = second.get(index);
				String context = cohort + " seed " + seed + " item " + index;
				EquipmentQuality quality = assertRealEquipment(helper, one, 50, context);
				assertRealEquipment(helper, two, 50, context + " duplicate");
				helper.assertTrue(one.is(two.getItem()) && one.getCount() == two.getCount()
								&& ItemStack.isSameItemSameComponents(one, two),
						context + " must be identical for the same seed");
				helper.assertTrue(EquipmentQuality.of(two).orElse(null) == quality,
						context + " duplicate must keep the same quality");
			}
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void rollHonoursLevelGatesAndRenormalisesWeights(GameTestHelper helper) {
		int[] levels = {0, 5, 10, 20, 35, 50};
		for (int level : levels) {
			for (long seed = 0; seed < 8; seed++) {
				List<ItemStack> stacks = GearLoot.roll("big", level, seed);
				helper.assertTrue(!stacks.isEmpty(),
						"big cohort must always drop at level " + level + " seed " + seed);
				for (int index = 0; index < stacks.size(); index++) {
					assertRealEquipment(helper, stacks.get(index), level,
							"level " + level + " seed " + seed + " item " + index);
				}
			}
		}

		FormalQualityWeights weights = FormalQualityWeights.current();
		double badWeight = weights.weight(EquipmentQuality.BAD).weight();
		double normalWeight = weights.weight(EquipmentQuality.NORMAL).weight();
		double expectedNormalShare = normalWeight / (badWeight + normalWeight);
		int total = 0;
		int normal = 0;
		for (long seed = 0; seed < 64; seed++) {
			for (ItemStack stack : GearLoot.roll("big", 5, seed)) {
				EquipmentQuality quality = EquipmentQuality.of(stack).orElse(null);
				helper.assertTrue(quality == EquipmentQuality.BAD || quality == EquipmentQuality.NORMAL,
						"level 5 must only unlock bad/normal, got " + quality);
				total++;
				if (quality == EquipmentQuality.NORMAL) {
					normal++;
				}
			}
		}
		helper.assertTrue(total >= 256,
				"64 big rolls must produce enough items for the weight check, got " + total);
		double share = (double) normal / total;
		helper.assertTrue(Math.abs(share - expectedNormalShare) < 0.12,
				"level 5 normal share must reflect renormalised decoded weights "
						+ expectedNormalShare + ", got " + share + " over " + total);
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void cohortsKeepJointBoundsAndChestRate(GameTestHelper helper) {
		int smallDrops = 0;
		int chestDrops = 0;
		for (long seed = 0; seed < 64; seed++) {
			List<ItemStack> small = GearLoot.roll("small", 50, seed);
			helper.assertTrue(small.size() <= 4,
					"small cohort must stay within 4 items, got " + small.size());
			if (!small.isEmpty()) {
				smallDrops++;
			}
			List<ItemStack> normal = GearLoot.roll("normal", 50, seed);
			helper.assertTrue(normal.size() <= 6,
					"normal cohort must stay within 6 items, got " + normal.size());
			List<ItemStack> big = GearLoot.roll("big", 50, seed);
			helper.assertTrue(big.size() >= 1 && big.size() <= 18,
					"big cohort must stay within 1..18 items, got " + big.size());
			List<ItemStack> chest = GearLoot.roll("chest", 50, seed);
			helper.assertTrue(chest.size() <= 2,
					"chest must stay within 2 items, got " + chest.size());
			if (!chest.isEmpty()) {
				chestDrops++;
			}
		}
		helper.assertTrue(smallDrops > 0,
				"small cohort must drop for at least one fixed seed, got none");
		helper.assertTrue(chestDrops > 8 && chestDrops < 56,
				"chest 50% rate over fixed seeds must stay near half, got " + chestDrops + "/64");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void rollRejectsUnsupportedCohorts(GameTestHelper helper) {
		String[] invalid = {null, "", "elite", "boss", "disabled", "SMALL", "chests/field_site"};
		for (String cohort : invalid) {
			boolean rejected = false;
			try {
				GearLoot.roll(cohort, 0, 1L);
			} catch (IllegalArgumentException expectedFailure) {
				rejected = true;
			}
			helper.assertTrue(rejected, "cohort '" + cohort + "' must be rejected");
		}
		boolean negativeRejected = false;
		try {
			GearLoot.roll("chest", -1, 1L);
		} catch (IllegalArgumentException expectedFailure) {
			negativeRejected = true;
		}
		helper.assertTrue(negativeRejected, "negative player level must be rejected");
		helper.succeed();
	}

	private static EquipmentQuality assertRealEquipment(GameTestHelper helper, ItemStack stack,
			int playerLevel, String context) {
		helper.assertFalse(stack.isEmpty(), context + " must not be empty");
		helper.assertTrue(stack.getCount() == 1, context + " must be a single equipment item");
		int globalId = G2Items.catalogueId(stack.getItem());
		helper.assertTrue(globalId >= 1 && globalId <= 666,
				context + " must be a formal catalogue item, got global id " + globalId);
		Item expectedItem = G2Items.catalogueItem(globalId);
		helper.assertTrue(expectedItem != null && stack.is(expectedItem),
				context + " must use the registered item for global id " + globalId);
		ItemDefinitions.Entry definition = GameplayData.items().get(globalId);
		helper.assertTrue(definition != null && "equipment".equals(definition.section()),
				context + " global id " + globalId + " must be equipment");
		EquipmentQuality expected = EquipmentQuality.byCode(definition.quality() - 1);
		EquipmentQuality actual = EquipmentQuality.of(stack).orElse(null);
		helper.assertTrue(expected != null && actual == expected,
				context + " quality component must match item tier "
						+ definition.quality() + ", got " + actual);
		helper.assertTrue(stack.get(G2Components.QUALITY) == expected,
				context + " must carry the equipment quality component");
		helper.assertTrue(actual != null && isUnlocked(playerLevel, actual),
				context + " quality " + actual + " must be unlocked at level " + playerLevel);
		return actual;
	}

	private static boolean isUnlocked(int playerLevel, EquipmentQuality quality) {
		return switch (quality) {
			case BAD -> playerLevel >= 0;
			case NORMAL -> playerLevel >= 5;
			case GOOD -> playerLevel >= 10;
			case VERY_GOOD -> playerLevel >= 20;
			case EPIC -> playerLevel >= 35;
			case FORGET -> playerLevel >= 50;
		};
	}
}
