package dev.g2xmc.combat;

import dev.g2xmc.player.EmergencySlot;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.skill.EmergencyBonuses;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.ServerLevelData;

public final class EmergencyTreatmentGameTest {
	private static final int TEMP_SLOT = 20;
	private static final int BANDAGE_ID = 667;

	private static Item bandageItem() {
		Item item = G2Items.catalogueItem(BANDAGE_ID);
		if (item == null) {
			throw new AssertionError("catalogue item 667 (use_0667 bandage) is missing");
		}
		return item;
	}

	private static ItemStack bandage(int count) {
		return new ItemStack(bandageItem(), count);
	}

	private static ItemStack potion(Holder<Potion> potion) {
		ItemStack stack = new ItemStack(Items.POTION);
		stack.set(DataComponents.POTION_CONTENTS, new PotionContents(potion));
		return stack;
	}

	private static ServerPlayer prepare(GameTestHelper helper) {
		ServerPlayer player = dev.g2xmc.gametest.MockConnection.survival(helper);
		player.setGameMode(GameType.SURVIVAL);
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			player.getInventory().setItem(i, ItemStack.EMPTY);
		}
		EmergencyTreatment.cancel(player);
		WeaponSlots.setCombat(player, true);
		player.setHealth(10.0F);
		return player;
	}

	private static void cleanup(ServerPlayer player) {
		EmergencyTreatment.cancel(player);
		if (player.isUsingItem()) {
			player.stopUsingItem();
		}
		WeaponSlots.setCombat(player, false);
	}

	private static void installEmergency(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
		helper.assertTrue(EmergencySlot.get(player).isEmpty(), "precondition: emergency slot starts empty");
		player.getInventory().setItem(TEMP_SLOT, stack.copy());
		helper.assertTrue(EmergencySlot.swap(player, TEMP_SLOT), "precondition: swap into emergency slot");
		player.getInventory().setItem(TEMP_SLOT, ItemStack.EMPTY);
	}

	private static void runUse(GameTestHelper helper, ServerPlayer player) {
		helper.assertTrue(EmergencyTreatment.start(player), "treatment should start");
		int remaining = EmergencyTreatment.remaining(player);
		helper.assertTrue(remaining > 0, "treatment must have a use duration");
		for (int i = 0; i < remaining; i++) {
			CombatEating.tick(player);
		}
		helper.assertFalse(EmergencyTreatment.busy(player), "treatment should finish on its last tick");
	}

	private static int countItem(ServerPlayer player, Item item) {
		int total = 0;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (!stack.isEmpty() && stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static boolean droppedGlassBottle(ServerPlayer player) {
		for (ItemEntity entity : player.level().getEntitiesOfClass(ItemEntity.class,
				player.getBoundingBox().inflate(4.0))) {
			if (entity.getItem().is(Items.GLASS_BOTTLE)) {
				return true;
			}
		}
		return false;
	}

	private static void waitOutCooldown(GameTestHelper helper, ServerPlayer player) {
		if (EmergencyTreatment.cooldown(player) <= 0) {
			return;
		}
		ServerLevelData data = (ServerLevelData) player.level().getLevelData();
		long advance = Math.max(EmergencyTreatment.cooldown(player), EmergencyBonuses.delay(player)) + 2L;
		data.setGameTime(data.getGameTime() + advance);
		helper.assertTrue(EmergencyTreatment.cooldown(player) == 0,
				"cooldown should expire with game time, left " + EmergencyTreatment.cooldown(player));
	}

	@GameTest(maxTicks = 80)
	public void refillFollowsInventoryOrderAcrossCategories(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		long savedTime = player.level().getGameTime();
		try {
			ItemStack healing = potion(Potions.HEALING);
			ItemStack regeneration = potion(Potions.REGENERATION);
			ItemStack bandageSupply = bandage(1);
			installEmergency(helper, player, bandage(1));
			player.getInventory().setItem(2, healing.copy());
			player.getInventory().setItem(10, regeneration.copy());
			player.getInventory().setItem(27, bandageSupply.copy());

			runUse(helper, player);
			helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), healing),
					"slot 2 healing potion refills first");
			helper.assertTrue(player.getInventory().getItem(2).isEmpty(),
					"slot 2 must have moved whole");
			helper.assertTrue(countItem(player, Items.GLASS_BOTTLE) == 0,
					"bandage produces no bottle");
			helper.assertTrue(EmergencyTreatment.cooldown(player) > 0,
					"successful use starts cooldown");
			helper.assertFalse(EmergencyTreatment.start(player),
					"cooldown must refuse a new use");

			waitOutCooldown(helper, player);
			runUse(helper, player);
			helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), regeneration),
					"slot 10 regeneration potion refills second");
			helper.assertTrue(player.getInventory().getItem(10).isEmpty(),
					"slot 10 must have moved whole");
			helper.assertTrue(countItem(player, Items.GLASS_BOTTLE) == 1,
					"healing potion returns one bottle");

			waitOutCooldown(helper, player);
			runUse(helper, player);
			helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), bandageSupply),
					"slot 27 bandage refills third");
			helper.assertTrue(player.getInventory().getItem(27).isEmpty(),
					"slot 27 must have moved whole");
			helper.assertTrue(countItem(player, Items.GLASS_BOTTLE) == 2,
					"regeneration potion returns one bottle");

			waitOutCooldown(helper, player);
			runUse(helper, player);
			helper.assertTrue(EmergencySlot.get(player).isEmpty(),
					"exhausted backpack leaves emergency slot empty");
			helper.assertTrue(countItem(player, Items.GLASS_BOTTLE) == 2,
					"bandage remains bottle-free");
		} finally {
			cleanup(player);
			((ServerLevelData) player.level().getLevelData()).setGameTime(savedTime);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void refillCoversHotbarBoundaryAndLastInventorySlot(GameTestHelper helper) {
		for (int slot : new int[] { 0, 8, 9, 35 }) {
			ServerPlayer player = prepare(helper);
			try {
				installEmergency(helper, player, bandage(1));
				player.getInventory().setItem(slot, bandage(3));
				runUse(helper, player);
				helper.assertTrue(EmergencySlot.get(player).is(bandageItem())
								&& EmergencySlot.get(player).getCount() == 3,
						"slot " + slot + " must supply the whole stack when the last item is consumed");
				helper.assertTrue(player.getInventory().getItem(slot).isEmpty(),
						"slot " + slot + " must be emptied by the refill");
			} finally {
				cleanup(player);
			}
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void sameItemDifferentComponentsAndWriteBackCancel(GameTestHelper helper) {
		ServerPlayer replaced = prepare(helper);
		try {
			installEmergency(helper, replaced, potion(Potions.HEALING));
			helper.assertTrue(EmergencyTreatment.start(replaced), "start");
			int remaining = EmergencyTreatment.remaining(replaced);
			ItemStack current = EmergencySlot.get(replaced);
			helper.assertTrue(EmergencySlot.replace(replaced, current, potion(Potions.STRONG_HEALING)),
					"precondition: same potion item with different components");
			for (int i = 0; i < remaining + 2; i++) {
				CombatEating.tick(replaced);
			}
			helper.assertFalse(EmergencyTreatment.busy(replaced),
					"changed components must cancel the session");
			helper.assertTrue(EmergencySlot.get(replaced).is(Items.POTION),
					"strong healing potion stays in the slot");
			helper.assertTrue(replaced.getHealth() == 10.0F,
					"cancelled use must not heal");
			helper.assertTrue(countItem(replaced, Items.GLASS_BOTTLE) == 0,
					"cancelled use returns no bottle");
			helper.assertTrue(EmergencyTreatment.cooldown(replaced) == 0,
					"cancelled use sets no cooldown");
		} finally {
			cleanup(replaced);
		}

		ServerPlayer swapped = prepare(helper);
		try {
			installEmergency(helper, swapped, potion(Potions.HEALING));
			helper.assertTrue(EmergencyTreatment.start(swapped), "start");
			int remaining = EmergencyTreatment.remaining(swapped);
			ItemStack original = EmergencySlot.get(swapped).copy();
			helper.assertTrue(EmergencySlot.replace(swapped, EmergencySlot.get(swapped), ItemStack.EMPTY),
					"swap out");
			helper.assertTrue(EmergencySlot.replace(swapped, EmergencySlot.get(swapped), original.copy()),
					"swap back");
			for (int i = 0; i < remaining + 2; i++) {
				CombatEating.tick(swapped);
			}
			helper.assertFalse(EmergencyTreatment.busy(swapped),
					"same-value write-back must still cancel the session");
			helper.assertTrue(EmergencySlot.get(swapped).is(Items.POTION),
					"item stays after write-back cancel");
			helper.assertTrue(countItem(swapped, Items.GLASS_BOTTLE) == 0,
					"write-back cancel returns no bottle");
			helper.assertTrue(swapped.getHealth() == 10.0F,
					"write-back cancel must not heal");
		} finally {
			cleanup(swapped);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void lastTickCancelRevocationAndBusyHandDoNotConsume(GameTestHelper helper) {
		ServerPlayer cancelled = prepare(helper);
		try {
			installEmergency(helper, cancelled, bandage(1));
			cancelled.getInventory().setItem(13, bandage(2));
			helper.assertTrue(EmergencyTreatment.start(cancelled), "start");
			int remaining = EmergencyTreatment.remaining(cancelled);
			for (int i = 0; i < remaining - 1; i++) {
				CombatEating.tick(cancelled);
			}
			helper.assertTrue(EmergencyTreatment.busy(cancelled),
					"still pending one tick before the end");
			EmergencyTreatment.cancel(cancelled);
			CombatEating.tick(cancelled);
			helper.assertFalse(EmergencyTreatment.busy(cancelled), "cancel clears the session");
			helper.assertTrue(ItemStack.matches(EmergencySlot.get(cancelled), bandage(1)),
					"cancelled session keeps its item");
			helper.assertTrue(cancelled.getInventory().getItem(13).getCount() == 2,
					"cancel performs no refill");
			helper.assertTrue(EmergencyTreatment.cooldown(cancelled) == 0,
					"cancel sets no cooldown");
		} finally {
			cleanup(cancelled);
		}

		ServerPlayer revoked = prepare(helper);
		try {
			installEmergency(helper, revoked, bandage(1));
			revoked.getInventory().setItem(13, bandage(2));
			helper.assertTrue(EmergencyTreatment.start(revoked), "start");
			int remaining = EmergencyTreatment.remaining(revoked);
			for (int i = 0; i < remaining - 1; i++) {
				CombatEating.tick(revoked);
			}
			WeaponSlots.setCombat(revoked, false);
			CombatEating.tick(revoked);
			helper.assertFalse(EmergencyTreatment.busy(revoked),
					"leaving combat on the last tick cancels");
			helper.assertTrue(ItemStack.matches(EmergencySlot.get(revoked), bandage(1)),
					"left combat keeps its item");
			helper.assertTrue(revoked.getInventory().getItem(13).getCount() == 2,
					"left combat performs no refill");
			helper.assertTrue(EmergencyTreatment.cooldown(revoked) == 0,
					"left combat sets no cooldown");
		} finally {
			cleanup(revoked);
		}

		ServerPlayer handBusy = prepare(helper);
		try {
			installEmergency(helper, handBusy, bandage(1));
			handBusy.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
			helper.assertTrue(EmergencyTreatment.start(handBusy), "start");
			int remaining = EmergencyTreatment.remaining(handBusy);
			for (int i = 0; i < remaining - 1; i++) {
				CombatEating.tick(handBusy);
			}
			handBusy.startUsingItem(InteractionHand.MAIN_HAND);
			CombatEating.tick(handBusy);
			handBusy.stopUsingItem();
			helper.assertFalse(EmergencyTreatment.busy(handBusy),
					"another item in use cancels on the last tick");
			helper.assertTrue(ItemStack.matches(EmergencySlot.get(handBusy), bandage(1)),
					"busy hand keeps its item");
			helper.assertTrue(EmergencyTreatment.cooldown(handBusy) == 0,
					"busy hand sets no cooldown");
		} finally {
			cleanup(handBusy);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void duplicateSameTickRequestStartsOnce(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		try {
			installEmergency(helper, player, potion(Potions.HEALING));
			helper.assertTrue(EmergencyTreatment.start(player), "first request starts");
			int remaining = EmergencyTreatment.remaining(player);
			helper.assertFalse(EmergencyTreatment.start(player),
					"second request in the same tick is refused");
			helper.assertTrue(EmergencyTreatment.busy(player), "session remains busy");
			helper.assertTrue(EmergencyTreatment.remaining(player) == remaining,
					"duplicate must not restart the timer");
			for (int i = 0; i < remaining; i++) {
				CombatEating.tick(player);
			}
			helper.assertFalse(EmergencyTreatment.busy(player), "one use completes");
			helper.assertTrue(EmergencySlot.get(player).isEmpty(),
					"only one potion was consumed");
			helper.assertTrue(countItem(player, Items.GLASS_BOTTLE) == 1,
					"one potion returns one bottle");
			helper.assertTrue(player.getHealth() > 10.0F,
					"one potion effect was applied");
			helper.assertTrue(EmergencyTreatment.cooldown(player) > 0,
					"one cooldown starts");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void fullInventoryRefillReusesFreedSlot(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		try {
			installEmergency(helper, player, potion(Potions.HEALING));
			for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
				player.getInventory().setItem(i, new ItemStack(Items.IRON_SWORD));
			}
			player.getInventory().setItem(35, bandage(2));
			runUse(helper, player);
			helper.assertTrue(EmergencySlot.get(player).is(bandageItem())
							&& EmergencySlot.get(player).getCount() == 2,
					"refill consumes the full stack");
			ItemStack freed = player.getInventory().getItem(35);
			helper.assertTrue(freed.is(Items.GLASS_BOTTLE) && freed.getCount() == 1,
					"bottle uses the slot freed by refill");
			helper.assertTrue(countItem(player, Items.GLASS_BOTTLE) == 1,
					"no extra bottle");
			helper.assertTrue(!droppedGlassBottle(player),
					"bottle must not be dropped when refill frees a slot");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void fullInventoryWithoutRoomDropsBottle(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		try {
			installEmergency(helper, player, potion(Potions.HEALING));
			for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
				player.getInventory().setItem(i, new ItemStack(Items.IRON_SWORD));
			}
			runUse(helper, player);
			helper.assertTrue(EmergencySlot.get(player).isEmpty(),
					"no source to refill");
			helper.assertTrue(countItem(player, Items.GLASS_BOTTLE) == 0,
					"no inventory space for the bottle");
			helper.assertTrue(droppedGlassBottle(player),
					"full inventory without refill drops the bottle");
		} finally {
			for (ItemEntity entity : player.level().getEntitiesOfClass(ItemEntity.class,
					player.getBoundingBox().inflate(4.0))) {
				if (entity.getItem().is(Items.GLASS_BOTTLE)) {
					entity.discard();
				}
			}
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void bandageRemainderStaysUntilLastThenRefillsOrEnds(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		long savedTime = player.level().getGameTime();
		try {
			installEmergency(helper, player, bandage(2));
			player.getInventory().setItem(5, bandage(3));
			runUse(helper, player);
			helper.assertTrue(EmergencySlot.get(player).is(bandageItem())
							&& EmergencySlot.get(player).getCount() == 1,
					"one bandage consumed from the stack");
			helper.assertTrue(player.getInventory().getItem(5).getCount() == 3,
					"non-last use must not refill");
			helper.assertTrue(countItem(player, Items.GLASS_BOTTLE) == 0,
					"bandage returns no bottle");

			waitOutCooldown(helper, player);
			runUse(helper, player);
			helper.assertTrue(EmergencySlot.get(player).is(bandageItem())
							&& EmergencySlot.get(player).getCount() == 3,
					"last bandage triggers the whole-stack refill");
			helper.assertTrue(player.getInventory().getItem(5).isEmpty(),
					"source slot moved out");

			waitOutCooldown(helper, player);
			runUse(helper, player);
			helper.assertTrue(EmergencySlot.get(player).is(bandageItem())
							&& EmergencySlot.get(player).getCount() == 2,
					"refill moved the whole stack without consuming extra");
		} finally {
			cleanup(player);
		}

		ServerPlayer exhausted = prepare(helper);
		try {
			installEmergency(helper, exhausted, bandage(1));
			runUse(helper, exhausted);
			helper.assertTrue(EmergencySlot.get(exhausted).isEmpty(),
					"exhausted backpack leaves the emergency slot empty");
			waitOutCooldown(helper, exhausted);
			helper.assertFalse(EmergencyTreatment.start(exhausted),
					"cannot start without an emergency item");
		} finally {
			cleanup(exhausted);
			((ServerLevelData) exhausted.level().getLevelData()).setGameTime(savedTime);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void freePotionKeepsItemAndReturnsNoBottle(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		long savedTime = player.level().getGameTime();
		try {
			Profiles.get(player).current().talents.put("special_015", 1);
			installEmergency(helper, player, potion(Potions.HEALING));
			player.getInventory().setItem(9, potion(Potions.HEALING));
			player.getInventory().setItem(10, potion(Potions.HEALING));
			player.getInventory().setItem(11, potion(Potions.HEALING));

			float firstDelta = 0.0F;
			for (int use = 0; use < 3; use++) {
				waitOutCooldown(helper, player);
				player.setHealth(10.0F);
				helper.assertFalse(EmergencyBonuses.free(player),
						"paid use " + use + " must not be free");
				runUse(helper, player);
				helper.assertTrue(countItem(player, Items.GLASS_BOTTLE) == use + 1,
						"paid potion " + use + " returns one bottle");
				if (use == 0) {
					firstDelta = player.getHealth() - 10.0F;
				}
			}
			helper.assertTrue(EmergencySlot.get(player).is(Items.POTION),
					"the fourth potion refilled into the slot");
			helper.assertTrue(EmergencyBonuses.free(player),
					"three paid uses arm the free use");
			helper.assertTrue(player.getInventory().getItem(9).isEmpty()
							&& player.getInventory().getItem(10).isEmpty()
							&& player.getInventory().getItem(11).isEmpty(),
					"three source slots were drained");

			waitOutCooldown(helper, player);
			player.setHealth(10.0F);
			ItemStack freeBefore = EmergencySlot.get(player).copy();
			runUse(helper, player);
			helper.assertTrue(ItemStack.matches(EmergencySlot.get(player), freeBefore),
					"free use must not consume the potion");
			helper.assertTrue(countItem(player, Items.GLASS_BOTTLE) == 3,
					"free potion returns no bottle");
			helper.assertTrue(!droppedGlassBottle(player),
					"free potion drops no bottle");
			helper.assertTrue(player.getHealth() - 10.0F == firstDelta,
					"free use applies the same effect once");
			helper.assertTrue(EmergencyTreatment.cooldown(player) > 0,
					"free use still starts cooldown");
			helper.assertFalse(EmergencyBonuses.free(player),
					"the free charge is spent");
		} finally {
			cleanup(player);
			((ServerLevelData) player.level().getLevelData()).setGameTime(savedTime);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void twoPlayersKeepIndependentSessions(GameTestHelper helper) {
		ServerPlayer first = prepare(helper);
		ServerPlayer second = prepare(helper);
		try {
			installEmergency(helper, first, bandage(1));
			first.getInventory().setItem(14, bandage(2));
			installEmergency(helper, second, potion(Potions.HEALING));
			second.getInventory().setItem(15, potion(Potions.REGENERATION));
			helper.assertTrue(EmergencyTreatment.start(first), "first starts");
			helper.assertTrue(EmergencyTreatment.start(second), "second starts");
			int firstTicks = EmergencyTreatment.remaining(first);
			int secondTicks = EmergencyTreatment.remaining(second);
			for (int i = 0; i < Math.max(firstTicks, secondTicks); i++) {
				CombatEating.tick(first);
				CombatEating.tick(second);
			}
			helper.assertFalse(EmergencyTreatment.busy(first), "first completes");
			helper.assertFalse(EmergencyTreatment.busy(second), "second completes");
			helper.assertTrue(EmergencySlot.get(first).is(bandageItem())
							&& EmergencySlot.get(first).getCount() == 2,
					"first refills its own bandage stack");
			helper.assertTrue(EmergencySlot.get(second).is(Items.POTION),
					"second refills its own potion");
			helper.assertTrue(countItem(first, Items.GLASS_BOTTLE) == 0,
					"first produces no bottle");
			helper.assertTrue(countItem(second, Items.GLASS_BOTTLE) == 1,
					"second produces its own bottle");
			helper.assertTrue(second.getHealth() > 10.0F,
					"second receives their own effect");
			helper.assertTrue(EmergencyTreatment.cooldown(first) > 0
							&& EmergencyTreatment.cooldown(second) > 0,
					"each player gets their own cooldown");
		} finally {
			cleanup(first);
			cleanup(second);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void handDrinkMatchesEmergencyUse(GameTestHelper helper) {
		ServerPlayer hand = prepare(helper);
		WeaponSlots.setCombat(hand, false);
		ServerPlayer served = prepare(helper);
		try {
			ItemStack handStack = potion(Potions.HEALING);
			hand.setItemInHand(InteractionHand.MAIN_HAND, handStack);
			handStack.getItem().use(hand.level(), hand, InteractionHand.MAIN_HAND);
			helper.assertTrue(hand.isUsingItem(), "precondition: vanilla hand drinking started");
			int handDuration = handStack.getUseDuration(hand);
			ItemStack handResult = handStack.finishUsingItem(hand.level(), hand);
			hand.stopUsingItem();
			float handHealth = hand.getHealth();
			helper.assertTrue(handResult.is(Items.GLASS_BOTTLE) && handResult.getCount() == 1,
					"vanilla hand drink returns one glass bottle");

			installEmergency(helper, served, potion(Potions.HEALING));
			helper.assertTrue(EmergencyTreatment.start(served), "T use starts");
			helper.assertTrue(EmergencyTreatment.remaining(served) == handDuration,
					"T use duration equals the hand use duration, hand=" + handDuration
							+ " T=" + EmergencyTreatment.remaining(served));
			for (int i = 0; i < handDuration; i++) {
				CombatEating.tick(served);
			}
			helper.assertFalse(EmergencyTreatment.busy(served), "T use completes");
			helper.assertTrue(served.getHealth() == handHealth,
					"T use applies the same healing");
			helper.assertTrue(countItem(served, Items.GLASS_BOTTLE) == 1,
					"T use returns the same one bottle");
			helper.assertTrue(EmergencySlot.get(served).isEmpty(),
					"consumed T potion leaves the slot empty");
		} finally {
			cleanup(hand);
			cleanup(served);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void treatmentOnlyScalesItsOwnInstantAndRegeneration(GameTestHelper helper) {
		ServerPlayer instant = prepare(helper);
		ServerPlayer regen = prepare(helper);
		try {
			Profiles.get(instant).current().talents.put("support_123", 1);
			installEmergency(helper, instant, potion(Potions.HEALING));
			runUse(helper, instant);
			helper.assertTrue(Math.abs(instant.getHealth() - 15.2F) < 0.001F, "instant +30% once");
			Profiles.get(regen).current().talents.put("special_026", 1);
			installEmergency(helper, regen, bandage(1));
			runUse(helper, regen);
			var effect = regen.getEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
			helper.assertTrue(effect != null && effect.getDuration() == 100, "vanilla pulse timing");
			for (int tick = 1; tick <= 100; tick++) {
				effect.tickServer(regen.level(), regen, () -> {});
				helper.assertTrue(regen.getHealth() == (tick <= 50 ? 11.25F : 12.5F),
						"fractional recovery on ticks 1 and 51 only");
			}
			regen.heal(1.0F);
			helper.assertTrue(regen.getHealth() == 13.5F, "ordinary healing never scaled");
		} finally {
			cleanup(instant);
			cleanup(regen);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void selfRescueRequiresTalentAndConsumesEvenWithFreeCharge(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		long now = player.level().getGameTime();
		try {
			var talents = Profiles.get(player).current().talents;
			talents.put("special_015", 1);
			for (int i = 0; i < 3; i++) EmergencyBonuses.complete(player, false);
			waitOutCooldown(helper, player);
			installEmergency(helper, player, bandage(2));
			helper.assertTrue(EmergencyBonuses.free(player), "free charge ready");
			Downed.enter(player);
			helper.assertFalse(EmergencyTreatment.start(player), "no rescue without 87");
			talents.put("special_087", 1);
			runUse(helper, player);
			helper.assertFalse(Downed.isDowned(player), "self rescue succeeds");
			helper.assertTrue(EmergencySlot.get(player).getCount() == 1, "real bandage consumed");
			helper.assertTrue(EmergencyTreatment.cooldown(player) == 6000, "five minutes");
		} finally {
			Downed.clear(player.getUUID());
			Downed.unrestrict(player);
			((ServerLevelData) player.level().getLevelData()).setGameTime(now);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void medicineIntentRequiresCombatButNotPilotPermission(GameTestHelper helper) {
		var players = helper.getLevel().getServer().getPlayerList();
		var action = new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.MEDICINE, 0);
		for (boolean admin : new boolean[] {false, true}) {
			ServerPlayer player = prepare(helper);
			try {
				if (admin) players.op(player.nameAndId(), java.util.Optional.of(
						net.minecraft.server.permissions.LevelBasedPermissionSet.GAMEMASTER), java.util.Optional.empty());
				helper.assertTrue(player.permissions().hasPermission(
						net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER) == admin, "permission fixture");
				installEmergency(helper, player, bandage(2));
				CombatNetwork.handle(player, new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.MEDICINE, 1));
				helper.assertFalse(EmergencyTreatment.busy(player), "slot-bearing medicine packet refused");
				CombatNetwork.handle(player, action);
				helper.assertTrue(EmergencyTreatment.busy(player), "T works without I");
				CombatEating.tick(player);
				int left = EmergencyTreatment.remaining(player);
				CombatNetwork.handle(player, action);
				helper.assertTrue(EmergencyTreatment.remaining(player) == left, "no restart");
				for (int i = 0; i < left; i++) CombatEating.tick(player);
				helper.assertTrue(EmergencySlot.get(player).getCount() == 1, "one dose");
			} finally {
				if (admin) players.deop(player.nameAndId());
				cleanup(player);
			}
		}
		ServerPlayer ordinary = prepare(helper);
		try {
			WeaponSlots.setCombat(ordinary, false);
			installEmergency(helper, ordinary, bandage(2));
			CombatNetwork.handle(ordinary, action);
			helper.assertFalse(EmergencyTreatment.busy(ordinary), "out-of-combat T is vanilla chat");
		} finally {
			cleanup(ordinary);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void cancellationRejectsLateHandFinish(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		try {
			WeaponSlots.setCombat(player, false);
			ItemStack stack = potion(Potions.HEALING);
			player.setItemInHand(InteractionHand.MAIN_HAND, stack);
			player.startUsingItem(InteractionHand.MAIN_HAND);
			player.stopUsingItem();
			ItemStack result = stack.finishUsingItem(player.level(), player);
			helper.assertTrue(result == stack && result.getCount() == 1 && player.getHealth() == 10,
					"late finish after cancellation must not drink");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void savedRegenerationKeepsItsOwnBonusUnderStrongerVanillaEffect(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		try {
			installEmergency(helper, player, bandage(1));
			runUse(helper, player);
			var original = player.getEffect(MobEffects.REGENERATION);
			((TreatmentFinish.TreatmentEffect) (Object) original).g2$multiplier(1.625);
			player.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.REGENERATION, 20, 1));
			var reporter = net.minecraft.util.ProblemReporter.DISCARDING;
			var registry = helper.getLevel().registryAccess();
			var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(reporter, registry);
			player.saveWithoutId(out);
			player.removeEffect(MobEffects.REGENERATION);
			player.load(net.minecraft.world.level.storage.TagValueInput.create(reporter, registry, out.buildResult()));
			var restored = (TreatmentFinish.TreatmentEffect) (Object) player.getEffect(MobEffects.REGENERATION);
			helper.assertTrue(restored != null && restored.g2$multiplier() == 1,
					"ordinary regeneration must not inherit treatment");
			helper.assertTrue(restored.g2$hidden() != null && restored.g2$hidden().g2$multiplier() == 1.625,
					"hidden treatment retains its own multiplier after saving and loading");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}
}
