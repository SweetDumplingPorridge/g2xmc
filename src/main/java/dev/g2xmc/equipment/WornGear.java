package dev.g2xmc.equipment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import dev.g2xmc.G2xmc;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.stats.StatChannel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative read model of equipment actually worn by a player.
 *
 * <p>Only the four mapped vanilla slots and the eight custom {@link GearSlots}
 * slots are read. Inventory, both hands and loose inventory are deliberately ignored.
 * Values are aggregated by net channel: an exact zero is removed from the
 * result, so clearing all equipment returns empty maps.
 *
 * <p>Formal membership is resolved by catalogue id. Legacy fixture items
 * have no such id and are handled separately by EquipmentSetBonuses.
 */
public final class WornGear {
	private static final String EQUIPMENT_SECTION = "equipment";

	private static final EquipmentSlot[] VANILLA_SLOTS = {
			EquipmentSlot.HEAD,
			EquipmentSlot.LEGS,
			EquipmentSlot.CHEST,
			EquipmentSlot.FEET,
	};

	private record WornPiece(int globalId, ItemStack stack) {
	}

	private WornGear() {
	}

	// Non-persistent, player-owned cache. GearSlots is immutable. Vanilla stacks
	// are mutable, so compare saved copies even when the item id stays the same.
	private static final AttachmentType<Snapshot> CACHE = AttachmentRegistry.create(G2xmc.id("worn_cache"));

	public static void init() {
		// Register before registry freeze.
	}

	private record Snapshot(GearSlots custom, ItemStack[] armor, Map<Integer, Double> raw,
			Map<String, Double> attributes, Map<StatChannel, Double> stats) {
		boolean current(Player player, GearSlots slots) {
			if (slots != custom) return false;
			for (int i = 0; i < VANILLA_SLOTS.length; i++) {
				if (!ItemStack.matches(armor[i], player.getItemBySlot(VANILLA_SLOTS[i]))) return false;
			}
			return true;
		}
	}

	private static Snapshot snapshot(Player player) {
		Objects.requireNonNull(player, "player");
		GearSlots custom = GearSlots.get(player);
		Snapshot cached = player.getAttached(CACHE);
		if (cached != null && cached.current(player, custom)) return cached;

		var armor = new ItemStack[VANILLA_SLOTS.length];
		for (int i = 0; i < armor.length; i++) {
			armor[i] = player.getItemBySlot(VANILLA_SLOTS[i]).copy();
		}
		var next = aggregate(custom, armor, wornPieces(player));
		player.setAttached(CACHE, next);
		return next;
	}

	/** Stowed characters have no live vanilla entity slots. Resolve the same catalogue/set rules once on dispatch. */
	public record ReserveBonuses(Map<Integer, Double> raw, Map<String, Double> attributes, Map<StatChannel, Double> stats) {}

	public static ReserveBonuses reserve(GearSlots slots) {
		var pieces = new ArrayList<WornPiece>();
		addCustom(pieces, slots);
		var result = aggregate(slots, new ItemStack[0], pieces);
		return new ReserveBonuses(result.raw, result.attributes, result.stats);
	}

	private static Snapshot aggregate(GearSlots custom, ItemStack[] armor, List<WornPiece> pieces) {
		TreeMap<Integer, Double> raw = new TreeMap<>();
		TreeMap<String, Double> attributes = new TreeMap<>();
		List<Integer> bonusIds = new ArrayList<>();
		for (WornPiece piece : pieces) {
			addChannels(raw, GearFactory.raw(piece.stack()), "GearFactory.raw");
			addAttributes(attributes, GearFactory.attributes(piece.stack()), "GearFactory.attributes");
			bonusIds.add(piece.globalId());
		}
		addChannels(raw, GearBonuses.active(bonusIds), "GearBonuses.active");
		var stats = new EnumMap<StatChannel, Double>(StatChannel.class);
		GearChannels.mapped(raw).forEach((channel, value) -> {
			if (!Double.isFinite(value)) throw new IllegalStateException("Non-finite channel " + channel);
			if (value != 0.0) stats.put(channel, value);
		});
		return new Snapshot(custom, armor, Collections.unmodifiableMap(raw),
				Collections.unmodifiableMap(attributes), Collections.unmodifiableMap(stats));
	}

