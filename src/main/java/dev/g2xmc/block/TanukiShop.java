// src/main/java/dev/g2xmc/block/TanukiShop.java
package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.FormalS08FoodTable;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.data.ShopPricing;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Items;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative Tanuki shop inventory and transactions.
 *
 * <p>Prices follow the decoded formal tables: equipment uses rarity money base
 * times money_rate, other sections use the table price. The original tables do
 * not define shop rounding, the stock draw algorithm, level-scaled slot count,
 * the three food slots, the daily refresh boundary or category-sale UI; those
 * are owner-authorized MC configuration and are kept in Rules or implemented
 * as deterministic helpers.
 *
 * <p>Default layout is 15 x player level stock slots, then three fixed daily
 * food slots chosen from the eleven formal S08 food ids, then one sell slot.
 * Food uses the same base x4 buy price. A purchase is rejected when the day
 * changed after the slot was last labelled, preventing a stale-day misbuy.
 */
public final class TanukiShop {
	private static final Set<String> FORMAL_SECTIONS =
			Set.of("equipment", "use", "misc", "upgrade_mods");
	private static final long GOLDEN = 0x9E3779B97F4A7C15L;
	private static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Long> DISPLAY_DAY =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(dev.g2xmc.G2xmc.id("shop_display_day"));

	public static void init() {
		// Register the transient per-player display gate during mod initialization.
	}

	/** Daily stock is deterministic for this player, day, level and ruleset. */
	public static final class Quote {
		private final java.util.UUID owner;
		private final long day;
		private final int stock;
		private final Rules terms;
		private final ItemStack hand;

		private Quote(ServerPlayer player) {
			owner = player.getUUID();
			day = shoppingDay(player);
			terms = rules;
			stock = stockSlots(player, terms);
			hand = player.getMainHandItem().copy();
		}

		public boolean apply(ServerPlayer player, int slot) {
			if (!owner.equals(player.getUUID()) || day != shoppingDay(player)
					|| !terms.equals(rules) || stock != stockSlots(player, terms)) return false;
			int sell = DailyShopRotation.sellSlot(stock, terms.foodSlots());
			if (slot == sell) {
				return ItemStack.matches(hand, player.getMainHandItem()) && sellMainHand(player, terms);
			}
			return slot >= 0 && slot < sell && buy(player, slot, terms, stock);
		}
	}

	public static Quote capture(ServerPlayer player) {
		return new Quote(player);
	}


	/** Configurable shop rules. Empty goods means all priced formal table entries. */
	public record Rules(int stockSlots, double buyMultiplier, double sellMultiplier,
			long minSell, Set<String> sections, List<Integer> goods, int foodSlots,
			List<Integer> foodIds) {
		/** Legacy rule shape without daily food slots, kept for old configs/tests. */
		public Rules(int stockSlots, double buyMultiplier, double sellMultiplier,
				long minSell, Set<String> sections, List<Integer> goods) {
			this(stockSlots, buyMultiplier, sellMultiplier, minSell, sections, goods,
					0, List.of());
		}

		public Rules {
			if (stockSlots < 1 || stockSlots > 256) {
				throw new IllegalArgumentException("stockSlots must be in [1, 256]");
			}
			if (!Double.isFinite(buyMultiplier) || buyMultiplier <= 0.0) {
				throw new IllegalArgumentException("buyMultiplier must be finite and > 0");
			}
			if (!Double.isFinite(sellMultiplier) || sellMultiplier < 0.0) {
				throw new IllegalArgumentException("sellMultiplier must be finite and >= 0");
			}
			if (minSell < 1L) {
				throw new IllegalArgumentException("minSell must be >= 1");
			}
			sections = Set.copyOf(Objects.requireNonNull(sections, "sections"));
			for (String section : sections) {
				if (!FORMAL_SECTIONS.contains(section)) {
					throw new IllegalArgumentException("unknown section " + section);
				}
			}
			goods = List.copyOf(Objects.requireNonNull(goods, "goods"));
			for (Integer id : goods) {
				if (id == null || id < 1 || id > ItemDefinitions.MAX_GLOBAL_ID) {
					throw new IllegalArgumentException("invalid formal item id " + id);
				}
			}
			if (new HashSet<>(goods).size() != goods.size()) {
				throw new IllegalArgumentException("duplicate formal item id");
			}
			if (foodSlots < 0 || foodSlots > 16) {
				throw new IllegalArgumentException("foodSlots must be in [0, 16]");
			}
			foodIds = List.copyOf(Objects.requireNonNull(foodIds, "foodIds"));
			if ((foodSlots == 0) != foodIds.isEmpty()) {
				throw new IllegalArgumentException(
						"foodSlots and foodIds must both be set or both empty");
			}
			if (foodSlots > foodIds.size()) {
				throw new IllegalArgumentException("foodSlots exceeds configured foodIds");
			}
			Set<Integer> seenFood = new HashSet<>();
			for (Integer id : foodIds) {
				if (id == null || id < 1 || id > ItemDefinitions.MAX_GLOBAL_ID) {
					throw new IllegalArgumentException("invalid formal food id " + id);
				}
				if (!seenFood.add(id)) {
					throw new IllegalArgumentException("duplicate formal food id " + id);
				}
				if (!FormalS08FoodTable.EXPECTED_GLOBAL_IDS.contains(id)) {
					throw new IllegalArgumentException("id is not a formal S08 food: " + id);
				}
			}
		}
	}

