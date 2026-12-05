package dev.g2xmc.combat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.world.item.ItemStack;

/**
 * Three weapon slots that live outside the inventory.
 *
 * <p>This is the "武器模块独立于物品栏" requirement: the active weapon is not the
 * held stack, so combat mode can fire without selecting a hotbar slot, and the
 * hotbar stays reserved for scavenging/interacting.
 *
 * <p>Immutable so it can be stored directly in the player profile attachment
 * without sharing mutable state between the saved and live copies (see the
 * Fabric attachment contract). Out-of-range slots read as {@link ItemStack#EMPTY}.
 */
public record WeaponLoadout(List<ItemStack> slots) {
	public static final int SIZE = 3;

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
}
