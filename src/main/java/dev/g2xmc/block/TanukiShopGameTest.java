// src/main/java/dev/g2xmc/block/TanukiShopGameTest.java
package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import dev.g2xmc.data.FormalS08FoodTable;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.data.ShopPricing;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Independent server-authoritative acceptance tests for the Tanuki shop. */
public final class TanukiShopGameTest {
	private record Sample(int id, String section, String name, double money) {
	}

	@GameTest(maxTicks = 40)
	public void buyUsableFoodsAndRejectInactiveServices(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var before = TanukiShop.rules();
		try {
			for (int id : new int[]{668, 669, 1516, 944, 1386}) {
				var row = GameplayData.items().get(id);
				var sample = new Sample(id, row.section(), row.name(), row.money());
				TanukiShop.configure(rules(sample));
				clear(player);
				long credits = Profiles.get(player).credits = buyPrice(sample);
				TanukiShop.label(player, 0);
				boolean available = id == 668 || id == 669;
				helper.assertTrue(TanukiShop.apply(player, 0) == available, "purchase " + id);
				helper.assertTrue(Profiles.get(player).credits == (available ? 0 : credits), "price " + id);
				helper.assertTrue(count(player, G2Items.catalogueItem(id)) == (available ? 1 : 0), "inventory " + id);
			}
		} finally {
			TanukiShop.configure(before);
		}
		helper.succeed();
	}

	private static Sample sample(boolean equipment) {
		for (ItemDefinitions.Entry entry : GameplayData.items().entries().values()) {
			boolean isEquipment = "equipment".equals(entry.section());
			if (isEquipment == equipment && entry.money() > 0.0
					&& G2Items.catalogueItem(entry.globalId()) != null) {
				return new Sample(entry.globalId(), entry.section(), entry.name(),
						entry.money());
			}
		}
		throw new IllegalStateException("formal table has no priced sample");
	}

	private static Sample sampleInOtherSection(String section) {
		for (ItemDefinitions.Entry entry : GameplayData.items().entries().values()) {
			if (!section.equals(entry.section()) && entry.money() > 0.0
					&& G2Items.catalogueItem(entry.globalId()) != null) {
				return new Sample(entry.globalId(), entry.section(), entry.name(),
						entry.money());
			}
		}
		throw new IllegalStateException("formal table has no second priced section");
	}

	private static TanukiShop.Rules rules(Sample sample) {
		return new TanukiShop.Rules(
				1, 4.0, 0.7, 1L, Set.of(sample.section()), List.of(sample.id()));
	}

	private static long buyPrice(Sample sample) {
		return ShopPricing.buyPrice(GameplayData.items().get(sample.id()), 4.0);
	}

	private static long sellPrice(Sample sample) {
		return ShopPricing.sellPrice(GameplayData.items().get(sample.id()), 0.7, 1L);
	}