	public static final Rules DEFAULTS = new Rules(
			15, 4.0, 0.7, 1L, FORMAL_SECTIONS, List.of(), 3,
			FormalS08FoodTable.EXPECTED_GLOBAL_IDS);

	private record OfferIndex(Rules rules, List<ItemDefinitions.Entry> candidates,
			List<ItemDefinitions.Entry> foodCandidates) {
		private OfferIndex {
			candidates = List.copyOf(candidates);
			foodCandidates = List.copyOf(foodCandidates);
		}
	}

	private record Offer(ItemDefinitions.Entry entry, boolean dailyFood) {
	}

	private record Sale(int slot, int count, long payout) {
	}

	private static volatile Rules rules = DEFAULTS;
	private static volatile OfferIndex offerIndex;

	private TanukiShop() {
	}

	public static Rules rules() {
		return rules;
	}

	/** Server-thread configuration; call during startup or from an admin command. */
	public static void configure(Rules next) {
		rules = Objects.requireNonNull(next, "rules");
	}

	public static int size(ServerPlayer player) {
		Objects.requireNonNull(player, "player");
		Rules current = rules;
		int stock = stockSlots(player, current);
		return DailyShopRotation.slotCount(stock, current.foodSlots());
	}

	public static int sellSlot(ServerPlayer player) {
		Objects.requireNonNull(player, "player");
		Rules current = rules;
		return DailyShopRotation.sellSlot(stockSlots(player, current),
				current.foodSlots());
	}

	public static ItemStack preview(ServerPlayer player, int slot) {
		var current = rules;
		int stock = stockSlots(player, current);
		if (slot == DailyShopRotation.sellSlot(stock, current.foodSlots())) return player.getMainHandItem().copy();
		Offer offer = offerAt(player, slot, current, stock);
		return offer == null ? ItemStack.EMPTY : createOffer(offer.entry(), equipmentSeed(player, slot, offer.entry()));
	}

	public static Component label(ServerPlayer player, int slot) {
		Objects.requireNonNull(player, "player");
		Rules current = rules;
		int stock = stockSlots(player, current);
		int sell = DailyShopRotation.sellSlot(stock, current.foodSlots());
		if (slot < 0 || slot > sell) {
			return Component.empty();
		}
		noteDisplayedDay(player, shoppingDay(player));
		if (slot == sell) {
			ItemStack hand = player.getMainHandItem();
			if (hand.isEmpty()) {
				return Component.literal("出售主手：空");
			}
			ItemDefinitions.Entry entry = formalEntry(hand);
			if (entry == null || sellPrice(entry, current) <= 0L) {
				return Component.literal("出售主手：不可出售");
			}
			return Component.literal("出售主手 " + hand.getHoverName().getString()
					+ " ×1，获得 " + sellPrice(entry, current) + " 信用点");
		}
		Offer offer = offerAt(player, slot, current, stock);
		if (offer == null) {
			return Component.literal(slot < stock ? "今日无商品" : "今日无食物");
		}
		ItemDefinitions.Entry entry = offer.entry();
		String prefix = offer.dailyFood() ? "今日食物 " : "购买 ";
		return Component.literal(prefix + entry.name() + " ×1，价格 "
				+ buyPrice(entry, current) + " 信用点");
	}

