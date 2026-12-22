package dev.g2xmc.loot;

import dev.g2xmc.data.FormalS08FoodTable;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

public final class BandageGameTest {
	private static ServerPlayer survivalPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	@GameTest(maxTicks = 60)
	public void use0667IsRegisteredAsBandageAndJunk1102StaysUntouched(GameTestHelper helper) {
		Item bandage = G2Items.catalogueItem(667);
		helper.assertTrue(bandage instanceof BandageItem,
				"global id 667 must be registered as BandageItem, got " + bandage);
		helper.assertTrue(G2Items.catalogueId(bandage) == 667,
				"667 reverse catalogue lookup must stay stable");
		helper.assertFalse(bandage instanceof S08FoodItem,
				"bandage must not be an S08 food");
		helper.assertFalse(FormalS08FoodTable.current().contains(667),
				"the S08 food table must keep excluding 667");

		ItemStack stack = new ItemStack(bandage);
		helper.assertTrue(stack.getMaxStackSize() == 64,
				"bandage must stack to 64, got " + stack.getMaxStackSize());
		helper.assertFalse(stack.has(DataComponents.FOOD),
				"bandage must not carry the FOOD component");
		helper.assertTrue(stack.get(DataComponents.CONSUMABLE) != null,
				"bandage must carry the CONSUMABLE component");
		helper.assertTrue(BandageItem.isBandage(stack),
				"BandageItem.isBandage must recognise the registered bandage");

		Item junk = G2Items.catalogueItem(1102);
		helper.assertTrue(junk != null && !(junk instanceof BandageItem),
				"misc_1102 must stay an ordinary item, got " + junk);
		ItemStack junkStack = new ItemStack(junk);
		helper.assertFalse(BandageItem.isBandage(junkStack),
				"misc_1102 must not be treated as a bandage");
		helper.assertFalse(junkStack.has(DataComponents.FOOD),
				"misc_1102 must not become food");
		helper.assertFalse(junkStack.has(DataComponents.CONSUMABLE),
				"misc_1102 must not become usable");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void bandageConsumesIn32TicksAndGrantsRegenerationWithoutFood(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		player.getFoodData().setFoodLevel(10);
		player.setHealth(10.0F);
		ItemStack stack = new ItemStack(G2Items.catalogueItem(667), 2);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);

		var consumable = stack.get(DataComponents.CONSUMABLE);
		helper.assertTrue(consumable != null && consumable.consumeTicks() == BandageItem.USE_DURATION_TICKS,
				"bandage must consume in 32 ticks, got "
						+ (consumable == null ? "no consumable" : consumable.consumeTicks()));
		helper.assertTrue(stack.getItem().use(player.level(), player, InteractionHand.MAIN_HAND)
						== InteractionResult.CONSUME,
				"bandage hand use must start the vanilla consumable use");
		helper.assertTrue(player.isUsingItem(),
				"bandage hand use must enter the vanilla using state");

		ItemStack result = stack.finishUsingItem(player.level(), player);
		helper.assertTrue(result.getCount() == 1,
				"one bandage must be consumed from a stack of two, got " + result.getCount());
		helper.assertTrue(result.is(G2Items.catalogueItem(667)),
				"finishing a bandage must keep the bandage item id");
		MobEffectInstance regeneration = player.getEffect(MobEffects.REGENERATION);
		helper.assertTrue(regeneration != null,
				"bandage must apply regeneration");
		helper.assertTrue(regeneration.getAmplifier() == 0,
				"bandage must apply regeneration I, got amplifier " + regeneration.getAmplifier());
		helper.assertTrue(regeneration.getDuration() == BandageItem.REGENERATION_DURATION_TICKS,
				"bandage must apply 100 ticks of regeneration, got " + regeneration.getDuration());
		helper.assertTrue(player.getHealth() == 10.0F,
				"bandage must not apply an instant heal, health was " + player.getHealth());
		helper.assertTrue(player.getFoodData().getFoodLevel() == 10,
				"bandage must not feed the player, food was " + player.getFoodData().getFoodLevel());
		player.stopUsingItem();
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void regenerationHealsTwoHitPointsOverItsDuration(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		player.getFoodData().setFoodLevel(6);
		player.setHealth(10.0F);
		ItemStack stack = new ItemStack(G2Items.catalogueItem(667), 2);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		stack.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
		stack.finishUsingItem(player.level(), player);
		player.stopUsingItem();
		MobEffectInstance regeneration = player.getEffect(MobEffects.REGENERATION);
		helper.assertTrue(regeneration != null, "precondition: bandage applied regeneration");
		helper.assertTrue(player.getHealth() == 10.0F,
				"precondition: bandage applied no instant heal, health was " + player.getHealth());
		for (int tick = 0; tick < BandageItem.REGENERATION_DURATION_TICKS; tick++) {
			regeneration.tickServer(player.level(), player, () -> {
			});
		}
		helper.assertTrue(player.getHealth() == 12.0F,
				"regeneration I over 100 ticks must heal 2 HP, health was " + player.getHealth());
		helper.succeed();
	}
}