	private static void clear(ServerPlayer player) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			player.getInventory().setItem(slot, ItemStack.EMPTY);
		}
	}

	private static int count(ServerPlayer player, Item item) {
		int total = 0;
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.isEmpty() && stack.getItem() == item) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static ItemStack find(ServerPlayer player, Item item) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.isEmpty() && stack.getItem() == item) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	private static boolean rejectsConfig(Runnable action) {
		try {
			action.run();
			return false;
		} catch (IllegalArgumentException expected) {
			return true;
		}
	}

	@GameTest(maxTicks = 40)
	public void buyRequiresFormalGoodFundsAndSpace(GameTestHelper helper) {
		Sample sample = sample(false);
		Item item = G2Items.catalogueItem(sample.id());
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		TanukiShop.configure(rules(sample));
		try {
			clear(player);
			long price = buyPrice(sample);
			Profiles.get(player).credits = price;
			helper.assertTrue(TanukiShop.size(player) == 2,
					"shop must expose one buy slot and one sell slot");
			helper.assertTrue(TanukiShop.offerId(player, 0) == sample.id(),
					"offer must use the configured formal id");
			helper.assertTrue(TanukiShop.label(player, 0).getString().contains(sample.name()),
					"buy label must name the formal item");

			helper.assertTrue(TanukiShop.apply(player, 0), "affordable purchase must succeed");
			helper.assertTrue(count(player, item) == 1, "purchase must add exactly one item");
			helper.assertTrue(Profiles.get(player).credits == 0L,
					"purchase must deduct exact price");

			clear(player);
			Profiles.get(player).credits = price - 1L;
			helper.assertFalse(TanukiShop.apply(player, 0), "insufficient balance must fail");
			helper.assertTrue(count(player, item) == 0,
					"insufficient balance must not add item");
			helper.assertTrue(Profiles.get(player).credits == price - 1L,
					"insufficient balance must not deduct credits");

			clear(player);
			for (int slot = 0; slot < 36; slot++) {
				player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
			}
			long safeBalance = price > Long.MAX_VALUE / 2L ? Long.MAX_VALUE : price * 2L;
			Profiles.get(player).credits = safeBalance;
			helper.assertFalse(TanukiShop.apply(player, 0), "full inventory must fail");
			helper.assertTrue(count(player, item) == 0,
					"full inventory must not receive item");
			helper.assertTrue(Profiles.get(player).credits == safeBalance,
					"full inventory must not deduct credits");
		} finally {
			TanukiShop.configure(TanukiShop.DEFAULTS);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void sellUsesMainHandOneAndIsAtomic(GameTestHelper helper) {
		Sample sample = sample(false);
		Item item = G2Items.catalogueItem(sample.id());
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		TanukiShop.configure(rules(sample));
		try {
			clear(player);
			long payout = sellPrice(sample);
			player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item, 2));
			Profiles.get(player).credits = 0L;

			helper.assertTrue(TanukiShop.apply(player, 1),
					"formal main-hand sale must succeed");
			helper.assertTrue(count(player, item) == 1,
					"sale must consume exactly one item");
			helper.assertTrue(Profiles.get(player).credits == payout,
					"sale must credit configured payout");

			player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item, 2));
			Profiles.get(player).credits = Long.MAX_VALUE;
			helper.assertFalse(TanukiShop.apply(player, 1), "credit overflow must fail");
			helper.assertTrue(count(player, item) == 2, "credit overflow must keep the item");
			helper.assertTrue(Profiles.get(player).credits == Long.MAX_VALUE,
					"credit overflow must keep the balance");

			clear(player);
			player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE, 1));
			Profiles.get(player).credits = 10L;
			helper.assertFalse(TanukiShop.apply(player, 1),
					"non-formal item must not sell");
			helper.assertTrue(count(player, Items.STONE) == 1,
					"rejected sale must keep the item");
			helper.assertTrue(Profiles.get(player).credits == 10L,
					"rejected sale must keep the balance");
		} finally {
			TanukiShop.configure(TanukiShop.DEFAULTS);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void equipmentPurchaseUsesGearFactory(GameTestHelper helper) {
		Sample sample = sample(true);
		Item item = G2Items.catalogueItem(sample.id());
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		TanukiShop.configure(rules(sample));
		try {
			clear(player);
			Profiles.get(player).credits = buyPrice(sample);
			TanukiShop.label(player, 0);
			long seed = TanukiShop.offerSeed(player, 0);
			ItemStack expected = GearFactory.create(sample.id(), seed);
			helper.assertTrue(expected != null && !expected.isEmpty(),
					"factory must create expected equipment");
			helper.assertTrue(TanukiShop.apply(player, 0),
					"formal equipment purchase must succeed");
			ItemStack bought = find(player, item);
			helper.assertTrue(!bought.isEmpty(),
					"purchase must add one equipment stack");
			helper.assertTrue(bought.getCount() == 1,
					"equipment purchase must add exactly one stack count");
			helper.assertTrue(ItemStack.isSameItemSameComponents(bought, expected),
					"purchase must be generated by GearFactory.create with the offer seed");
			helper.assertTrue(Profiles.get(player).credits == 0L,
					"equipment purchase must deduct exact price");
		} finally {
			TanukiShop.configure(TanukiShop.DEFAULTS);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void sellAllSupportsCategoryAndAll(GameTestHelper helper) {
		Sample first = sample(false);
		Sample second = sampleInOtherSection(first.section());
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		TanukiShop.configure(TanukiShop.DEFAULTS);
		try {
			clear(player);
			Item firstItem = G2Items.catalogueItem(first.id());
			Item secondItem = G2Items.catalogueItem(second.id());
			player.getInventory().setItem(0, new ItemStack(firstItem, 2));
			player.getInventory().setItem(1, new ItemStack(secondItem, 3));
			Profiles.get(player).credits = 0L;

			helper.assertTrue(TanukiShop.sellAll(player, first.section()),
					"category sale must succeed");
			helper.assertTrue(count(player, firstItem) == 0,
					"category sale must remove every matching stack");
			helper.assertTrue(count(player, secondItem) == 3,
					"category sale must keep other sections");
			helper.assertTrue(Profiles.get(player).credits == sellPrice(first) * 2L,
					"category sale must pay exact per-item price times count");

			helper.assertTrue(TanukiShop.sellAll(player, "all"),
					"sell-all must succeed");
			helper.assertTrue(count(player, secondItem) == 0,
					"sell-all must remove the remaining sellable stack");
			helper.assertTrue(Profiles.get(player).credits
							== sellPrice(first) * 2L + sellPrice(second) * 3L,
					"sell-all must pay exact total");

			player.getInventory().setItem(2, new ItemStack(firstItem, 1));
			Profiles.get(player).credits = Long.MAX_VALUE;
			helper.assertFalse(TanukiShop.sellAll(player, "all"),
					"overflowing sell-all must fail");
			helper.assertTrue(count(player, firstItem) == 1,
					"failed sell-all must keep items");
			helper.assertTrue(Profiles.get(player).credits == Long.MAX_VALUE,
					"failed sell-all must keep balance");
		} finally {
			TanukiShop.configure(TanukiShop.DEFAULTS);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void dailyFoodSlotsAreThreeFixedS08IdsAndScaleWithLevel(GameTestHelper helper) {
		TanukiShop.configure(TanukiShop.DEFAULTS);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			clear(player);
			Profiles.get(player).current().level = 1;
			helper.assertTrue(TanukiShop.size(player) == 19,
					"level 1 shop must expose 15x1 stock + 3 food + 1 sell slots");

			List<Integer> foodIds = new ArrayList<>();
			for (int slot = 15; slot < 18; slot++) {
				int id = TanukiShop.offerId(player, slot);
				helper.assertTrue(id > 0
								&& FormalS08FoodTable.EXPECTED_GLOBAL_IDS.contains(id),
						"daily food slot must expose a formal S08 id, got " + id);
				helper.assertTrue(!foodIds.contains(id),
						"the three daily food slots must be distinct");
				foodIds.add(id);
			}
			helper.assertTrue(foodIds.size() == 3,
					"shop must expose exactly 3 food slots at level 1");

			Profiles.get(player).current().level = 4;
			helper.assertTrue(TanukiShop.size(player) == 15 * 4 + 3 + 1,
					"stock must be 15 x level while 3 food slots and 1 sell slot stay fixed");
			Profiles.get(player).current().level = 1;

			int id = foodIds.get(0);
			ItemDefinitions.Entry entry = GameplayData.items().get(id);
			Item item = G2Items.catalogueItem(id);
			helper.assertTrue(entry != null && item != null,
					"daily food must resolve formal entry and registered item");
			long price = ShopPricing.buyPrice(entry, 4.0);
			helper.assertTrue(price > 0L,
					"daily food must have a positive base x4 price");

			Profiles.get(player).credits = price;
			helper.assertTrue(TanukiShop.label(player, 15).getString().contains("今日食物"),
					"food label must identify today's food");
			helper.assertTrue(TanukiShop.apply(player, 15),
					"same-day daily food purchase must succeed");
			helper.assertTrue(count(player, item) == 1,
					"food purchase must add exactly one item");
			helper.assertTrue(Profiles.get(player).credits == 0L,
					"food purchase must deduct the exact x4 price");

			clear(player);
			Profiles.get(player).credits = price - 1L;
			helper.assertFalse(TanukiShop.apply(player, 15),
					"insufficient balance must reject daily food");
			helper.assertTrue(count(player, item) == 0,
					"rejected food purchase must not add an item");
			helper.assertTrue(Profiles.get(player).credits == price - 1L,
					"rejected food purchase must not deduct credits");
		} finally {
			TanukiShop.configure(TanukiShop.DEFAULTS);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void staleDayFoodClickIsRejectedUntilRerendered(GameTestHelper helper) {
		TanukiShop.configure(TanukiShop.DEFAULTS);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			clear(player);
			Profiles.get(player).current().level = 1;
			int slot = 15;
			int id = TanukiShop.offerId(player, slot);
			ItemDefinitions.Entry entry = GameplayData.items().get(id);
			Item item = G2Items.catalogueItem(id);
			helper.assertTrue(entry != null && item != null,
					"daily food must resolve formal entry and registered item");
			long price = ShopPricing.buyPrice(entry, 4.0);
			Profiles.get(player).credits = price;

			TanukiShop.noteDisplayedDay(player, TanukiShop.shoppingDay(player) - 1L);
			helper.assertFalse(TanukiShop.apply(player, slot),
					"a previous-day display must not buy today's food");
			helper.assertTrue(count(player, item) == 0,
					"stale-day rejection must not add an item");
			helper.assertTrue(Profiles.get(player).credits == price,
					"stale-day rejection must not deduct credits");

			helper.assertTrue(TanukiShop.label(player, slot).getString().contains("今日食物"),
					"re-render must show the current-day food label");
			helper.assertTrue(TanukiShop.apply(player, slot),
					"re-rendered current-day view must allow the purchase");
			helper.assertTrue(count(player, item) == 1,
					"current-day purchase must add exactly one item");
			helper.assertTrue(Profiles.get(player).credits == 0L,
					"current-day purchase must deduct the exact x4 price");
		} finally {
			TanukiShop.configure(TanukiShop.DEFAULTS);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void dailyFoodRulesRejectInvalidConfiguration(GameTestHelper helper) {
		List<Integer> three = FormalS08FoodTable.EXPECTED_GLOBAL_IDS.subList(0, 3);
		helper.assertTrue(rejectsConfig(() -> new TanukiShop.Rules(
						15, 4.0, 0.7, 1L, Set.of("use"), List.of(), 4, three)),
				"more food slots than configured ids must fail");
		helper.assertTrue(rejectsConfig(() -> new TanukiShop.Rules(
						15, 4.0, 0.7, 1L, Set.of("use"), List.of(), 3,
						List.of(668, 668, 672))),
				"duplicate food ids must fail");
		helper.assertTrue(rejectsConfig(() -> new TanukiShop.Rules(
						15, 4.0, 0.7, 1L, Set.of("use"), List.of(), 3,
						List.of(668, 672, 667))),
				"excluded S08 id 667 must fail");
		helper.assertTrue(rejectsConfig(() -> new TanukiShop.Rules(
						15, 4.0, 0.7, 1L, Set.of("use"), List.of(), -1, List.of())),
				"negative food slots must fail");
		helper.assertTrue(rejectsConfig(() -> new TanukiShop.Rules(
						15, 4.0, 0.7, 1L, Set.of("use"), List.of(), 0, three)),
				"configured food ids without food slots must fail");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void unshownQuoteCannotBuy(GameTestHelper helper) {
		TanukiShop.configure(TanukiShop.DEFAULTS);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			clear(player);
			Profiles.get(player).current().level = 1;
			int slot = 15;
			int id = TanukiShop.offerId(player, slot);
			ItemDefinitions.Entry entry = GameplayData.items().get(id);
			Item item = G2Items.catalogueItem(id);
			helper.assertTrue(entry != null && item != null,
					"daily food must resolve formal entry and registered item");
			long price = ShopPricing.buyPrice(entry, 4.0);
			Profiles.get(player).credits = price;

			helper.assertFalse(TanukiShop.apply(player, slot),
					"a purchase without a displayed quote must be rejected");
			helper.assertTrue(count(player, item) == 0,
					"unshown rejection must not add an item");
			helper.assertTrue(Profiles.get(player).credits == price,
					"unshown rejection must not deduct credits");

			helper.assertTrue(TanukiShop.label(player, slot).getString().contains("今日食物"),
					"display must build the current-day offer label");
			helper.assertTrue(TanukiShop.apply(player, slot),
					"the displayed quote must allow the purchase");
			helper.assertTrue(count(player, item) == 1,
					"displayed quote purchase must add exactly one item");
			helper.assertTrue(Profiles.get(player).credits == 0L,
					"displayed quote purchase must deduct the exact x4 price");
		} finally {
			TanukiShop.configure(TanukiShop.DEFAULTS);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void mixedOrderIsAtomicAndCannotReplay(GameTestHelper helper) {
		var p = dev.g2xmc.gametest.MockConnection.survival(helper);
		var pos = new net.minecraft.core.BlockPos(1, 1, 1);
		helper.setBlock(pos, dev.g2xmc.workstation.WorkstationBlocks.MARKET);
		var market = helper.absolutePos(pos);
		p.setPos(net.minecraft.world.phys.Vec3.atCenterOf(market).add(0, 1, 0));
		clear(p);
		var pack = p.getInventory();
		var first = new ItemStack(G2Items.catalogueItem(787), 3);
		var second = new ItemStack(G2Items.catalogueItem(805), 2);
		pack.setItem(0, first);
		pack.setItem(11, second);
		pack.setItem(12, new ItemStack(net.minecraft.world.item.Items.NETHERITE_SWORD));
		var profile = Profiles.get(p);
		profile.credits = 1L << 44;
		helper.assertTrue(dev.g2xmc.workstation.WorkstationMenu.openFor(p, market)
				&& p.containerMenu.clickMenuButton(p, TradeMenu.OPEN), "open multi-sale from first page");
		var menu = (TradeMenu)p.containerMenu;
		long start = profile.credits;
		helper.assertTrue(menu.balance() == start && menu.unit(0) == TanukiShop.sellValue(first)
				&& menu.unit(11) > 0 && menu.unit(12) == 0, "prices and full balance");
		var amounts = new byte[36];
		amounts[0] = 1;
		amounts[11] = 2;
		var stale = menu.order(amounts);
		second.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("changed"));
		helper.assertFalse(menu.confirm(p, stale), "component change invalidates entire order");
		helper.assertTrue(profile.credits == start && first.getCount() == 3 && second.getCount() == 2, "no partial mutation");
		profile.credits = Long.MAX_VALUE;
		helper.assertFalse(menu.confirm(p, menu.order(amounts)), "overflow");
		helper.assertTrue(first.getCount() == 3 && second.getCount() == 2, "overflow leaves both stacks");
		profile.credits = start;
		long expected = menu.unit(0) + 2 * menu.unit(11);
		var order = menu.order(amounts);
		helper.assertTrue(menu.confirm(p, order) && menu.receipt() == expected, "one unit and one stack");
		helper.assertFalse(menu.confirm(p, order), "reject replay");
		helper.assertTrue(pack.getItem(0).getCount() == 2 && pack.getItem(11).isEmpty()
				&& profile.credits == start + expected && pack.getItem(12).getCount() == 1, "exact debit and credit");
		helper.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR);
		amounts[11] = 0;
		helper.assertFalse(menu.confirm(p, menu.order(amounts)), "lost market");
		p.closeContainer();
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void batchRecyclingChecksMachineAndBackpackSeparately(GameTestHelper helper) {
		var p = dev.g2xmc.gametest.MockConnection.survival(helper);
		var pos = new net.minecraft.core.BlockPos(1, 1, 1);
		helper.setBlock(pos, dev.g2xmc.registry.G2Blocks.DISASSEMBLY_MACHINE);
		var at = helper.absolutePos(pos);
		p.setPos(net.minecraft.world.phys.Vec3.atCenterOf(at).add(0, 1, 0));
		var machine = (DisassemblyMachineBlockEntity) p.level().getBlockEntity(at);
		var stack = new ItemStack(G2Items.catalogueItem(787), 4);
		machine.setItem(9, stack.copy());
		p.getInventory().setItem(9, stack.copy());
		long amount = DisassemblyMachineBlockEntity.scrapWithGear(p, stack, 75);
		long start = Profiles.get(p).scrap;
		helper.assertTrue(dev.g2xmc.player.DisassemblyMenu.openFor(p, machine)
				&& p.containerMenu.clickMenuButton(p, TradeMenu.STORED), "machine cart");
		var cart = (TradeMenu)p.containerMenu;
		var counts = new byte[36];
		counts[9] = 3;
		machine.removeItem(9, 1);
		helper.assertFalse(cart.confirm(p, cart.order(counts)), "hopper changed stack");
		helper.assertTrue(cart.confirm(p, cart.order(counts)) && machine.getItem(9).isEmpty()
				&& p.getInventory().getItem(9).getCount() == 4, "only machine inventory");
		helper.assertTrue(cart.clickMenuButton(p, 0) && p.containerMenu.clickMenuButton(p, TradeMenu.OPEN), "backpack cart");
		cart = (TradeMenu)p.containerMenu;
		helper.assertTrue(cart.confirm(p, cart.order(counts)) && p.getInventory().getItem(9).getCount() == 1
				&& Profiles.get(p).scrap == start + 6 * amount, "six items with actual bonus");
		p.closeContainer();
		helper.succeed();
	}
}
