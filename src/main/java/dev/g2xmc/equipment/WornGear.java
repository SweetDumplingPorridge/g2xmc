package dev.g2xmc.equipment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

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

	/**
	 * Net raw equipment channels 1..55, including item raw channels, fixed
	 * channels supplied by {@link GearFactory#raw}, and each active formal set tier.
	 */
	public static Map<Integer, Double> raw(Player player) {
		Objects.requireNonNull(player, "player");

		TreeMap<Integer, Double> out = new TreeMap<>();
		List<Integer> bonusIds = new ArrayList<>();

		for (WornPiece piece : wornPieces(player)) {
			addChannels(out, GearFactory.raw(piece.stack()), "GearFactory.raw");
			bonusIds.add(piece.globalId());
		}

		addChannels(out, GearBonuses.active(bonusIds), "GearBonuses.active");
		return Collections.unmodifiableMap(out);
	}

	/**
	 * Existing {@link StatChannel} values derived from the net raw channels.
	 * Unmapped raw channels remain available through {@link #raw(Player)}.
	 */
	public static Map<StatChannel, Double> stats(Player player) {
		EnumMap<StatChannel, Double> out = new EnumMap<>(StatChannel.class);
		for (Map.Entry<StatChannel, Double> entry : GearChannels.mapped(raw(player)).entrySet()) {
			Double value = entry.getValue();
			if (value == null || !Double.isFinite(value)) {
				throw new IllegalStateException(
						"mapped channel " + entry.getKey() + " is not finite: " + value);
			}
			if (value != 0.0) {
				out.put(entry.getKey(), value);
			}
		}
		return Collections.unmodifiableMap(out);
	}

	/** Net attributes from worn items; keys follow GearFactory's STR/VIT/AGI/INT/POW/DEX contract. */
	public static Map<String, Double> attributes(Player player) {
		TreeMap<String, Double> out = new TreeMap<>();

		for (WornPiece piece : wornPieces(player)) {
			addAttributes(out, GearFactory.attributes(piece.stack()), "GearFactory.attributes");
		}

		return Collections.unmodifiableMap(out);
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

		GearSlots custom = GearSlots.get(player);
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

		return pieces;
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
