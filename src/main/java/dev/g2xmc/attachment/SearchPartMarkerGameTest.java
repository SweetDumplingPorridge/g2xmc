package dev.g2xmc.attachment;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class SearchPartMarkerGameTest {
	@GameTest(maxTicks = 20)
	public void fieldSiteRollsCarryTheSearchSourceMarker(GameTestHelper helper) {
		RandomSource random = RandomSource.create(424242L);
		AttachmentChestLoot.Config always = new AttachmentChestLoot.Config(1.0);
		for (int i = 0; i < 16; i++) {
			ItemStack stack = AttachmentChestLoot.roll(random, always);
			helper.assertFalse(stack.isEmpty(), "probability 1 must roll a part");
			helper.assertTrue(stack.has(DataComponents.CUSTOM_DATA),
					"a rolled part must carry a custom_data source marker");
			CustomData data = stack.get(DataComponents.CUSTOM_DATA);
			helper.assertTrue(data != null && data.copyTag().getBooleanOr("g2xmc_search", false),
					"a rolled part must be marked as a search find");
		}
		helper.assertTrue(
				AttachmentChestLoot.roll(RandomSource.create(7L), new AttachmentChestLoot.Config(0.0)).isEmpty(),
				"probability 0 must still return empty");
		helper.succeed();
	}
}
