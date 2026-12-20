package dev.g2xmc.command;

import dev.g2xmc.equipment.EquipmentAffix;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RecycleAmount;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** D140: fixed /g2 kit supply writes GOOD quality to all four anchors and keeps the jacket VIT affix. */
public final class G2KitGameTest {
	private static ItemStack find(ServerPlayer player, Item item) {
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.is(item)) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	private static void expectQuality(GameTestHelper helper, ServerPlayer player, Item item, String name) {
		ItemStack stack = find(player, item);
		helper.assertTrue(!stack.isEmpty(), name + " must be present in the kit");
		helper.assertTrue(EquipmentQuality.of(stack).orElse(null) == EquipmentQuality.GOOD,
				name + " must carry the GOOD kit quality, got " + EquipmentQuality.of(stack));
	}

	private static void expectNoAffix(GameTestHelper helper, ServerPlayer player, Item item, String name) {
		ItemStack stack = find(player, item);
		helper.assertTrue(!stack.isEmpty(), name + " must be present in the kit");
		helper.assertTrue(EquipmentAffix.of(stack).isEmpty(),
				name + " must not gain an affix from the kit, got " + EquipmentAffix.of(stack));
	}

	@GameTest(maxTicks = 40)
	public void kitGivesAllAnchorsGoodQualityAndKeepsJacketAffix(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		Profiles.get(player).scrap = 0;
		try {
			G2Commands.grantKit(player);
			expectQuality(helper, player, G2Items.FIELD_JACKET, "field jacket");
			expectQuality(helper, player, G2Items.FIELD_PANTS, "field pants");
			expectQuality(helper, player, G2Items.FIELD_BOOTS, "field boots");
			expectQuality(helper, player, G2Items.LUCKY_CHARM, "lucky charm");
			ItemStack jacket = find(player, G2Items.FIELD_JACKET);
			helper.assertTrue(EquipmentAffix.of(jacket).map(EquipmentAffix::vitality).orElse(-1) == 2,
					"the kit jacket must retain its fixed VIT +2 affix");
			expectNoAffix(helper, player, G2Items.FIELD_PANTS, "field pants");
			expectNoAffix(helper, player, G2Items.FIELD_BOOTS, "field boots");
			expectNoAffix(helper, player, G2Items.LUCKY_CHARM, "lucky charm");
			ItemStack recyclable = find(player, G2Items.AMMO_RECYCLABLE);
			helper.assertTrue(!recyclable.isEmpty() && recyclable.getCount() == 3,
					"the kit must contain the three-item recyclable fixture stack");
			helper.assertTrue(RecycleAmount.of(recyclable) == 5L,
					"the kit recycle fixture must carry recycle amount 5");
			ItemStack zeroControl = find(player, G2Items.JUNK_VALUABLE);
			helper.assertTrue(!zeroControl.isEmpty() && zeroControl.getCount() == 2
							&& RecycleAmount.of(zeroControl) == 0L,
					"the kit must contain the unmarked zero-recycle control stack");
			helper.assertTrue(Profiles.get(player).scrap == 64L,
					"the kit must still credit its fixed 64 scrap");
			helper.succeed();
		} finally {
			player.getInventory().clearContent();
			Profiles.get(player).scrap = 0;
		}
	}
}
