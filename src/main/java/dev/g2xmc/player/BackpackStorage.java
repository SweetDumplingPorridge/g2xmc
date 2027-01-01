package dev.g2xmc.player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.equipment.GearBonus;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative extra backpack slots for original equipment channel 49.
 *
 * <p>The attachment stores real ItemStacks independently of the vanilla
 * inventory. Capacity is derived from the currently worn gear. Items in slots
 * beyond the current capacity remain persisted as overflow and may only be
 * withdrawn, never deposited into. The attachment is not exposed to the combat
 * backpack menu and does not resize the vanilla inventory.
 */
public final class BackpackStorage {
	public static final int CHANNEL_49 = 49;
	public static final int MAX_SLOTS = 54;

	private static final Codec<List<ItemStack>> SLOTS_CODEC = ItemStack.OPTIONAL_CODEC
			.listOf(0, MAX_SLOTS)
			.comapFlatMap(BackpackStorage::validate, java.util.function.Function.identity());

	public static final Codec<BackpackStorage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			SLOTS_CODEC.optionalFieldOf("slots", List.of())
					.forGetter(BackpackStorage::encodedSlots)
	).apply(instance, BackpackStorage::new));

	public static final AttachmentType<BackpackStorage> ATTACHMENT = AttachmentRegistry
			.<BackpackStorage>builder()
			.persistent(CODEC)
			.copyOnDeath()
			.initializer(BackpackStorage::empty)
			.buildAndRegister(G2xmc.id("channel49_backpack"));

	private final List<ItemStack> slots;

	public enum Outcome {
		STORED,
		WITHDRAWN,
		NO_PLAYER,
		LOCKED_IN_COMBAT,
		NO_CAPACITY,
		INVALID_SLOT,
		EMPTY_SOURCE,
		EMPTY_STORAGE,
		INVALID_SOURCE,
		NO_ROOM,
		INVENTORY_FULL
	}

	public record MoveResult(Outcome outcome, int moved) {
		public boolean changed() {
			return moved > 0;
		}
	}

	public record Transfer(Outcome outcome, int moved, BackpackStorage storage) {
	}

	private BackpackStorage(List<ItemStack> input) {
		if (input == null || input.size() > MAX_SLOTS) {
			throw new IllegalArgumentException("backpack has too many slots");
		}
		List<ItemStack> copy = new ArrayList<>(MAX_SLOTS);
		for (int i = 0; i < MAX_SLOTS; i++) {
			ItemStack stack = i < input.size() ? input.get(i) : ItemStack.EMPTY;
			copy.add(stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
		}
		this.slots = Collections.unmodifiableList(copy);
	}

	public static void init() {
		// Force this class to load before the attachment registry freezes.
	}

	public static BackpackStorage empty() {
		return new BackpackStorage(List.of());
	}

	public static BackpackStorage of(ServerPlayer player) {
		if (player == null) {
			return empty();
		}
		BackpackStorage storage = player.getAttached(ATTACHMENT);
		return storage == null ? empty() : storage;
	}

	public static int capacity(ServerPlayer player) {
		if (player == null) return 0;
		double slots = GearBonus.value(player, CHANNEL_49)
				+ dev.g2xmc.talent.TalentModifiers.effect(player, "S_17_backpack_gain");
		if (dev.g2xmc.equipment.GearSlots.hasBackpack(player)) {
			slots += dev.g2xmc.talent.TalentModifiers.effect(player, "S_17_backpack_gain_bagequip_only");
		} else {
			// #14 has an unconditional +4 in its text despite sharing #36's decoded column.
			slots += 4 * dev.g2xmc.talent.TalentActions.rank(player, 14);
		}
		return capacityForRaw(slots);
	}

	public static int capacityForRaw(double raw) {
		if (!(raw > 0.0) || !Double.isFinite(raw)) {
			return 0;
		}
		double whole = Math.floor(raw);
		if (whole >= MAX_SLOTS) {
			return MAX_SLOTS;
		}
		return (int) whole;
	}

	private static int clampCapacity(int capacity) {
		if (capacity <= 0) {
			return 0;
		}
		return Math.min(capacity, MAX_SLOTS);
	}

	public ItemStack stack(int slot) {
		if (slot < 0 || slot >= MAX_SLOTS) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slots.get(slot);
		return stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
	}

	/** Includes overflow left after removing a capacity bonus. Only remove accepted drops. */
	public static int dropForRecall(ServerPlayer player, java.util.function.Predicate<ItemStack> drop) {
		var storage = of(player);
		if (storage.isEmpty()) return 0;
		var next = new ArrayList<>(storage.slots);
		int dropped = 0;
		for (int slot = 0; slot < next.size(); slot++) {
			if (!next.get(slot).isEmpty() && drop.test(storage.stack(slot))) {
				next.set(slot, ItemStack.EMPTY);
				dropped++;
			}
		}
		if (dropped > 0) player.setAttached(ATTACHMENT, new BackpackStorage(next));
		return dropped;
	}

	public boolean isEmpty() {
		for (ItemStack stack : slots) {
			if (!stack.isEmpty()) {
				return false;
			}
		}
		return true;
	}

	private static DataResult<List<ItemStack>> validate(List<ItemStack> list) {
		if (list == null || list.size() > MAX_SLOTS) {
			return DataResult.error(() -> "backpack has too many slots");
		}
		for (ItemStack stack : list) {
			if (stack == null) {
				return DataResult.error(() -> "backpack contains a null stack");
			}
			if (!stack.isEmpty() && (stack.getCount() <= 0 || stack.getCount() > stack.getMaxStackSize())) {
				return DataResult.error(() -> "backpack contains an invalid stack count");
			}
		}
		return DataResult.success(list);
	}

	private List<ItemStack> encodedSlots() {
		int last = -1;
		for (int i = 0; i < slots.size(); i++) {
			if (!slots.get(i).isEmpty()) {
				last = i;
			}
		}
		if (last < 0) {
			return List.of();
		}
		List<ItemStack> out = new ArrayList<>(last + 1);
		for (int i = 0; i <= last; i++) {
			ItemStack stack = slots.get(i);
			out.add(stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
		}
		return out;
	}

	private List<ItemStack> copySlots() {
		List<ItemStack> copy = new ArrayList<>(MAX_SLOTS);
		for (ItemStack stack : slots) {
			copy.add(stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
		}
		return copy;
	}

	/** The server has validated the swap against the previous capacity. Shrinking a bag can leave overflow. */
	public BackpackStorage withSwap(int index, ItemStack replacement) {
		var next = new ArrayList<>(slots);
		next.set(index, replacement);
		return new BackpackStorage(next);
	}

	public static MoveResult store(ServerPlayer player, int inventorySlot) {
		if (player == null || !player.isAlive()) {
			return new MoveResult(Outcome.NO_PLAYER, 0);
		}
		if (CombatState.isActive(player.getUUID())) {
			return new MoveResult(Outcome.LOCKED_IN_COMBAT, 0);
		}
		Transfer transfer = of(player).deposit(player.getInventory(), capacity(player), inventorySlot);
		if (transfer.storage() != null) {
			player.setAttached(ATTACHMENT, transfer.storage());
		}
		return new MoveResult(transfer.outcome(), transfer.moved());
	}

	public static MoveResult take(ServerPlayer player, int storageSlot) {
		if (player == null || !player.isAlive()) {
			return new MoveResult(Outcome.NO_PLAYER, 0);
		}
		if (CombatState.isActive(player.getUUID())) {
			return new MoveResult(Outcome.LOCKED_IN_COMBAT, 0);
		}
		Transfer transfer = of(player).withdraw(player.getInventory(), storageSlot);
		if (transfer.storage() != null) {
			player.setAttached(ATTACHMENT, transfer.storage());
		}
		return new MoveResult(transfer.outcome(), transfer.moved());
	}

	/**
	 * Moves from one inventory slot into the first usable backpack slots.
	 * Only slots below {@code capacity} may receive items.
	 */
	public Transfer deposit(Inventory inventory, int capacity, int inventorySlot) {
		Objects.requireNonNull(inventory, "inventory");
		int usable = clampCapacity(capacity);
		if (usable <= 0) {
			return new Transfer(Outcome.NO_CAPACITY, 0, null);
		}
		if (inventorySlot < 0 || inventorySlot >= Inventory.INVENTORY_SIZE) {
			return new Transfer(Outcome.INVALID_SLOT, 0, null);
		}
		ItemStack source = inventory.getItem(inventorySlot);
		if (source.isEmpty()) {
			return new Transfer(Outcome.EMPTY_SOURCE, 0, null);
		}
		if (source.getCount() > source.getMaxStackSize()) {
			return new Transfer(Outcome.INVALID_SOURCE, 0, null);
		}

		List<ItemStack> next = copySlots();
		ItemStack remaining = source.copy();
		int moved = 0;

		for (int i = 0; i < usable && !remaining.isEmpty(); i++) {
			ItemStack dest = next.get(i);
			if (dest.isEmpty()) {
				next.set(i, remaining.copy());
				moved += remaining.getCount();
				remaining.setCount(0);
				break;
			}
			if (!ItemStack.isSameItemSameComponents(dest, remaining)) {
				continue;
			}
			int room = Math.min(dest.getMaxStackSize(), remaining.getMaxStackSize()) - dest.getCount();
			if (room <= 0) {
				continue;
			}
			int take = Math.min(room, remaining.getCount());
			dest.grow(take);
			remaining.shrink(take);
			moved += take;
		}

		if (moved <= 0) {
			return new Transfer(Outcome.NO_ROOM, 0, null);
		}

		source.shrink(moved);
		if (source.isEmpty()) {
			inventory.setItem(inventorySlot, ItemStack.EMPTY);
		}
		return new Transfer(Outcome.STORED, moved, new BackpackStorage(next));
	}

	/**
	 * Withdraws any occupied slot, including overflow slots above the current
	 * capacity. Only the amount actually accepted by the inventory is removed.
	 */
	public Transfer withdraw(Inventory inventory, int storageSlot) {
		Objects.requireNonNull(inventory, "inventory");
		if (storageSlot < 0 || storageSlot >= MAX_SLOTS) {
			return new Transfer(Outcome.INVALID_SLOT, 0, null);
		}
		ItemStack stored = slots.get(storageSlot);
		if (stored.isEmpty()) {
			return new Transfer(Outcome.EMPTY_STORAGE, 0, null);
		}

		ItemStack moving = stored.copy();
		int before = moving.getCount();
		// Inventory.add discards overflow for creative players. Transfer only
		// real room in the 36 ordinary inventory slots, including in creative.
		for (int pass = 0; pass < 2 && !moving.isEmpty(); pass++) {
			for (int i = 0; i < Inventory.INVENTORY_SIZE && !moving.isEmpty(); i++) {
				ItemStack target = inventory.getItem(i);
				if (target.isEmpty()) {
					if (pass == 1) {
						inventory.setItem(i, moving.copy());
						moving.setCount(0);
					}
				} else if (pass == 0 && ItemStack.isSameItemSameComponents(target, moving)) {
					int count = Math.min(target.getMaxStackSize() - target.getCount(), moving.getCount());
					if (count > 0) {
						ItemStack merged = target.copy();
						merged.grow(count);
						inventory.setItem(i, merged);
						moving.shrink(count);
					}
				}
			}
		}
		int moved = before - moving.getCount();
		if (moved <= 0) {
			return new Transfer(Outcome.INVENTORY_FULL, 0, null);
		}

		List<ItemStack> next = copySlots();
		ItemStack left = stored.copy();
		left.shrink(moved);
		next.set(storageSlot, left.isEmpty() ? ItemStack.EMPTY : left);
		return new Transfer(Outcome.WITHDRAWN, moved, new BackpackStorage(next));
	}
}