	public static Map<Integer, Double> raw(Player player) {
		return snapshot(player).raw();
	}

	public static Map<StatChannel, Double> stats(Player player) {
		return snapshot(player).stats();
	}

	public static Map<String, Double> attributes(Player player) {
		return snapshot(player).attributes();
	}

	/** Number of formal defence pieces in the four mapped vanilla armour slots. */
	public static int armorPieceCount(Player player) {
		Objects.requireNonNull(player, "player");
		int count = 0;
		for (EquipmentSlot slot : VANILLA_SLOTS) {
			if (acceptedVanillaId(slot, player.getItemBySlot(slot)) > 0) {
				count++;
			}
		}
		return count;
	}

	private static List<WornPiece> wornPieces(Player player) {
		List<WornPiece> pieces = new ArrayList<>();

		for (EquipmentSlot slot : VANILLA_SLOTS) {
			ItemStack stack = player.getItemBySlot(slot);
			int globalId = acceptedVanillaId(slot, stack);
			if (globalId > 0) {
				pieces.add(new WornPiece(globalId, stack));
			}
		}

		addCustom(pieces, GearSlots.get(player));
		return pieces;
	}

	private static void addCustom(List<WornPiece> pieces, GearSlots custom) {
		for (int slot = 0; slot < GearSlots.SIZE; slot++) {
			ItemStack stack = custom.stack(slot);
			if (!GearSlots.accepts(slot, stack)) {
				continue;
			}
			int globalId = G2Items.catalogueId(stack.getItem());
			if (globalId > 0) {
				pieces.add(new WornPiece(globalId, stack));
			}
		}

	}

	private static int acceptedVanillaId(EquipmentSlot slot, ItemStack stack) {
		if (stack == null || stack.isEmpty() || stack.getCount() != 1) {
			return -1;
		}
		int globalId = G2Items.catalogueId(stack.getItem());
		if (globalId <= 0) {
			return -1;
		}
		ItemDefinitions.Entry definition = GameplayData.items().get(globalId);
		if (definition == null
				|| !EQUIPMENT_SECTION.equals(definition.section())
				|| GearSlots.vanilla(definition) != slot) {
			return -1;
		}
		return globalId;
	}

	private static void addChannels(Map<Integer, Double> out, Map<Integer, Double> addition,
			String source) {
		if (addition == null) {
			throw new IllegalStateException(source + " returned null");
		}
		for (Map.Entry<Integer, Double> entry : addition.entrySet()) {
			Integer channel = entry.getKey();
			if (channel == null || channel < GearChannels.MIN_RAW_CHANNEL
					|| channel > GearChannels.MAX_RAW_CHANNEL) {
				throw new IllegalStateException(
						source + " returned raw channel outside 1..55: " + channel);
			}
			Double value = entry.getValue();
			if (value == null || !Double.isFinite(value)) {
				throw new IllegalStateException(
						source + " returned non-finite value for channel " + channel + ": " + value);
			}

			double sum = out.getOrDefault(channel, 0.0) + value;
			if (!Double.isFinite(sum)) {
				throw new IllegalStateException(
						"raw channel " + channel + " overflowed while adding " + source);
			}
			if (sum == 0.0) {
				out.remove(channel);
			} else {
				out.put(channel, sum);
			}
		}
	}

	private static void addAttributes(Map<String, Double> out, Map<String, Double> addition,
			String source) {
		if (addition == null) {
			throw new IllegalStateException(source + " returned null");
		}
		for (Map.Entry<String, Double> entry : addition.entrySet()) {
			String attribute = entry.getKey();
			if (attribute == null || attribute.isBlank()) {
				throw new IllegalStateException(source + " returned a blank attribute key");
			}
			Double value = entry.getValue();
			if (value == null || !Double.isFinite(value)) {
				throw new IllegalStateException(
						source + " returned non-finite value for " + attribute + ": " + value);
			}

			double sum = out.getOrDefault(attribute, 0.0) + value;
			if (!Double.isFinite(sum)) {
				throw new IllegalStateException(
						"attribute " + attribute + " overflowed while adding " + source);
			}
			if (sum == 0.0) {
				out.remove(attribute);
			} else {
				out.put(attribute, sum);
			}
		}
	}
}
