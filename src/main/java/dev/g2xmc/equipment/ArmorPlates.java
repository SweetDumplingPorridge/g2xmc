package dev.g2xmc.equipment;

import java.util.Objects;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Server-side ledger for one formal NewEnumerator9 armour worn in the real chest slot. */
public final class ArmorPlates {
	static final double EPSILON = 1e-9;
	static final double RAW_TO_MC = 0.1;
	static final int CAPACITY_FLAT_CHANNEL = 19;
	static final int CAPACITY_PERCENT_CHANNEL = 20;
	static final int COVERAGE_CHANNEL = 21;
	static final String ARMOR_KIND = "NewEnumerator9";

	private static final EquipmentSlot CHEST = EquipmentSlot.CHEST;

	private ArmorPlates() {
	}

	@FunctionalInterface
	interface SlotWriter {
		void set(ServerPlayer player, EquipmentSlot slot, ItemStack stack);
	}

	private static ItemStack chest(ServerPlayer player) {
		if (player == null) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = player.getItemBySlot(CHEST);
		return stack == null ? ItemStack.EMPTY : stack;
	}

	private static int formalId(ItemStack stack) {
		if (stack == null || stack.isEmpty() || stack.getCount() != 1) {
			return 0;
		}
		int globalId = G2Items.catalogueId(stack.getItem());
		if (globalId <= 0) {
			return 0;
		}
		ItemDefinitions.Entry definition = GameplayData.items().get(globalId);
		if (definition == null || !"equipment".equals(definition.section())
				|| !ARMOR_KIND.equals(definition.kindEnum())) {
			return 0;
		}
		return globalId;
	}

	private static double capacity(java.util.Map<Integer, Double> raw) {
		double value = raw.getOrDefault(CAPACITY_FLAT_CHANNEL, 0.0)
				* (1.0 + raw.getOrDefault(CAPACITY_PERCENT_CHANNEL, 0.0)) * RAW_TO_MC;
		return Double.isFinite(value) && value > 0.0 ? value : 0.0;
	}

	static double capacityFor(ItemStack stack) {
		return formalId(stack) > 0 ? capacity(GearFactory.raw(stack)) : 0.0;
	}

	public static double coverageBonus(ServerPlayer player) {
		return hasWorn(player) ? WornGear.raw(player).getOrDefault(COVERAGE_CHANNEL, 0.0) : 0.0;
	}

	public static boolean hasWorn(ServerPlayer player) {
		return formalId(chest(player)) > 0;
	}

	public static double maximum(ServerPlayer player) {
		if (!hasWorn(player)) return 0.0;
		return capacity(WornGear.raw(player)) * Math.max(0.0,
				1.0 + dev.g2xmc.talent.TalentModifiers.effect(player, "04_armor_max_gain%"));
	}

	public static double remaining(ServerPlayer player) {
		ItemStack stack = chest(player);
		double capacity = maximum(player);
		return capacity <= 0.0 ? 0.0 : current(stack, capacity);
	}

	public static double consume(ServerPlayer player, double units) {
		if (player == null || !Double.isFinite(units) || !(units > 0.0)) {
			return 0.0;
		}
		ItemStack stack = chest(player);
		double capacity = maximum(player);
		if (capacity <= 0.0) {
			return 0.0;
		}
		double available = current(stack, capacity);
		double spent = Math.min(available, units);
		if (!(spent > 0.0)) {
			return 0.0;
		}
		double left = Math.max(0.0, available - spent);
		ArmorPlateState oldState = stack.get(G2Components.ARMOR_PLATE);
		ItemStack next = withState(stack, capacity, left);
		if (!Objects.equals(oldState, next.get(G2Components.ARMOR_PLATE))) {
			player.setItemSlot(CHEST, next);
		}
		return spent;
	}

	/** Clamps malformed or stale component values down to the item-derived capacity. */
	public static void clamp(ServerPlayer player) {
		if (player == null) {
			return;
		}
		ItemStack stack = chest(player);
		double capacity = maximum(player);
		if (capacity <= 0.0) {
			return;
		}
		ArmorPlateState oldState = stack.get(G2Components.ARMOR_PLATE);
		if (oldState == null || (oldState.capacity() == capacity && oldState.remaining() >= 0.0
				&& oldState.remaining() < capacity - EPSILON)) {
			return;
		}
		double remaining = current(stack, capacity);
		ItemStack next = withState(stack, capacity, remaining);
		if (!Objects.equals(oldState, next.get(G2Components.ARMOR_PLATE))) {
			player.setItemSlot(CHEST, next);
		}
	}

	/** Repairs only one currently worn damaged chest piece; inventory, head and offhand are untouched. */
	public static void fieldRepair(ServerPlayer player) {
		double capacity = maximum(player);
		if (capacity > 0) player.setItemSlot(CHEST, withState(chest(player), capacity, remaining(player) + capacity * .5));
	}

	public static boolean repairWorn(ServerPlayer player) {
		return repairWorn(player, (target, slot, stack) -> target.setItemSlot(slot, stack));
	}

	static boolean repairWorn(ServerPlayer player, SlotWriter writer) {
		if (player == null || writer == null) {
			return false;
		}
		ItemStack stack = chest(player);
		double capacity = maximum(player);
		if (capacity <= 0.0) {
			return false;
		}
		ArmorPlateState state = stack.get(G2Components.ARMOR_PLATE);
		if (state == null) {
			return false;
		}
		double remaining = current(stack, capacity);
		if (remaining >= capacity - EPSILON) {
			return false;
		}
		writer.set(player, CHEST, withState(stack, capacity, capacity));
		return true;
	}

	static double current(ItemStack stack, double capacity) {
		ArmorPlateState state = stack.get(G2Components.ARMOR_PLATE);
		if (state == null) {
			return capacity;
		}
		// Preserve the wear ratio when another equipped item changes the maximum.
		double remaining = state.capacity() == capacity ? state.remaining()
				: (state.remaining() / state.capacity()) * capacity;
		if (!Double.isFinite(remaining)) {
			return 0.0;
		}
		return Math.max(0.0, Math.min(capacity, remaining));
	}

	private static ItemStack withState(ItemStack source, double capacity, double remaining) {
		ItemStack copy = source.copy();
		double clamped = Math.max(0.0, Math.min(capacity, remaining));
		if (clamped >= capacity - EPSILON) {
			copy.remove(G2Components.ARMOR_PLATE);
		} else {
			copy.set(G2Components.ARMOR_PLATE, new ArmorPlateState(capacity, clamped));
		}
		return copy;
	}
}
