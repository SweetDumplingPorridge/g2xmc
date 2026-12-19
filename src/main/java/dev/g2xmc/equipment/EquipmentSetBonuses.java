package dev.g2xmc.equipment;

import java.util.Map;

import dev.g2xmc.stats.StatChannel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Active equipment set bonuses (D118 first slice).
 *
 * <p>Mapping: the four existing equipment anchors ({@code field_jacket},
 * {@code field_pants}, {@code field_boots}, {@code lucky_charm}) belong to set
 * 1 「幻想超限书屋」. This mapping is ours because the original data has no
 * item-to-set ownership; the decoded gain tables for set 1 are used as-is:
 * LV1 (2 pieces) crit rate +6%, LV2 (3 pieces) cumulative crit rate +6% and
 * movement speed +7.5%, LV3 (4 pieces) cumulative crit +6%, movement speed
 * +7.5% and dodge chance +10%. The highest unlocked tier's whole map is used
 * once; tiers are cumulative snapshots and are never summed together.
 */
public final class EquipmentSetBonuses {
	private static final EquipmentSlot[] COUNTED = {
			EquipmentSlot.MAINHAND,
			EquipmentSlot.OFFHAND,
			EquipmentSlot.HEAD,
			EquipmentSlot.CHEST,
			EquipmentSlot.LEGS,
			EquipmentSlot.FEET,
	};

	private static final Map<StatChannel, Double> TIER_2 = Map.of(
			StatChannel.GUN_CRIT_CHANCE_PERCENT, 0.06,
			StatChannel.MELEE_CRIT_CHANCE_PERCENT, 0.06);
	private static final Map<StatChannel, Double> TIER_3 = Map.of(
			StatChannel.GUN_CRIT_CHANCE_PERCENT, 0.06,
			StatChannel.MELEE_CRIT_CHANCE_PERCENT, 0.06,
			StatChannel.MOVEMENT_SPEED_PERCENT, 0.075);
	private static final Map<StatChannel, Double> TIER_4 = Map.of(
			StatChannel.GUN_CRIT_CHANCE_PERCENT, 0.06,
			StatChannel.MELEE_CRIT_CHANCE_PERCENT, 0.06,
			StatChannel.MOVEMENT_SPEED_PERCENT, 0.075,
			StatChannel.DODGE_CHANCE_PERCENT, 0.10);

	private EquipmentSetBonuses() {
	}

	/** Number of equipped field-set pieces, counted by distinct equipped slots. */
	public static int fieldPieceCount(Player player) {
		int count = 0;
		for (EquipmentSlot slot : COUNTED) {
			ItemStack stack = player.getItemBySlot(slot);
			if (stack.isEmpty()) {
				continue;
			}
			EquipmentSet set = stack.get(dev.g2xmc.registry.G2Components.EQUIPMENT_SET);
			if (set != null && set.id() == EquipmentSet.FIELD_ID) {
				count++;
			}
		}
		return count;
	}

	/** The cumulative channel map of the highest unlocked tier, or empty. */
	public static Map<StatChannel, Double> active(Player player) {
		int count = fieldPieceCount(player);
		if (count >= 4) {
			return TIER_4;
		}
		if (count >= 3) {
			return TIER_3;
		}
		if (count >= 2) {
			return TIER_2;
		}
		return Map.of();
	}

	public static double critChance(Player player, boolean melee) {
		return active(player).getOrDefault(melee
				? StatChannel.MELEE_CRIT_CHANCE_PERCENT
				: StatChannel.GUN_CRIT_CHANCE_PERCENT, 0.0);
	}

	public static double movementSpeed(Player player) {
		return active(player).getOrDefault(StatChannel.MOVEMENT_SPEED_PERCENT, 0.0);
	}

	public static double dodgeChance(Player player) {
		return active(player).getOrDefault(StatChannel.DODGE_CHANCE_PERCENT, 0.0);
	}

	/** Stable fingerprint of the active set map, used by the throttled recompute. */
	public static int fingerprint(Player player) {
		Map<StatChannel, Double> bonuses = active(player);
		int hash = 23;
		for (StatChannel channel : StatChannel.values()) {
			Double value = bonuses.get(channel);
			if (value != null) {
				hash = hash * 31 + channel.ordinal();
				hash = hash * 31 + Double.hashCode(value);
			}
		}
		return hash;
	}
}
