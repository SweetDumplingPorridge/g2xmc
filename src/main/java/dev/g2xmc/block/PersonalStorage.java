package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * 每名玩家独立的持久仓库。
 *
 * <p>已证实规则：每级 150 格（docs/内容清单）。升级上限、费用和货币没有原作证据，
 * 这里是 owner 授权的可配置 MC 适配：默认 4 级、每级 3500 信用点，可用 JVM 属性覆盖。
 * 写操作对普通玩家开放，仍由服务端校验容量、空槽和扣款。
 *
 * <p>统一菜单索引：0 = 存入主手；1..capacity = 取出对应槽；capacity + 1 = 升级。
 * 每个仓库槽保存整堆物品，取出只进入主背包的空槽，不拆分、不自动合并，以避免复制。
 */
public final class PersonalStorage {
	public static final int SLOTS_PER_LEVEL_DEFAULT = 150;
	public static final int MAX_LEVEL_DEFAULT = 4;
	public static final long UPGRADE_COST_DEFAULT = 3500L;

	public static final String SLOTS_PROPERTY = "g2xmc.personalStorage.slotsPerLevel";
	public static final String MAX_LEVEL_PROPERTY = "g2xmc.personalStorage.maxLevel";
	public static final String UPGRADE_COST_PROPERTY = "g2xmc.personalStorage.upgradeCost";

	public static final int DEPOSIT_INDEX = 0;

