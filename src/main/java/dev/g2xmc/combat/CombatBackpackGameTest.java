package dev.g2xmc.combat;

import dev.g2xmc.data.FormalS08FoodTable;
import dev.g2xmc.gametest.MockConnection;
import dev.g2xmc.loot.S08FoodItem;
import dev.g2xmc.net.CombatActionPayload;
import dev.g2xmc.player.EmergencySlot;
import dev.g2xmc.player.Profiles;

import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

public final class CombatBackpackGameTest {
	private static ServerPlayer prepare(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		WeaponSlots.setCombat(player, true);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(9, new ItemStack(Items.APPLE, 2));
		return player;
	}

	@GameTest(maxTicks = 60)
	public void allHealingFoodsWorkOutsideTheSpecialDropPool(GameTestHelper helper) {
		int count = 0;
		for (int id = 667; id <= 770; id++) {
			Item item = G2Items.catalogueItem(id);
			helper.assertTrue((item instanceof dev.g2xmc.loot.S08FoodItem) == (id >= 668), "food id " + id);
			if (FormalS08FoodTable.current().contains(id)) count++;
		}
		helper.assertTrue(count == 11 && !(G2Items.catalogueItem(1516) instanceof dev.g2xmc.loot.S08FoodItem),
				"only the original 11 can drop, evacuation service is not food");
		ServerPlayer p = prepare(helper);
		p.setHealth(10);
		Item food = G2Items.catalogueItem(669);
		ItemStack stack = new ItemStack(food, 2);
		p.getInventory().setItem(9, stack);
		helper.assertTrue(CombatBackpackMenu.openFor(p), "open backpack");
		var menu = (CombatBackpackMenu) p.containerMenu;
		helper.assertTrue(menu.acceptEat(p, menu.eatRequest(9)), "start ordinary food");
		for (int i = 0; i < 40; i++) CombatEating.tick(p);
		helper.assertTrue(p.getInventory().getItem(9).getCount() == 1 && Math.abs(p.getHealth()-11) < .001,
				"ordinary food consumed once with the original heal");
		p.containerMenu = p.inventoryMenu;
		WeaponSlots.setCombat(p, false);
		var hand = new ItemStack(food, 2);
		p.setItemInHand(InteractionHand.MAIN_HAND, hand);
		food.use(p.level(), p, InteractionHand.MAIN_HAND);
		p.stopUsingItem();
		hand.finishUsingItem(p.level(), p);
		helper.assertTrue(hand.getCount() == 2 && Math.abs(p.getHealth()-11) < .001, "cancelled food preserved");
		food.use(p.level(), p, InteractionHand.MAIN_HAND);
		var result = hand.finishUsingItem(p.level(), p);
		helper.assertTrue(result.getCount() == 1 && Math.abs(p.getHealth()-12) < .001, "hand completion");
		p.stopUsingItem();
		helper.succeed();
	}

	private static Item s08Food() {
		return G2Items.catalogueItem(FormalS08FoodTable.EXPECTED_GLOBAL_IDS.get(0));
	}

