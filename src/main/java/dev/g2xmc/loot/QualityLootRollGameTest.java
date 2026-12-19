package dev.g2xmc.loot;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.g2xmc.data.FormalQualityWeights;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;

/** D141: deterministic seeded items plus quality component on each rolled stack. */
public final class QualityLootRollGameTest {
	@GameTest(maxTicks = 40)
	public void qualityLootRollIsDeterministicAndTagsStacks(GameTestHelper helper) {
		SeededLootTable.Table table = new SeededLootTable.Table("test_quality_loot_fixture",
				List.of(new SeededLootTable.Entry(G2Items.JUNK_VALUABLE, 1, 1, 1),
						new SeededLootTable.Entry(G2Items.AMMO_RECYCLABLE, 1, 2, 2)));
		FormalQualityWeights weights = FormalQualityWeights.current();
		List<QualityLootRoll.Rolled> first = QualityLootRoll.roll(table, 12345L, 32, weights);
		List<QualityLootRoll.Rolled> second = QualityLootRoll.roll(table, 12345L, 32, weights);
		List<ItemStack> baseline = SeededLootTable.roll(table, 12345L, 32);

		helper.assertTrue(first.size() == 32 && second.size() == 32,
				"32 rolls must produce 32 rolled stacks");
		Set<EquipmentQuality> qualities = new HashSet<>();
		for (int i = 0; i < first.size(); i++) {
			QualityLootRoll.Rolled one = first.get(i);
			QualityLootRoll.Rolled two = second.get(i);
			ItemStack expected = baseline.get(i);
			helper.assertTrue(one.stack().is(expected.getItem())
							&& one.stack().getCount() == expected.getCount(),
					"roll " + i + " must keep the baseline item and count");
			helper.assertTrue(EquipmentQuality.of(one.stack()).orElse(null) == one.quality(),
					"roll " + i + " must carry its recorded quality component");
			helper.assertTrue(two.stack().is(one.stack().getItem())
							&& two.stack().getCount() == one.stack().getCount()
							&& two.quality() == one.quality(),
					"roll " + i + " must be identical for the same seed");
			helper.assertTrue(EquipmentQuality.of(two.stack()).orElse(null) == two.quality(),
					"roll " + i + " duplicate stack must carry its recorded quality component");
			qualities.add(one.quality());
		}
		helper.assertTrue(qualities.size() >= 2,
				"32 fixed-seed rolls must cover more than one quality tier, got " + qualities);
		helper.assertTrue(QualityLootRoll.roll(table, 12345L, 0, weights).isEmpty(),
				"zero rolls must return an empty list");
		boolean rejected = false;
		try {
			QualityLootRoll.roll(table, 12345L, -1, weights);
		} catch (IllegalArgumentException expectedFailure) {
			rejected = true;
		}
		helper.assertTrue(rejected, "negative rolls must be rejected");
		boolean rejectedEmpty = false;
		try {
			new QualityLootRoll.Rolled(ItemStack.EMPTY, EquipmentQuality.GOOD);
		} catch (IllegalArgumentException expectedFailure) {
			rejectedEmpty = true;
		}
		helper.assertTrue(rejectedEmpty, "an empty rolled stack must be rejected");
		helper.succeed();
	}
}
