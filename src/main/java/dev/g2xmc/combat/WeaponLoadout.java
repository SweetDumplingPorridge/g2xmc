package dev.g2xmc.combat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.world.item.ItemStack;

/**
 * Weapon slots that live outside the inventory: two main weapons, one sidearm
 * and one melee weapon (plan v5 §4.7).
 *
 * <p>This is the "武器模块独立于物品栏" requirement: the active weapon is not the
 * held stack, so combat mode can fire without selecting a hotbar slot, and the
 * hotbar stays reserved for scavenging/interacting.
 *
 * <p>Immutable so it can be stored directly in the player profile attachment
 * without sharing mutable state between the saved and live copies (see the
 * Fabric attachment contract). Out-of-range slots read as {@link ItemStack#EMPTY}.
 * Older profiles saved with three slots load fine: the compact constructor pads
 * the list to {@link #SIZE} with empty stacks.
 */
public record WeaponLoadout(List<ItemStack> slots) {
	/** Total number of slots: two main weapons, one sidearm, one melee. */
	public static final int SIZE = 4;
	/** First main-weapon slot index. */
	public static final int MAIN_FIRST = 0;
	/** How many main-weapon slots exist (0–2 main weapons, plan v5 §4.7). */
	public static final int MAIN_COUNT = 2;
	/** The fixed sidearm slot. */
	public static final int SIDEARM = 2;
	/** The melee slot; its swap time reuses vanilla {@code attack_speed}. */
	public static final int MELEE = 3;

	public static final Codec<WeaponLoadout> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			// OPTIONAL_CODEC, not CODEC: an empty slot is ItemStack.EMPTY (air), and the
			// plain ItemStack codec refuses to encode air ("Item must not be
			// minecraft:air"). Empty slots are the normal state of a fresh loadout, so
			// they must round-trip through the persistent attachment.
			ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("slots", List.of())
					.forGetter(loadout -> loadout.slots))
			.apply(instance, WeaponLoadout::new));

	public WeaponLoadout {
		List<ItemStack> copy = new ArrayList<>(SIZE);
		for (int i = 0; i < SIZE; i++) {
			copy.add(i < slots.size() ? slots.get(i).copy() : ItemStack.EMPTY);
		}
		slots = Collections.unmodifiableList(copy);
	}

	public static WeaponLoadout empty() {
		return new WeaponLoadout(List.of());
	}

	public ItemStack get(int slot) {
		if (slot < 0 || slot >= SIZE) {
			return ItemStack.EMPTY;
		}
		return slots.get(slot);
	}

	/** Returns a new loadout with one slot replaced; the stored stacks are copied. */
	public WeaponLoadout with(int slot, ItemStack stack) {
		if (slot < 0 || slot >= SIZE) {
			return this;
		}
		List<ItemStack> next = new ArrayList<>(slots);
		next.set(slot, stack == null ? ItemStack.EMPTY : stack.copy());
		return new WeaponLoadout(next);
	}

	/** Index of the first non-empty weapon slot, or -1. */
	public int firstOccupied() {
		for (int i = 0; i < SIZE; i++) {
			if (!slots.get(i).isEmpty()) {
				return i;
			}
		}
		return -1;
	}

	/** True when {@code slot} is one of the two main-weapon slots. */
	public static boolean isMain(int slot) {
		return slot >= MAIN_FIRST && slot < MAIN_FIRST + MAIN_COUNT;
	}

	/**
	 * How many main weapons are carried (0–2).
	 *
	 * <p>Plan v5 §4.7 gives a movement/stamina compensation for carrying fewer
	 * than two; the count is the input that decision needs, so it lives here
	 * rather than being recomputed by every caller.
	 */
	public int mainWeaponCount() {
		int count = 0;
		for (int i = MAIN_FIRST; i < MAIN_FIRST + MAIN_COUNT; i++) {
			if (!slots.get(i).isEmpty()) {
				count++;
			}
		}
		return count;
	}

	/**
	 * Next occupied slot after {@code current}, wrapping around.
	 *
	 * @return {@code current} when it is the only occupied slot, or -1 when the
	 *         loadout is empty
	 */
	public int nextOccupied(int current) {
		for (int step = 1; step <= SIZE; step++) {
			int candidate = Math.floorMod(current + step, SIZE);
			if (!slots.get(candidate).isEmpty()) {
				return candidate;
			}
		}
		return -1;
	}
}
