package dev.g2xmc.combat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Objects;
import com.mojang.serialization.Dynamic;
import dev.g2xmc.player.SchemaCompat;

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
 * Older profiles saved with three slots load fine: the constructor pads
 * the list to {@link #SIZE} with empty stacks.
 */
public final class WeaponLoadout {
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

	private static final Codec<WeaponLoadout> RECORD = RecordCodecBuilder.<WeaponLoadout>create(instance -> instance.group(
			// OPTIONAL_CODEC, not CODEC: an empty slot is ItemStack.EMPTY (air), and the
			// plain ItemStack codec refuses to encode air ("Item must not be
			// minecraft:air"). Empty slots are the normal state of a fresh loadout, so
			// they must round-trip through the persistent attachment.
			ItemStack.OPTIONAL_CODEC.listOf(0, SIZE).optionalFieldOf("slots", List.of())
					.forGetter(loadout -> loadout.slots))
			.apply(instance, WeaponLoadout::new));

	public static final Codec<WeaponLoadout> CODEC = SchemaCompat.preservingUnknown(RECORD, Set.of("slots"),
			WeaponLoadout::unknownFields, WeaponLoadout::unknownFields);

	private final List<ItemStack> slots;
	/** Fields of a newer schema, preserved so a save cannot downgrade them away. */
	private Map<String, Dynamic<?>> unknownFields = Map.of();

	public WeaponLoadout(List<ItemStack> slots) {
		this(slots, Map.of());
	}

	private WeaponLoadout(List<ItemStack> slots, Map<String, Dynamic<?>> unknownFields) {
		List<ItemStack> copy = new ArrayList<>(SIZE);
		for (int i = 0; i < SIZE; i++) {
			copy.add(i < slots.size() ? slots.get(i).copy() : ItemStack.EMPTY);
		}
		this.slots = Collections.unmodifiableList(copy);
		this.unknownFields = Map.copyOf(unknownFields);
	}

	public static WeaponLoadout empty() {
		return new WeaponLoadout(List.of());
	}

	public List<ItemStack> slots() {
		return slots;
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
		return new WeaponLoadout(next, unknownFields);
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
		return nextOccupied(current, false);
	}

	public int nextOccupied(int current, boolean reverse) {
		int start = current < 0 ? (reverse ? 0 : -1) : current;
		for (int step = 1; step <= SIZE; step++) {
			int candidate = Math.floorMod(start + (reverse ? -step : step), SIZE);
			if (!slots.get(candidate).isEmpty()) {
				return candidate;
			}
		}
		return -1;
	}

	public Set<String> unknownFieldNames() {
		return unknownFields.keySet();
	}

	private Map<String, Dynamic<?>> unknownFields() {
		return unknownFields;
	}

	private void unknownFields(Map<String, Dynamic<?>> fields) {
		unknownFields = Map.copyOf(fields);
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof WeaponLoadout loadout)) {
			return false;
		}
		return slots.equals(loadout.slots) && unknownFields.equals(loadout.unknownFields);
	}

	@Override
	public int hashCode() {
		return Objects.hash(slots, unknownFields);
	}

	@Override
	public String toString() {
		return "WeaponLoadout[slots=" + slots + ", unknownFields=" + unknownFields.keySet() + "]";
	}
}