	public static final Codec<PersonalStorage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("level", 1).forGetter(PersonalStorage::level),
			ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("slots", List.of())
					.forGetter(PersonalStorage::encodedSlots)
	).apply(instance, PersonalStorage::fromCodec));

	public static final AttachmentType<PersonalStorage> ATTACHMENT = AttachmentRegistry
			.<PersonalStorage>builder()
			.persistent(CODEC)
			.copyOnDeath()
			.initializer(PersonalStorage::new)
			.buildAndRegister(G2xmc.id("personal_storage"));

	private int level;
	private final ArrayList<ItemStack> slots = new ArrayList<>();

	public PersonalStorage() {
		level = 1;
	}

	public static void init() {
		// 触发 Attachment 类型在注册表冻结前完成注册。
	}

	public static int slotsPerLevel() {
		int value = Integer.getInteger(SLOTS_PROPERTY, SLOTS_PER_LEVEL_DEFAULT);
		return value > 0 ? value : SLOTS_PER_LEVEL_DEFAULT;
	}

	public static int maxLevel() {
		int value = Integer.getInteger(MAX_LEVEL_PROPERTY, MAX_LEVEL_DEFAULT);
		return value >= 0 ? value : MAX_LEVEL_DEFAULT;
	}

	public static long upgradeCost() {
		long value = Long.getLong(UPGRADE_COST_PROPERTY, UPGRADE_COST_DEFAULT);
		return value >= 0L ? value : UPGRADE_COST_DEFAULT;
	}

	/** 统一菜单条目数：存入 + 全部仓库格 + 升级。 */
	public static int size(ServerPlayer player) {
		if (player == null) {
			return 0;
		}
		return storage(player).capacity() + 2;
	}

	public static Component label(ServerPlayer player, int index) {
		if (player == null) {
			return Component.empty();
		}
		PersonalStorage storage = storage(player);
		int capacity = storage.capacity();
		if (index == DEPOSIT_INDEX) {
			return Component.literal("存入主手物品");
		}
		if (index > DEPOSIT_INDEX && index <= capacity) {
			ItemStack stack = storage.item(index - 1);
			if (stack.isEmpty()) {
				return Component.literal("空仓库槽 " + index);
			}
			return Component.literal(stack.getCount() + "× ").append(stack.getHoverName());
		}
		if (index == capacity + 1) {
			if (storage.level >= maxLevel()) {
				return Component.literal("仓库已满级 (Lv." + storage.level + ")");
			}
			return Component.literal("升级仓库 Lv." + (storage.level + 1)
					+ "，费用 " + upgradeCost() + " 信用点");
		}
		return Component.empty();
	}

	public static boolean apply(ServerPlayer player, int index) {
		if (player == null) {
			return false;
		}
		PersonalStorage storage = storage(player);
		int capacity = storage.capacity();
		if (index == DEPOSIT_INDEX) {
			return deposit(player, player.getInventory().getSelectedSlot());
		}
		if (index > DEPOSIT_INDEX && index <= capacity) {
			return withdraw(player, storage, index - 1);
		}
		if (index == capacity + 1) {
			return upgrade(player, storage);
		}
		return false;
	}

	private static PersonalStorage storage(ServerPlayer player) {
		return player.getAttachedOrCreate(ATTACHMENT, PersonalStorage::new);
	}

	/** Display copies only. Keep the server's original name, components and stack in storage. */
	public static ItemStack preview(ServerPlayer player, int index) {
		PersonalStorage storage = storage(player);
		if (index == DEPOSIT_INDEX) return new ItemStack(net.minecraft.world.item.Items.HOPPER);
		if (index > storage.capacity()) return new ItemStack(net.minecraft.world.item.Items.CHEST);
		return storage.item(index - 1).copy();
	}

	public static boolean deposit(ServerPlayer player, int source) {
		if (source < 0 || source >= Inventory.INVENTORY_SIZE) return false;
		var storage = storage(player);
		int capacity = storage.capacity();
		ItemStack hand = player.getInventory().getItem(source);
		if (hand.isEmpty()) {
			return false;
		}
		int slot = storage.firstEmpty(capacity);
		if (slot < 0) {
			return false;
		}
		player.getInventory().setItem(source, ItemStack.EMPTY);
		storage.put(slot, hand);
		player.setAttached(ATTACHMENT, storage);
		return true;
	}

	private static boolean withdraw(ServerPlayer player, PersonalStorage storage, int slot) {
		if (slot < 0 || slot >= storage.capacity()) {
			return false;
		}
		ItemStack moved = storage.item(slot);
		if (moved.isEmpty()) {
			return false;
		}
		Inventory inventory = player.getInventory();
		int target = -1;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			if (inventory.getItem(i).isEmpty()) {
				target = i;
				break;
			}
		}
		if (target < 0) {
			return false;
		}
		// 确认目标格为空后才移除仓库原件，并直接移动同一实例。
		storage.put(slot, ItemStack.EMPTY);
		inventory.setItem(target, moved);
		player.setAttached(ATTACHMENT, storage);
		return true;
	}

	private static boolean upgrade(ServerPlayer player, PersonalStorage storage) {
		if (storage.level >= maxLevel()) {
			return false;
		}
		long cost = upgradeCost();
		var profile = Profiles.get(player);
		if (!dev.g2xmc.player.Economy.spend(profile, dev.g2xmc.data.EconomyRules.Currency.CREDITS, cost)) {
			return false;
		}
		storage.level++;
		player.setAttached(ATTACHMENT, storage);
		dev.g2xmc.player.CreditSpendReward.record(player, cost);
		return true;
	}

	private int level() {
		return level;
	}

	private int capacity() {
		long capacity = (long) slotsPerLevel() * Math.max(1, level);
		return (int) Math.min(capacity, (long) Integer.MAX_VALUE - 2L);
	}

	private List<ItemStack> encodedSlots() {
		int end = slots.size();
		while (end > 0 && slots.get(end - 1).isEmpty()) {
			end--;
		}
		if (end == 0) {
			return List.of();
		}
		return List.copyOf(slots.subList(0, end));
	}

	private static PersonalStorage fromCodec(int level, List<ItemStack> loaded) {
		PersonalStorage storage = new PersonalStorage();
		int safeLevel = Math.max(1, level);
		int perLevel = slotsPerLevel();
		if (loaded != null && !loaded.isEmpty()) {
			long needed = (loaded.size() + (long) perLevel - 1L) / perLevel;
			if (needed > Integer.MAX_VALUE) {
				needed = Integer.MAX_VALUE;
			}
			safeLevel = Math.max(safeLevel, (int) needed);
		}
		storage.level = safeLevel;
		if (loaded != null) {
			for (ItemStack stack : loaded) {
				storage.slots.add(stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack);
			}
		}
		storage.trimTrailingEmpty();
		return storage;
	}

	private ItemStack item(int slot) {
		if (slot < 0 || slot >= slots.size()) {
			return ItemStack.EMPTY;
		}
		return slots.get(slot);
	}

	private int firstEmpty(int capacity) {
		int present = Math.min(slots.size(), capacity);
		for (int i = 0; i < present; i++) {
			if (slots.get(i).isEmpty()) {
				return i;
			}
		}
		return present < capacity ? present : -1;
	}

	private void put(int slot, ItemStack stack) {
		if (slot < 0) {
			throw new IllegalArgumentException("slot");
		}
		while (slots.size() <= slot) {
			slots.add(ItemStack.EMPTY);
		}
		slots.set(slot, stack == null ? ItemStack.EMPTY : stack);
		trimTrailingEmpty();
	}

	private void trimTrailingEmpty() {
		int end = slots.size();
		while (end > 0 && slots.get(end - 1).isEmpty()) {
			end--;
		}
		if (end < slots.size()) {
			slots.subList(end, slots.size()).clear();
		}
	}
}
