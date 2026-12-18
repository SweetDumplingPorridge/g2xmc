package dev.g2xmc.player;

import java.util.LinkedHashMap;
import java.util.Map;

import dev.g2xmc.registry.G2Components;
import dev.g2xmc.stats.StatMath;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Resolves the points a player actually has: levelling points plus points granted
 * by currently equipped items.
 *
 * <p>Only equipped slots are counted, so carrying a piece in the backpack grants
 * nothing. That is the point of the "equipment gives stat points" rule — it has
 * to require wearing the item.
 */
public final class EffectiveStats {
	/** Slots that count. Main hand is included so a future held trinket works. */
	private static final EquipmentSlot[] COUNTED = {
			EquipmentSlot.MAINHAND,
			EquipmentSlot.OFFHAND,
			EquipmentSlot.HEAD,
			EquipmentSlot.CHEST,
			EquipmentSlot.LEGS,
			EquipmentSlot.FEET,
	};

	private EffectiveStats() {
	}

	/** Levelling points plus everything the player is currently wearing. */
	public static Map<String, Integer> of(Player player, CharacterState state) {
		return StatMath.add(state.stats, equipmentPoints(player));
	}

	/** Sums the component across the counted slots, clamped per stat. */
	public static Map<String, Integer> equipmentPoints(Player player) {
		Map<String, Integer> out = new LinkedHashMap<>();
		for (EquipmentSlot slot : COUNTED) {
			ItemStack stack = player.getItemBySlot(slot);
			if (stack.isEmpty()) {
				continue;
			}
			Map<String, Integer> points = stack.get(G2Components.STAT_POINTS);
			if (points != null) {
				for (Map.Entry<String, Integer> entry : points.entrySet()) {
					out.merge(entry.getKey(), entry.getValue(), Integer::sum);
				}
			}
			var affix = stack.get(G2Components.AFFIX);
			if (affix != null) {
				out.merge("vit", affix.vitality(), Integer::sum);
			}
		}
		out.replaceAll((key, value) -> StatMath.clampStat(value));
		return Map.copyOf(out);
	}

	/**
	 * A cheap fingerprint of the equipped stat points, used to decide whether the
	 * throttled recompute has to run. Sorted so equivalent maps hash equally.
	 */
	public static int fingerprint(Player player) {
		Map<String, Integer> points = equipmentPoints(player);
		int hash = 17;
		for (Map.Entry<String, Integer> entry : new java.util.TreeMap<>(points).entrySet()) {
			hash = hash * 31 + entry.getKey().hashCode();
			hash = hash * 31 + entry.getValue();
		}
		return hash;
	}
}
