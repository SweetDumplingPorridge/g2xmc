package dev.g2xmc.player;

import java.util.AbstractMap;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.equipment.WornGear;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.stats.ChannelBonus;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Resolves the points a player actually has: levelling points plus points granted
 * by currently equipped items.
 *
 * <p>Formal catalogue equipment is owned by {@link WornGear}: its six attributes
 * become stat points here, and its channel map is attached to the returned map
 * so {@link StatMath#channel} can add it without touching each caller. The old
 * component-based path stays only for pre-catalogue fixtures and never counts a
 * catalogue item, so formal gear and the legacy set prototype cannot double up.
 */
public final class EffectiveStats {
	/** Legacy fixture slots. Formal gear is read from the strict twelve slots by WornGear. */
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
		Map<String, Integer> points = StatMath.add(state.stats, wornPoints(player));
		return new Resolved(points, wornChannels(player));
	}

	/** Legacy component points for non-catalogue fixture stacks only. */
	public static Map<String, Integer> equipmentPoints(Player player) {
		Map<String, Integer> out = new LinkedHashMap<>();
		for (EquipmentSlot slot : COUNTED) {
			ItemStack stack = player.getItemBySlot(slot);
			if (stack.isEmpty()) {
				continue;
			}
			if (G2Items.catalogueId(stack.getItem()) > 0) {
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
	 * A cheap fingerprint of the equipped points and WornGear channel map, used
	 * to decide whether the throttled recompute has to run.
	 */
	public static int fingerprint(Player player) {
		Map<String, Integer> points = wornPoints(player);
		int hash = 17;
		for (Map.Entry<String, Integer> entry : new TreeMap<>(points).entrySet()) {
			hash = hash * 31 + entry.getKey().hashCode();
			hash = hash * 31 + entry.getValue();
		}
		Map<StatChannel, Double> channels = wornChannels(player);
		for (StatChannel channel : StatChannel.values()) {
			Double value = channels.get(channel);
			if (value != null && value != 0.0) {
				hash = hash * 31 + channel.ordinal();
				hash = hash * 31 + Double.hashCode(value);
			}
		}
		return hash;
	}

	// Keep penalties signed until they have been added to the character's own points.
	private static Map<String, Integer> wornPoints(Player player) {
		var points = new LinkedHashMap<>(equipmentPoints(player));
		gearAttributes(player).forEach((key, value) -> points.merge(key, value, EffectiveStats::addSaturated));
		return points;
	}

	private static Map<String, Integer> gearAttributes(Player player) {
		Map<String, Double> raw = WornGear.attributes(player);
		if (raw == null || raw.isEmpty()) {
			return Map.of();
		}
		Map<String, Integer> out = new LinkedHashMap<>();
		for (Map.Entry<String, Double> entry : raw.entrySet()) {
			String key = entry.getKey();
			Double value = entry.getValue();
			if (key == null || value == null || !Double.isFinite(value)) {
				throw new IllegalArgumentException(
						"invalid WornGear attribute " + key + "=" + value);
			}
			String id = key.toLowerCase(Locale.ROOT);
			if (!GameplayData.stats().containsKey(id)) {
				throw new IllegalArgumentException("unknown WornGear attribute key '" + key + "'");
			}
			long rounded = Math.round(value);
			int points = rounded > Integer.MAX_VALUE ? Integer.MAX_VALUE
					: rounded < Integer.MIN_VALUE ? Integer.MIN_VALUE : (int) rounded;
			out.merge(id, points, EffectiveStats::addSaturated);
		}
		return out;
	}

	private static Map<StatChannel, Double> wornChannels(Player player) {
		Map<StatChannel, Double> raw = WornGear.stats(player);
		if (raw == null || raw.isEmpty()) {
			return Map.of();
		}
		EnumMap<StatChannel, Double> copy = new EnumMap<>(StatChannel.class);
		for (Map.Entry<StatChannel, Double> entry : raw.entrySet()) {
			StatChannel channel = entry.getKey();
			Double value = entry.getValue();
			if (channel == null || value == null || !Double.isFinite(value)) {
				throw new IllegalArgumentException(
						"invalid WornGear channel " + channel + "=" + value);
			}
			if (value != 0.0) {
				copy.put(channel, value);
			}
		}
		return Collections.unmodifiableMap(copy);
	}

	private static int addSaturated(int left, int right) {
		long sum = (long) left + right;
		if (sum > Integer.MAX_VALUE) {
			return Integer.MAX_VALUE;
		}
		if (sum < Integer.MIN_VALUE) {
			return Integer.MIN_VALUE;
		}
		return (int) sum;
	}

	private static final class Resolved extends AbstractMap<String, Integer> implements ChannelBonus {
		private final Map<String, Integer> points;
		private final Map<StatChannel, Double> bonuses;

		private Resolved(Map<String, Integer> points, Map<StatChannel, Double> bonuses) {
			this.points = points;
			this.bonuses = bonuses;
		}

		@Override
		public Set<Map.Entry<String, Integer>> entrySet() {
			return points.entrySet();
		}

		@Override
		public Integer get(Object key) {
			return points.get(key);
		}

		@Override
		public boolean containsKey(Object key) {
			return points.containsKey(key);
		}

		@Override
		public int size() {
			return points.size();
		}

		@Override
		public double bonus(StatChannel channel) {
			Double value = bonuses.get(channel);
			return value == null ? 0.0 : value;
		}
	}
}
