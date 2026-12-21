package dev.g2xmc.equipment;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class PlateRepairGameTest {
	private static final int ARMOR_ID = 302;
	private static final long PRICE = 10L;

	@GameTest(maxTicks = 40)
	public void chargesThenRepairsOnlyWornChestAndPreservesEveryOtherComponent(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack chest = ornateDamaged(helper, 0.25);
		ItemStack expected = chest.copy();
		expected.remove(G2Components.ARMOR_PLATE);

		ItemStack head = damagedFormal(helper, 0.25);
		ItemStack headBefore = head.copy();
		ItemStack bag = damagedFormal(helper, 0.25);
		ItemStack bagBefore = bag.copy();
		ItemStack offhand = damagedFormal(helper, 0.25);
		ItemStack offhandBefore = offhand.copy();

		player.setItemSlot(EquipmentSlot.CHEST, chest);
		player.setItemSlot(EquipmentSlot.HEAD, head);
		player.getInventory().setItem(0, bag);
		player.setItemSlot(EquipmentSlot.OFFHAND, offhand);

		PlayerProfile profile = Profiles.get(player);
		profile.credits = PRICE + 7L;

		PlateRepair.Result result = PlateRepair.repair(player, PRICE);
		helper.assertTrue(result.repaired() && result.status() == PlateRepair.Status.REPAIRED,
				"a damaged worn formal chest must be repaired, was " + result);
		helper.assertTrue(result.chargedCredits() == PRICE,
				"the exact configured price must be charged");
		helper.assertTrue(result.repairedAmount() > 0.0,
				"the result must report the restored plate capacity");
		helper.assertTrue(Economy.get(profile, EconomyRules.Currency.CREDITS) == 7L,
				"only the exact price may be deducted from credits");
		helper.assertFalse(player.getItemBySlot(EquipmentSlot.CHEST)
				.has(G2Components.ARMOR_PLATE),
				"repair must restore the absent-is-full armour state");
		helper.assertTrue(ItemStack.isSameItemSameComponents(expected,
				player.getItemBySlot(EquipmentSlot.CHEST)),
				"repair must preserve every non-armour component");
		helper.assertTrue(ItemStack.isSameItemSameComponents(headBefore,
				player.getItemBySlot(EquipmentSlot.HEAD)),
				"the head stack must not be repaired or changed");
		helper.assertTrue(ItemStack.isSameItemSameComponents(bagBefore,
				player.getInventory().getItem(0)),
				"an inventory stack must not be repaired or changed");
		helper.assertTrue(ItemStack.isSameItemSameComponents(offhandBefore,
				player.getItemBySlot(EquipmentSlot.OFFHAND)),
				"the offhand stack must not be repaired or changed");

		PlateRepair.Result second = PlateRepair.repair(player, PRICE);
		helper.assertTrue(second.status() == PlateRepair.Status.NOT_DAMAGED,
				"an already full chest piece must be rejected");
		helper.assertTrue(second.chargedCredits() == 0L,
				"a full chest piece must not charge credits");
		helper.assertTrue(Economy.get(profile, EconomyRules.Currency.CREDITS) == 7L,
				"a rejected full repair must not change the balance");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void noArmorIneligibleAndFullRepairsDoNotChargeOrMutate(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		PlayerProfile profile = Profiles.get(player);
		profile.credits = 50L;

		PlateRepair.Result none = PlateRepair.repair(player, PRICE);
		helper.assertTrue(none.status() == PlateRepair.Status.NOT_ELIGIBLE,
				"an empty chest slot must be rejected");
		helper.assertTrue(none.chargedCredits() == 0L,
				"no armour must not charge credits");
		helper.assertTrue(Economy.get(profile, EconomyRules.Currency.CREDITS) == 50L,
				"no armour must not change the balance");
		helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).isEmpty(),
				"no armour must leave the chest slot empty");

		ItemStack headOnly = damagedFormal(helper, 0.5);
		ItemStack headBefore = headOnly.copy();
		player.setItemSlot(EquipmentSlot.HEAD, headOnly);
		PlateRepair.Result wrongSlot = PlateRepair.repair(player, PRICE);
		helper.assertTrue(wrongSlot.status() == PlateRepair.Status.NOT_ELIGIBLE,
				"a damaged head stack must not qualify as worn chest armour");
		helper.assertTrue(Economy.get(profile, EconomyRules.Currency.CREDITS) == 50L,
				"an ineligible slot must not change the balance");
		helper.assertTrue(ItemStack.isSameItemSameComponents(headBefore,
				player.getItemBySlot(EquipmentSlot.HEAD)),
				"an ineligible head stack must remain unchanged");

		player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		ItemStack stacked = damagedFormal(helper, 0.5);
		stacked.setCount(2);
		ItemStack stackedBefore = stacked.copy();
		player.setItemSlot(EquipmentSlot.CHEST, stacked);
		PlateRepair.Result stackCount = PlateRepair.repair(player, PRICE);
		helper.assertTrue(stackCount.status() == PlateRepair.Status.NOT_ELIGIBLE,
				"a multi-item stack must not qualify as single formal armour");
		helper.assertTrue(Economy.get(profile, EconomyRules.Currency.CREDITS) == 50L,
				"an ineligible stack count must not change the balance");
		helper.assertTrue(ItemStack.isSameItemSameComponents(stackedBefore,
				player.getItemBySlot(EquipmentSlot.CHEST)),
				"an ineligible stack must remain unchanged");

		ItemStack full = formal(helper);
		ItemStack fullBefore = full.copy();
		player.setItemSlot(EquipmentSlot.CHEST, full);
		PlateRepair.Result fullResult = PlateRepair.repair(player, PRICE);
		helper.assertTrue(fullResult.status() == PlateRepair.Status.NOT_DAMAGED,
				"a full formal chest must be rejected");
		helper.assertTrue(fullResult.chargedCredits() == 0L,
				"a full formal chest must not charge credits");
		helper.assertTrue(Economy.get(profile, EconomyRules.Currency.CREDITS) == 50L,
				"a full formal chest must not change the balance");
		helper.assertTrue(ItemStack.isSameItemSameComponents(fullBefore,
				player.getItemBySlot(EquipmentSlot.CHEST)),
				"a full formal chest must remain unchanged");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void insufficientCreditsAndInvalidPriceAreSideEffectFree(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack chest = ornateDamaged(helper, 0.5);
		ItemStack before = chest.copy();
		player.setItemSlot(EquipmentSlot.CHEST, chest);

		PlayerProfile profile = Profiles.get(player);
		profile.credits = PRICE - 1L;

		PlateRepair.Result insufficient = PlateRepair.repair(player, PRICE);
		helper.assertTrue(insufficient.status() == PlateRepair.Status.INSUFFICIENT_CREDITS,
				"one credit short must be rejected");
		helper.assertTrue(insufficient.chargedCredits() == 0L,
				"an insufficient balance must not report a charge");
		helper.assertTrue(Economy.get(profile, EconomyRules.Currency.CREDITS) == PRICE - 1L,
				"an insufficient balance must remain unchanged");
		helper.assertTrue(ItemStack.isSameItemSameComponents(before,
				player.getItemBySlot(EquipmentSlot.CHEST)),
				"an insufficient balance must leave the damaged chest unchanged");

		profile.credits = 100L;
		PlateRepair.Result invalidPrice = PlateRepair.repair(player, -1L);
		helper.assertTrue(invalidPrice.status() == PlateRepair.Status.INVALID_PRICE,
				"a negative price must be rejected");
		helper.assertTrue(invalidPrice.chargedCredits() == 0L,
				"an invalid price must not report a charge");
		helper.assertTrue(Economy.get(profile, EconomyRules.Currency.CREDITS) == 100L,
				"an invalid price must not change the balance");
		helper.assertTrue(ItemStack.isSameItemSameComponents(before,
				player.getItemBySlot(EquipmentSlot.CHEST)),
				"an invalid price must leave the damaged chest unchanged");
		helper.succeed();
	}

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		for (EquipmentSlot slot : new EquipmentSlot[] {
				EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
				EquipmentSlot.FEET, EquipmentSlot.OFFHAND}) {
			player.setItemSlot(slot, ItemStack.EMPTY);
		}
		PlayerProfile profile = Profiles.get(player);
		profile.credits = 0L;
		return player;
	}

	private static ItemStack formal(GameTestHelper helper) {
		var item = G2Items.catalogueItem(ARMOR_ID);
		helper.assertTrue(item != null, "missing formal item " + ARMOR_ID);
		return new ItemStack(item);
	}

	private static ItemStack damagedFormal(GameTestHelper helper, double fraction) {
		ItemStack stack = formal(helper);
		double capacity = ArmorPlates.capacityFor(stack);
		helper.assertTrue(capacity > 0.0, "formal item must have positive armour capacity");
		stack.set(G2Components.ARMOR_PLATE,
				new ArmorPlateState(capacity, capacity * fraction));
		return stack;
	}

	private static ItemStack ornateDamaged(GameTestHelper helper, double fraction) {
		ItemStack stack = damagedFormal(helper, fraction);
		stack.set(G2Components.QUALITY, EquipmentQuality.EPIC);
		stack.set(G2Components.AFFIX, new EquipmentAffix(7));
		stack.set(DataComponents.CUSTOM_NAME, Component.literal("测试用正式护甲"));
		return stack;
	}
}
