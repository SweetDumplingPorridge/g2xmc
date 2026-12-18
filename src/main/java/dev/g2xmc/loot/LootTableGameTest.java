package dev.g2xmc.loot;

import java.util.List;

import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;

/** D119: fixed-seed weighted loot table; no global/persisted counts in this slice. */
public final class LootTableGameTest {
	private static SeededLootTable.Table fixtureTable() {
		return new SeededLootTable.Table("test_fixture", List.of(
				new SeededLootTable.Entry(G2Items.AMMO_RECYCLABLE, 3, 1, 2),
				new SeededLootTable.Entry(G2Items.JUNK_VALUABLE, 1, 2, 2)));
	}

	private static String describe(List<ItemStack> stacks) {
		return stacks.stream()
				.map(stack -> stack.getItem().toString() + "x" + stack.getCount())
				.toList().toString();
	}

	@GameTest(maxTicks = 40)
	public void fixedSeedRollsAreRepeatableAcrossTableInstances(GameTestHelper helper) {
		long seed = 123456789L;
		List<ItemStack> first = SeededLootTable.roll(fixtureTable(), seed, 5);
		List<ItemStack> second = SeededLootTable.roll(fixtureTable(), seed, 5);
		helper.assertTrue(first.size() == 5, "five rolls must return five stacks");
		String expected = "[g2xmc:ammo_recyclablex2, g2xmc:ammo_recyclablex1, "
				+ "g2xmc:ammo_recyclablex1, g2xmc:junk_valuablex2, g2xmc:ammo_recyclablex2]";
		helper.assertTrue(expected.equals(describe(first)),
				"fixed seed 123456789 must produce the pinned vector " + expected
						+ ", was " + describe(first));
		helper.assertTrue(describe(first).equals(describe(second)),
				"same table content and seed must produce the same result across instances: "
						+ describe(first) + " vs " + describe(second));
		helper.assertTrue(first.get(0) != second.get(0),
				"each roll must return fresh caller-owned stacks, not a cached list");
		helper.assertTrue(SeededLootTable.roll(fixtureTable(), seed, 0).isEmpty(),
				"zero rolls must return an empty list");

		int seen = 0;
		for (ItemStack stack : first) {
			helper.assertTrue(stack.getCount() >= 1 && stack.getCount() <= 2,
					"the fixture count range must be respected, was " + describe(first));
			seen++;
		}
		helper.assertTrue(seen == 5, "all rolled stacks must be visited");

		boolean rejectedEmpty = false;
		try {
			new SeededLootTable.Table("empty", List.of());
		} catch (IllegalArgumentException expectedFailure) {
			rejectedEmpty = true;
		}
		helper.assertTrue(rejectedEmpty, "an empty table must be rejected");
		boolean rejectedWeight = false;
		try {
			new SeededLootTable.Entry(G2Items.JUNK_VALUABLE, 0, 1, 1);
		} catch (IllegalArgumentException expectedFailure) {
			rejectedWeight = true;
		}
		helper.assertTrue(rejectedWeight, "a zero weight must be rejected");
		boolean rejectedRange = false;
		try {
			new SeededLootTable.Entry(G2Items.JUNK_VALUABLE, 1, 2, 1);
		} catch (IllegalArgumentException expectedFailure) {
			rejectedRange = true;
		}
		helper.assertTrue(rejectedRange, "min count greater than max count must be rejected");
		boolean rejectedNegativeRolls = false;
		try {
			SeededLootTable.roll(fixtureTable(), seed, -1);
		} catch (IllegalArgumentException expectedFailure) {
			rejectedNegativeRolls = true;
		}
		helper.assertTrue(rejectedNegativeRolls, "negative rolls must be rejected");
		helper.succeed();
	}
}