	public static boolean apply(ServerPlayer player, int slot) {
		Objects.requireNonNull(player, "player");
		Rules current = rules;
		int stock = stockSlots(player, current);
		int sell = DailyShopRotation.sellSlot(stock, current.foodSlots());
		if (slot < 0 || slot > sell) {
			return false;
		}
		if (slot == sell) {
			return sellMainHand(player, current);
		}
		if (!Objects.equals(player.getAttached(DISPLAY_DAY), shoppingDay(player))) {
			return false;
		}
		return buy(player, slot, current, stock);
	}

	/**
	 * Sells every sellable formal item in the main inventory. Pass a formal
	 * section name to sell only that category, or "all"/null for all categories.
	 */
	public static boolean sellAll(ServerPlayer player, String section) {
		Objects.requireNonNull(player, "player");
		if (section != null && !"all".equals(section)
				&& !FORMAL_SECTIONS.contains(section)) {
			throw new IllegalArgumentException("unknown sell section " + section);
		}
		Rules current = rules;
		var inventory = player.getInventory();
		int slots = Math.min(36, inventory.getContainerSize());
		long total = 0L;
		List<Sale> sales = new ArrayList<>();
		for (int slot = 0; slot < slots; slot++) {
			ItemStack stack = inventory.getItem(slot);
			ItemDefinitions.Entry entry = formalEntry(stack);
			if (entry == null) {
				continue;
			}
			if (section != null && !"all".equals(section)
					&& !section.equals(entry.section())) {
				continue;
			}
			long perItem = sellPrice(entry, current);
			if (perItem <= 0L) {
				continue;
			}
			long payout;
			try {
				payout = Math.multiplyExact(perItem, (long) stack.getCount());
				total = Math.addExact(total, payout);
			} catch (ArithmeticException overflow) {
				return false;
			}
			sales.add(new Sale(slot, stack.getCount(), payout));
		}
		if (sales.isEmpty() || total <= 0L) {
			return false;
		}
		var profile = Profiles.get(player);
		long balance = Economy.get(profile, EconomyRules.Currency.CREDITS);
		if (total > Long.MAX_VALUE - balance) {
			return false;
		}
		for (Sale sale : sales) {
			ItemStack stack = inventory.getItem(sale.slot());
			ItemStack remaining = stack.copy();
			remaining.shrink(sale.count());
			inventory.setItem(sale.slot(), remaining.isEmpty()
					? ItemStack.EMPTY : remaining);
		}
		long balanceBefore = profile.credits;
		long credited = Economy.add(profile, EconomyRules.Currency.CREDITS, total) - balanceBefore;
		CommissionBoard.progress(player, CommissionBoard.Kind.SELL, credited);
		return true;
	}

	static int offerId(ServerPlayer player, int slot) {
		Objects.requireNonNull(player, "player");
		Rules current = rules;
		Offer offer = offerAt(player, slot, current, stockSlots(player, current));
		return offer == null ? 0 : offer.entry().globalId();
	}

	/** Deterministic offer seed; exposed package-private for factory-path tests. */
	static long offerSeed(ServerPlayer player, int slot) {
		Objects.requireNonNull(player, "player");
		Rules current = rules;
		Offer offer = offerAt(player, slot, current, stockSlots(player, current));
		if (offer == null) {
			throw new IllegalArgumentException("no offer in slot " + slot);
		}
		return equipmentSeed(player, slot, offer.entry());
	}

