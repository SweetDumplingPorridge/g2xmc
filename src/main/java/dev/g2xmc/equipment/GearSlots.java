package dev.g2xmc.equipment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative persistent storage for the eight custom equipment slots.
 *
 * <p>Slots 0..7 are gloves, belt, paint, back, charm, special, knife and generator. Vanilla
 * equipment slots are intentionally not accepted here; the controller wires
 * the vanilla slots separately. This class is storage only: it never grants,
 * moves, drops or deletes inventory items and never creates an acquisition
 * entry point. Callers own taking the source stack and returning the previous
 * stack. Every read and write uses defensive copies, and the attachment is
 * persistent with {@code copyOnDeath}, so death cannot duplicate or lose the
 * stored stacks.
 */
public record GearSlots(List<ItemStack> slots) {
	public static final int SIZE = 8;
	public static final int GLOVES = 0;
	public static final int BELT = 1;
	public static final int PAINT = 2;
	public static final int BACK = 3;
	public static final int CHARM = 4;
	public static final int SPECIAL = 5;
	public static final int KNIFE = 6;
	public static final int GENERATOR = 7;

	private static final String EQUIPMENT_SECTION = "equipment";

	private static final Codec<List<ItemStack>> SLOTS_CODEC = ItemStack.OPTIONAL_CODEC.listOf()
			.comapFlatMap(GearSlots::validateSlots, list -> list);

	public static final Codec<GearSlots> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			SLOTS_CODEC.optionalFieldOf("slots", List.of()).forGetter(GearSlots::slots))
			.apply(instance, GearSlots::new));

	public static final AttachmentType<GearSlots> ATTACHMENT = AttachmentRegistry
			.<GearSlots>builder()
			.persistent(CODEC)
			.copyOnDeath()
			.initializer(GearSlots::empty)
			.buildAndRegister(G2xmc.id("gear_slots"));

	public GearSlots {
		validateSlots(Objects.requireNonNull(slots, "slots")).getOrThrow();
		List<ItemStack> copy = new ArrayList<>(SIZE);
		for (int slot = 0; slot < SIZE; slot++) {
			ItemStack stack = slot < slots.size() ? slots.get(slot) : ItemStack.EMPTY;
			copy.add(stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
		}
		slots = Collections.unmodifiableList(copy);
	}

	private static DataResult<List<ItemStack>> validateSlots(List<ItemStack> parsed) {
		if (parsed == null) {
			return DataResult.error(() -> "gear slots must not be null");
		}
		if (parsed.size() > SIZE) {
			return DataResult.error(() -> "gear slots has too many entries: " + parsed.size());
		}
		for (int slot = 0; slot < parsed.size(); slot++) {
			int index = slot;
			ItemStack stack = parsed.get(slot);
			if (stack == null) {
				return DataResult.error(() -> "gear slot " + index + " must not be null");
			}
			if (!stack.isEmpty() && !accepts(slot, stack)) {
				return DataResult.error(() -> "gear slot " + index + " rejects " + stack);
			}
		}
		return DataResult.success(parsed);
	}

	/** Returns defensive copies, so record callers cannot mutate the stored stacks. */
	@Override
	public List<ItemStack> slots() {
		List<ItemStack> copy = new ArrayList<>(SIZE);
		for (ItemStack stack : slots) {
			copy.add(stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
		}
		return Collections.unmodifiableList(copy);
	}

	public static GearSlots empty() {
		return new GearSlots(List.of());
	}

	public static void init() {
		// Class initialisation registers ATTACHMENT.
	}

	public static boolean hasBackpack(ServerPlayer player) {
		return accepts(BACK, get(player).slots.get(BACK));
	}

	public static GearSlots get(Player player) {
		Objects.requireNonNull(player, "player");
		return player.getAttachedOrCreate(ATTACHMENT, GearSlots::empty);
	}

	/**
	 * Replaces one stored slot with a defensive copy; an empty stack clears the
	 * slot. Invalid slots, items, kinds or stack counts are refused without
	 * changing anything. Inventory movement remains the caller's responsibility.
	 */
	public static boolean replace(ServerPlayer player, int slot, ItemStack stack) {
		if (player == null || slot < 0 || slot >= SIZE || stack == null) {
			return false;
		}
		if (!stack.isEmpty() && !accepts(slot, stack)) {
			return false;
		}
		GearSlots current = get(player);
		List<ItemStack> next = new ArrayList<>(current.slots);
		next.set(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
		player.setAttached(ATTACHMENT, new GearSlots(next));
		return true;
	}

	/** Returns a copy of the stack in {@code slot}, or an empty stack out of range. */
	public ItemStack stack(int slot) {
		if (slot < 0 || slot >= SIZE) {
			return ItemStack.EMPTY;
		}
		ItemStack stored = slots.get(slot);
		return stored.isEmpty() ? ItemStack.EMPTY : stored.copy();
	}

	/** The kit uses the same four physical positions as the formal equivalents.
	 * Read only matching items so hand-held components cannot grant a bonus.
	 */
	public static List<ItemStack> wornKit(Player player) {
		return List.of(
				kitPiece(player.getItemBySlot(EquipmentSlot.CHEST), G2Items.FIELD_JACKET),
				kitPiece(player.getItemBySlot(EquipmentSlot.LEGS), G2Items.FIELD_PANTS),
				kitPiece(player.getItemBySlot(EquipmentSlot.FEET), G2Items.FIELD_BOOTS),
				kitPiece(get(player).stack(CHARM), G2Items.LUCKY_CHARM));
	}

	private static ItemStack kitPiece(ItemStack stack, net.minecraft.world.item.Item expected) {
		return stack.getCount() == 1 && stack.is(expected) ? stack : ItemStack.EMPTY;
	}

	public static boolean accepts(int slot, ItemStack stack) {
		if (slot < 0 || slot >= SIZE || stack == null || stack.isEmpty() || stack.getCount() != 1) {
			return false;
		}
		if (stack.is(G2Items.LUCKY_CHARM)) {
			return slot == CHARM;
		}
		int globalId = G2Items.catalogueId(stack.getItem());
		if (globalId <= 0) {
			return false;
		}
		ItemDefinitions.Entry definition = GameplayData.items().get(globalId);
		if (definition == null || !EQUIPMENT_SECTION.equals(definition.section())) {
			return false;
		}
		return custom(definition) == slot;
	}

	// Place each kind in a distinct slot so even four-piece sets containing
	// all three original special classes can be worn simultaneously.
	public static int custom(ItemDefinitions.Entry def) {
		return switch (def.kindEnum()) {
			case "NewEnumerator0" -> GLOVES;
			case "NewEnumerator3" -> BELT;
			case "NewEnumerator11" -> PAINT;
			case "NewEnumerator10" -> BACK;
			case "NewEnumerator13" -> CHARM;
			case "NewEnumerator4" -> SPECIAL;
			case "NewEnumerator5" -> KNIFE;
			case "NewEnumerator8" -> GENERATOR;
			default -> -1;
		};
	}

	// The original Jacket class shares a single physical slot with helmets.
	// Use the player's real armour inventory to preserve enchantments and flight.
	public static EquipmentSlot vanilla(ItemDefinitions.Entry def) {
		return switch (def.kindEnum()) {
			case "NewEnumerator6" -> EquipmentSlot.HEAD;
			case "NewEnumerator7" -> EquipmentSlot.FEET;
			case "NewEnumerator9" -> EquipmentSlot.CHEST;
			case "NewEnumerator12" -> EquipmentSlot.LEGS;
			default -> null;
		};
	}
}