	@GameTest(maxTicks = 60)
	public void realMenuIsReadOnlyAndCloseCancels(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		helper.assertTrue(CombatBackpackMenu.openFor(player), "Fabric menu must open");
		var menu = (CombatBackpackMenu) player.containerMenu;
		helper.assertTrue(menu.getSlot(9).getItem() == player.getInventory().getItem(9), "must bind actual slot");
		menu.clicked(9, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(menu.getCarried().isEmpty() && player.getInventory().getItem(9).getCount() == 2,
				"click must not transfer");
		helper.assertTrue(menu.acceptEat(player, menu.eatRequest(9)), "valid eat should begin");
		var progress = CombatEating.progress(player);
		helper.assertTrue(progress != null && progress.slot() == 9 && progress.remaining() > 0,
				"existing D84 progress must address the active server slot");
		player.closeContainer();
		helper.assertFalse(CombatEating.isEating(player), "menu removal must cancel immediately");
		for (int i = 0; i < 40; i++) CombatEating.tick(player);
		helper.assertTrue(player.getInventory().getItem(9).getCount() == 2 && player.getFoodData().getFoodLevel() == 10,
				"cancellation cannot eat or feed");
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void recycledContainerIdDoesNotRecycleItsEatSession(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		var previous = CombatBackpackMenu.forServer(9, player);
		var request = previous.eatRequest(9);
		var current = CombatBackpackMenu.forServer(9, player);
		player.containerMenu = current;
		helper.assertFalse(current.acceptEat(player, request), "an old menu request cannot target a recycled ID");
		var fresh = current.eatRequest(9);
		helper.assertTrue(current.acceptEat(player, fresh), "current menu's request should start");
		previous.removed(player);
		helper.assertTrue(CombatEating.isEating(player), "late removal of another menu must not cancel current request");
		for (int i = 0; i < 40; i++) CombatEating.tick(player);
		helper.assertTrue(player.getInventory().getItem(9).getCount() == 1 && player.getFoodData().getFoodLevel() > 10,
				"exactly one real item should be consumed");
		helper.assertFalse(current.acceptEat(player, fresh), "a menu must not repeat a completed request");
		player.containerMenu = player.inventoryMenu;
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void s08FoodHandUseConsumesOneAndHealsFivePercent(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		player.setHealth(10.0F);
		Item food = s08Food();
		ItemStack stack = new ItemStack(food, 2);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);

		helper.assertTrue(food.use(player.level(), player, InteractionHand.MAIN_HAND) == InteractionResult.CONSUME,
				"S08 food must start the vanilla use animation");
		helper.assertTrue(player.isUsingItem(), "S08 food must enter the vanilla using state");

		ItemStack result = stack.finishUsingItem(player.level(), player);
		helper.assertTrue(result.getCount() == 1, "one S08 food must be consumed from a stack of two");
		helper.assertTrue(Math.abs(player.getHealth() - 11.0F) < 1.0E-4F,
				"5% of 20 max HP must heal 1, got " + player.getHealth());
		player.stopUsingItem();
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void s08FoodHandHealClampsAtMaxHealth(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		player.setHealth(19.5F);
		Item food = s08Food();
		ItemStack stack = new ItemStack(food, 2);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);

		helper.assertTrue(food.use(player.level(), player, InteractionHand.MAIN_HAND) == InteractionResult.CONSUME,
				"S08 food must start");
		stack.finishUsingItem(player.level(), player);
		helper.assertTrue(Math.abs(player.getHealth() - 20.0F) < 1.0E-4F,
				"heal must clamp to max HP, got " + player.getHealth());
		player.stopUsingItem();
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void s08FoodSpecialTalentHealsSevenPercent(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		Profiles.get(player).active = "nue";
		Profiles.get(player).current().talents.put(S08FoodItem.SPECIAL_FOOD_TALENT, 1);
		dev.g2xmc.skill.SkillProgression.unlock(player, "nue_active");
		dev.g2xmc.skill.SkillTargetingGameTest.faceOpenLane(helper, player);
		helper.assertTrue(dev.g2xmc.skill.SkillExecutor.cast(player, "nue_active"), "cast before eating");
		long before = dev.g2xmc.skill.SkillExecutor.remaining(player, "nue_active");
		helper.assertTrue(before > 2, "precondition: veil is on cooldown");
		player.setHealth(10.0F);
		Item food = s08Food();
		ItemStack stack = new ItemStack(food, 2);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);

		helper.assertTrue(food.use(player.level(), player, InteractionHand.MAIN_HAND) == InteractionResult.CONSUME,
				"S08 food must start with special_003");
		stack.finishUsingItem(player.level(), player);
		helper.assertTrue(Math.abs(player.getHealth() - 11.4F) < 1.0E-4F,
				"special_003 must use 7% of 20 max HP, got " + player.getHealth());
		helper.assertTrue(dev.g2xmc.skill.SkillExecutor.remaining(player, "nue_active") == before - 10,
				"finishing one S08 food must take 1% off the 1000-tick veil exactly once");
		player.stopUsingItem();
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void s08FoodBackpackConsumesOneAndHealsFivePercent(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		player.setHealth(10.0F);
		player.getInventory().setItem(9, new ItemStack(s08Food(), 2));
		helper.assertTrue(CombatBackpackMenu.openFor(player), "Fabric menu must open");
		var menu = (CombatBackpackMenu) player.containerMenu;
		helper.assertTrue(menu.acceptEat(player, menu.eatRequest(9)), "S08 backpack eat should start");

		for (int i = 0; i < 40 && CombatEating.remainingTicks(player) > 1; i++) CombatEating.tick(player);
		helper.assertTrue(CombatEating.remainingTicks(player) == 1, "one tick still pending");
		ItemStack pending = player.getInventory().getItem(9);
		pending.finishUsingItem(player.level(), player);
		helper.assertTrue(pending.getCount() == 2 && player.getHealth() == 10.0F,
				"a pending session must not authorize an early finish");
		CombatEating.tick(player);

		helper.assertTrue(player.getInventory().getItem(9).getCount() == 1,
				"one S08 food must be consumed from the authoritative stack");
		helper.assertTrue(Math.abs(player.getHealth() - 11.0F) < 1.0E-4F,
				"backpack S08 food must heal 5%, got " + player.getHealth());
		player.containerMenu = player.inventoryMenu;
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void s08InstantBackpackFoodUsesTrackedSource(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		player.setHealth(10.0F);
		ItemStack stack = new ItemStack(s08Food(), 2);
		stack.set(net.minecraft.core.component.DataComponents.CONSUMABLE,
				net.minecraft.world.item.component.Consumable.builder().consumeSeconds(0.0F).build());
		player.getInventory().setItem(9, stack);
		helper.assertTrue(CombatBackpackMenu.openFor(player), "Fabric menu must open");
		var menu = (CombatBackpackMenu) player.containerMenu;
		helper.assertTrue(menu.acceptEat(player, menu.eatRequest(9)), "instant S08 use");
		helper.assertTrue(!CombatEating.isEating(player) && player.getInventory().getItem(9).getCount() == 1
				&& Math.abs(player.getHealth() - 11.0F) < 1.0E-4F, "instant finish must apply exactly once");
		player.containerMenu = player.inventoryMenu;
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void s08FoodHandUseRejectsUnavailableStates(GameTestHelper helper) {
		Item food = s08Food();

		ServerPlayer dead = prepare(helper);
		dead.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(food, 2));
		dead.setHealth(0.0F);
		helper.assertTrue(food.use(dead.level(), dead, InteractionHand.MAIN_HAND) == InteractionResult.FAIL,
				"dead player must not start S08 hand use");

		ServerPlayer downed = prepare(helper);
		downed.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(food, 2));
		helper.assertTrue(Downed.enter(downed), "precondition: player must enter downed state");
		helper.assertTrue(food.use(downed.level(), downed, InteractionHand.MAIN_HAND) == InteractionResult.FAIL,
				"downed player must not start S08 hand use");
		Downed.clear(downed.getUUID());
		Downed.unrestrict(downed);

		// The in-level helper overrides gameMode() to always return CREATIVE.
		ServerPlayer spectator = (ServerPlayer) helper.makeMockServerPlayer(GameType.SPECTATOR);
		helper.assertTrue(spectator.isSpectator(), "precondition: the spectator fixture is in spectator mode");
		spectator.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(food, 2));
		helper.assertTrue(food.use(spectator.level(), spectator, InteractionHand.MAIN_HAND) == InteractionResult.FAIL,
				"spectator must not start S08 hand use");

		ServerPlayer busy = prepare(helper);
		busy.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
		busy.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(food, 2));
		busy.startUsingItem(InteractionHand.MAIN_HAND);
		helper.assertTrue(busy.isUsingItem(), "precondition: the other hand is using an item");
		helper.assertTrue(food.use(busy.level(), busy, InteractionHand.OFF_HAND) == InteractionResult.FAIL,
				"another item in use must block S08 hand use");
		busy.stopUsingItem();

		WeaponSlots.setCombat(dead, false);
		WeaponSlots.setCombat(downed, false);
		WeaponSlots.setCombat(busy, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void s08FoodCannotFinishAfterUseWasCancelled(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		ItemStack stack = new ItemStack(s08Food(), 2);
		player.setHealth(10.0F);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		s08Food().use(player.level(), player, InteractionHand.MAIN_HAND);
		helper.assertTrue(player.isUsingItem(), "precondition: hand use started");
		player.stopUsingItem();
		stack.finishUsingItem(player.level(), player);
		helper.assertTrue(player.getHealth() == 10.0F && stack.getCount() == 2,
				"cancelled hand use is not a completed backpack session");
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void s08FoodHandUseRejectsMidUseReplacement(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		player.setHealth(10.0F);
		Item food = s08Food();
		ItemStack stack = new ItemStack(food, 2);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		helper.assertTrue(food.use(player.level(), player, InteractionHand.MAIN_HAND) == InteractionResult.CONSUME,
				"S08 food must start");

		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 1));
		ItemStack result = stack.finishUsingItem(player.level(), player);

		helper.assertTrue(result.getCount() == 2, "replaced mid-use stack must not be consumed");
		helper.assertTrue(Math.abs(player.getHealth() - 10.0F) < 1.0E-4F,
				"replaced mid-use stack must not heal, got " + player.getHealth());
		helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.APPLE),
				"replacement item must stay in the hand");
		player.stopUsingItem();
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void s08FoodBackpackRejectsReplacementBusyHandAndDowned(GameTestHelper helper) {
		Item food = s08Food();

		ServerPlayer replaced = prepare(helper);
		replaced.setHealth(10.0F);
		replaced.getInventory().setItem(9, new ItemStack(food, 2));
		helper.assertTrue(CombatBackpackMenu.openFor(replaced), "Fabric menu must open");
		var replacedMenu = (CombatBackpackMenu) replaced.containerMenu;
		helper.assertTrue(replacedMenu.acceptEat(replaced, replacedMenu.eatRequest(9)), "eat should start");
		replaced.getInventory().setItem(9, new ItemStack(Items.APPLE, 1));
		for (int i = 0; i < 40; i++) CombatEating.tick(replaced);
		helper.assertTrue(replaced.getInventory().getItem(9).is(Items.APPLE)
						&& replaced.getInventory().getItem(9).getCount() == 1,
				"replaced backpack slot must not be eaten");
		helper.assertTrue(Math.abs(replaced.getHealth() - 10.0F) < 1.0E-4F,
				"replaced backpack slot must not heal");
		replaced.containerMenu = replaced.inventoryMenu;
		WeaponSlots.setCombat(replaced, false);

		ServerPlayer busy = prepare(helper);
		busy.setHealth(10.0F);
		busy.getInventory().setItem(9, new ItemStack(food, 2));
		helper.assertTrue(CombatBackpackMenu.openFor(busy), "Fabric menu must open");
		var busyMenu = (CombatBackpackMenu) busy.containerMenu;
		helper.assertTrue(busyMenu.acceptEat(busy, busyMenu.eatRequest(9)), "eat should start");
		busy.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
		busy.startUsingItem(InteractionHand.MAIN_HAND);
		for (int i = 0; i < 40; i++) CombatEating.tick(busy);
		helper.assertTrue(busy.getInventory().getItem(9).getCount() == 2,
				"backpack completion must not run while the hand uses another item");
		helper.assertTrue(Math.abs(busy.getHealth() - 10.0F) < 1.0E-4F,
				"busy hand must not heal from the backpack");
		busy.stopUsingItem();
		busy.containerMenu = busy.inventoryMenu;
		WeaponSlots.setCombat(busy, false);

		ServerPlayer downed = prepare(helper);
		downed.getInventory().setItem(9, new ItemStack(food, 2));
		helper.assertTrue(CombatBackpackMenu.openFor(downed), "Fabric menu must open");
		var downedMenu = (CombatBackpackMenu) downed.containerMenu;
		helper.assertTrue(downedMenu.acceptEat(downed, downedMenu.eatRequest(9)), "eat should start");
		helper.assertTrue(Downed.enter(downed), "precondition: player must enter downed state");
		for (int i = 0; i < 40; i++) CombatEating.tick(downed);
		helper.assertTrue(downed.getInventory().getItem(9).getCount() == 2,
				"downed player must not consume the backpack item");
		helper.assertFalse(CombatEating.isEating(downed), "downed must end the backpack eat");
		Downed.clear(downed.getUUID());
		Downed.unrestrict(downed);
		downed.containerMenu = downed.inventoryMenu;
		WeaponSlots.setCombat(downed, false);

		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void automaticSupportTalentBoostsActualFoodAndTooltip(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		try {
			var state = Profiles.get(player).current();
			state.talents.put("support_123", 1);
			player.setHealth(10);
			ItemStack stack = new ItemStack(s08Food(), 2);
			player.setItemInHand(InteractionHand.MAIN_HAND, stack);
			helper.assertTrue(stack.getItem().use(player.level(), player, InteractionHand.MAIN_HAND)
					== InteractionResult.CONSUME, "start eating with the support talent");
			stack.finishUsingItem(player.level(), player);
			helper.assertTrue(Math.abs(player.getHealth() - 11.3) < 1e-4 && stack.getCount() == 1,
					"support 123 grants 30% more healing once, not 30 percentage points");
			double bonus = dev.g2xmc.talent.TalentModifiers.effect(state,
					dev.g2xmc.loot.S08FoodHeal.FOOD_HEALING_TALENT_KEY);
			helper.assertTrue(dev.g2xmc.loot.S08FoodTooltip.lineFor(668, false, bonus)
					.orElseThrow().contains("7%"), "6.5 percent rounds to 7 on the tooltip");
		} finally {
			player.stopUsingItem();
			WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void foodHotkeyFindsFirstEligibleFoodWithoutBackpackOrAdmin(GameTestHelper helper) {
		ServerPlayer player = MockConnection.survival(helper);
		try {
			Profiles.get(player).active = "mmj";
			player.setGameMode(GameType.SURVIVAL);
			for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
				player.getInventory().setItem(i, ItemStack.EMPTY);
			}
			player.getFoodData().setFoodLevel(20);
			player.getFoodData().setSaturation(5.0F);
			player.getInventory().setItem(4, new ItemStack(Items.STICK));
			player.getInventory().setItem(9, new ItemStack(Items.APPLE, 2));
			player.getInventory().setItem(12, new ItemStack(Items.GOLDEN_APPLE, 2));
			player.getInventory().setItem(35, new ItemStack(Items.GOLDEN_APPLE, 2));
			WeaponSlots.setCombat(player, true);
			helper.assertFalse(CombatBackpack.isOpen(player), "Y must not need the pilot backpack");
			helper.assertFalse(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"ordinary survival must not need admin permission");
			CombatNetwork.handle(player, new CombatActionPayload(CombatActionPayload.FOOD, 9));
			helper.assertFalse(CombatEating.isEating(player), "the client cannot choose the food slot");
			CombatNetwork.handle(player, new CombatActionPayload(CombatActionPayload.FOOD, 0));
			var progress = CombatEating.progress(player);
			helper.assertTrue(progress != null && progress.slot() == 12 && progress.remaining() > 0,
					"Y must pick the first eligible food in 0..35");
			for (int i = 0; i < progress.total(); i++) CombatEating.tick(player);
			helper.assertTrue(!CombatEating.isEating(player)
							&& player.getInventory().getItem(9).getCount() == 2
							&& player.getInventory().getItem(12).getCount() == 1
							&& player.getInventory().getItem(35).getCount() == 2,
					"Y must skip ineligible slots and consume only the first eligible food");
		} finally {
			CombatEating.cancel(player, CombatEating.Cancel.SESSION_ENDED);
			WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void foodHotkeyConflictsWithTreatmentFireAndReload(GameTestHelper helper) {
		ServerPlayer player = MockConnection.survival(helper);
		try {
			Profiles.get(player).active = "mmj";
			player.setGameMode(GameType.SURVIVAL);
			player.getAbilities().instabuild = false;
			for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
				player.getInventory().setItem(i, ItemStack.EMPTY);
			}
			player.getFoodData().setFoodLevel(10);
			player.setHealth(10.0F);
			Item bandage = G2Items.catalogueItem(667);
			helper.assertTrue(bandage != null, "precondition: bandage item exists");
			player.getInventory().setItem(20, new ItemStack(bandage, 2));
			helper.assertTrue(EmergencySlot.swap(player, 20), "precondition: emergency slot holds a bandage");
			GunState gun = GunState.create("light_pistol");
			gun.setMagazine(1);
			WeaponReserve.set(gun, 2);
			helper.assertTrue(WeaponSlots.assign(player, 1, gun), "precondition: slot 1 holds a pistol");
			player.getInventory().setItem(9, new ItemStack(Items.BREAD, 2));
			WeaponSlots.setCombat(player, true);
			CombatNetwork.handle(player, new CombatActionPayload(CombatActionPayload.FOOD, 0));
			helper.assertTrue(CombatEating.progress(player) != null, "precondition: Y started");
			CombatNetwork.handle(player, new CombatActionPayload(CombatActionPayload.MEDICINE, 0));
			helper.assertFalse(EmergencyTreatment.busy(player), "T must be refused while eating");
			helper.assertFalse(WeaponSlots.fire(player, 1), "fire must be refused while eating");
			helper.assertFalse(WeaponSlots.reload(player, 1), "reload must be refused while eating");
			GunState unchanged = Profiles.get(player).loadout.get(1);
			helper.assertTrue(unchanged.magazine() == 1
							&& WeaponReserve.of(unchanged) == 2,
					"refused fire and reload must leave the gun unchanged");
			for (int left = CombatEating.remainingTicks(player); left > 0; left--) CombatEating.tick(player);
			helper.assertTrue(EmergencyTreatment.start(player), "T works once the food session ends");
			CombatNetwork.handle(player, new CombatActionPayload(CombatActionPayload.FOOD, 0));
			helper.assertFalse(CombatEating.isEating(player), "Y must be refused while T is active");
		} finally {
			EmergencyTreatment.cancel(player);
			CombatEating.cancel(player, CombatEating.Cancel.SESSION_ENDED);
			WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}
}