	static long buyPrice(ItemDefinitions.Entry entry, Rules current) {
		return ShopPricing.buyPrice(entry, current.buyMultiplier());
	}

	public static long sellValue(ItemStack stack) {
		var entry = formalEntry(stack);
		return entry == null || dev.g2xmc.player.RecallLoss.unique(stack) ? 0 : sellPrice(entry, rules);
	}

	static long sellPrice(ItemDefinitions.Entry entry, Rules current) {
		return ShopPricing.sellPrice(entry, current.sellMultiplier(), current.minSell());
	}

	static long shoppingDay(ServerPlayer player) {
		Objects.requireNonNull(player, "player");
		return DailyShopRotation.day(player.level().getOverworldClockTime());
	}

	/** Package-private so tests can simulate a display from a previous day. */
	static void noteDisplayedDay(ServerPlayer player, long day) {
		Objects.requireNonNull(player, "player");
		player.setAttached(DISPLAY_DAY, day);
	}

	private static boolean buy(ServerPlayer player, int slot, Rules current, int stock) {
		Offer offer = offerAt(player, slot, current, stock);
		if (offer == null) {
			return false;
		}
		ItemDefinitions.Entry entry = offer.entry();
		long price = buyPrice(entry, current);
		if (price <= 0L) {
			return false;
		}
		var profile = Profiles.get(player);
		long balance = Economy.get(profile, EconomyRules.Currency.CREDITS);
		if (balance < price) {
			return false;
		}
		ItemStack stack = createOffer(entry, equipmentSeed(player, slot, entry));
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		if (!canFit(player, stack)) {
			return false;
		}
		if (!Economy.spend(profile, EconomyRules.Currency.CREDITS, price)) {
			return false;
		}
		if (!player.getInventory().add(stack)) {
			Economy.add(profile, EconomyRules.Currency.CREDITS, price);
			return false;
		}
		dev.g2xmc.player.CreditSpendReward.record(player, price);
		dev.g2xmc.talent.TalentInventory.market(player, price);
		return true;
	}

	private static boolean sellMainHand(ServerPlayer player, Rules current) {
		ItemStack hand = player.getMainHandItem();
		ItemDefinitions.Entry entry = formalEntry(hand);
		if (entry == null) {
			return false;
		}
		long payout = sellPrice(entry, current);
		if (payout <= 0L) {
			return false;
		}
		var profile = Profiles.get(player);
		long balance = Economy.get(profile, EconomyRules.Currency.CREDITS);
		if (payout > Long.MAX_VALUE - balance) {
			return false;
		}
		ItemStack remaining = hand.copy();
		remaining.shrink(1);
		player.setItemSlot(EquipmentSlot.MAINHAND, remaining.isEmpty()
				? ItemStack.EMPTY : remaining);
		long balanceBefore = profile.credits;
		long credited = Economy.add(profile, EconomyRules.Currency.CREDITS, payout) - balanceBefore;
		CommissionBoard.progress(player, CommissionBoard.Kind.SELL, credited);
		return true;
	}

	private static ItemStack createOffer(ItemDefinitions.Entry entry, long seed) {
		if ("equipment".equals(entry.section())) {
			ItemStack made = GearFactory.create(entry.globalId(), seed);
			if (made == null || made.isEmpty()) {
				return ItemStack.EMPTY;
			}
			ItemStack copy = made.copy();
			copy.setCount(1);
			return copy;
		}
		Item item = G2Items.catalogueItem(entry.globalId());
		return item == null ? ItemStack.EMPTY : new ItemStack(item, 1);
	}

	private static ItemDefinitions.Entry formalEntry(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return null;
		}
		int id = G2Items.catalogueId(stack.getItem());
		if (id <= 0) {
			return null;
		}
		ItemDefinitions.Entry entry = GameplayData.items().get(id);
		return entry != null && entry.money() > 0.0 ? entry : null;
	}

	private static Offer offerAt(ServerPlayer player, int slot, Rules current,
			int stock) {
		if (slot < 0 || slot >= stock + current.foodSlots()) {
			return null;
		}
		OfferIndex index = offers(current);
		if (slot < stock) {
			int count = index.candidates().size();
			if (slot >= count) {
				return null;
			}
			int chosen = DailyShopRotation.dailyIndex(stockSeed(player), slot, count);
			return new Offer(index.candidates().get(chosen), false);
		}
		int ordinal = slot - stock;
		int count = index.foodCandidates().size();
		if (ordinal < 0 || ordinal >= current.foodSlots() || ordinal >= count) {
			return null;
		}
		long foodSeed = DailyShopRotation.foodSeed(stockSeed(player));
		int chosen = DailyShopRotation.dailyIndex(foodSeed, ordinal, count);
		return new Offer(index.foodCandidates().get(chosen), true);
	}

	private static OfferIndex offers(Rules current) {
		OfferIndex cached = offerIndex;
		if (cached != null && cached.rules().equals(current)) {
			return cached;
		}
		synchronized (TanukiShop.class) {
			cached = offerIndex;
			if (cached != null && cached.rules().equals(current)) {
				return cached;
			}
			List<ItemDefinitions.Entry> candidates = new ArrayList<>();
			if (!current.goods().isEmpty()) {
				for (int id : current.goods()) {
					addCandidate(candidates, current, GameplayData.items().get(id));
				}
			} else {
				for (ItemDefinitions.Entry entry : GameplayData.items().entries().values()) {
					addCandidate(candidates, current, entry);
				}
			}
			List<ItemDefinitions.Entry> foodCandidates = new ArrayList<>();
			for (int id : current.foodIds()) {
				addFoodCandidate(foodCandidates, GameplayData.items().get(id));
			}
			OfferIndex built = new OfferIndex(current, candidates, foodCandidates);
			offerIndex = built;
			return built;
		}
	}

	private static void addCandidate(List<ItemDefinitions.Entry> out, Rules current,
			ItemDefinitions.Entry entry) {
		// Valuables are buyback-only. Do not charge for an unavailable evacuation.
		if (entry == null || entry.globalId() == 1516 || (entry.globalId() >= 944 && entry.globalId() <= 1386)
				|| !current.sections().contains(entry.section())
				|| entry.money() <= 0.0 || G2Items.catalogueItem(entry.globalId()) == null) {
			return;
		}
		out.add(entry);
	}

	private static void addFoodCandidate(List<ItemDefinitions.Entry> out,
			ItemDefinitions.Entry entry) {
		if (entry == null || entry.money() <= 0.0
				|| G2Items.catalogueItem(entry.globalId()) == null) {
			return;
		}
		out.add(entry);
	}

	private static int stockSlots(ServerPlayer player, Rules current) {
		int level = Profiles.get(player).current().level;
		return DailyShopRotation.stockSlots(current.stockSlots(), level);
	}

	private static long stockSeed(ServerPlayer player) {
		return DailyShopRotation.seed(player.getUUID(), shoppingDay(player));
	}

	private static long equipmentSeed(ServerPlayer player, int slot,
			ItemDefinitions.Entry entry) {
		return mix64(stockSeed(player) ^ mix64(entry.globalId())
				^ GOLDEN * (slot + 1L));
	}

	private static long mix64(long value) {
		return DailyShopRotation.mix64(value);
	}

	private static boolean canFit(ServerPlayer player, ItemStack stack) {
		int remaining = stack.getCount();
		var inventory = player.getInventory();
		int slots = Math.min(36, inventory.getContainerSize());
		for (int slot = 0; slot < slots && remaining > 0; slot++) {
			ItemStack existing = inventory.getItem(slot);
			if (existing.isEmpty()) {
				remaining -= Math.min(remaining, stack.getMaxStackSize());
			} else if (ItemStack.isSameItemSameComponents(existing, stack)) {
				int room = Math.min(stack.getMaxStackSize(), existing.getMaxStackSize())
						- existing.getCount();
				if (room > 0) {
					remaining -= Math.min(remaining, room);
				}
			}
		}
		return remaining <= 0;
	}
}
