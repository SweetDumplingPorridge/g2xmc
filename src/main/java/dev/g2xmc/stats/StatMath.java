package dev.g2xmc.stats;

import java.util.LinkedHashMap;
import java.util.Map;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.StatDefinition;

/**
 * Turns stat points into concrete channel values.
 *
 * <p>All inputs are summed per the design rule "add all modifiers, then clamp"
 * (never multiplied together). Percentages are fractions: {@code 0.0035461}
 * means +0.35461% per point, i.e. +100% at the 282-point cap.
 *
 * <p>Minecraft-free so the whole balance model is unit-testable.
 */
public final class StatMath {
	private StatMath() {
	}

	public static int clampStat(int points) {
		return Math.max(0, Math.min(GameplayData.statCaps().perStat(), points));
	}

	/** Sums every stat's contribution to one channel, plus any attached channel bonus. */
	public static double channel(Map<String, Integer> effectiveStats, StatChannel channel) {
		double total = 0.0;
		for (StatDefinition def : GameplayData.stats().values()) {
			double perPoint = def.perPoint(channel);
			if (perPoint == 0.0) {
				continue;
			}
			int points = clampStat(effectiveStats.getOrDefault(def.id(), 0));
			total += perPoint * points;
		}
		if (effectiveStats instanceof ChannelBonus bonusSource) {
			double bonus = bonusSource.bonus(channel);
			if (!Double.isFinite(bonus)) {
				throw new IllegalStateException("non-finite channel bonus for " + channel);
			}
			total += bonus;
		}
		return total;
	}

	/** Merges two point maps, clamping each entry. */
	public static Map<String, Integer> add(Map<String, Integer> base, Map<String, Integer> extra) {
		Map<String, Integer> out = new LinkedHashMap<>(base);
		for (Map.Entry<String, Integer> entry : extra.entrySet()) {
			out.merge(entry.getKey(), entry.getValue(), Integer::sum);
		}
		out.replaceAll((key, value) -> clampStat(value));
		return Map.copyOf(out);
	}

	/** Clamps flat armour to the attribute limit. */
	public static double clampArmor(double armor) {
		return Math.max(0.0, Math.min(GameplayData.statCaps().armor(), armor));
	}

	/** Applies a relative bonus: {@code base * (1 + bonus)}, never negative. */
	public static double scale(double base, double bonus) {
		return Math.max(0.0, base * (1.0 + bonus));
	}

	/** Applies a relative bonus to a count, never below 1. */
	public static int scaleCount(int base, double bonus) {
		return Math.max(1, (int) Math.round(base * (1.0 + bonus)));
	}

	/** Clamps a probability channel (dodge/crit) to [0, 1]. */
	public static double clampChance(double chance) {
		return Math.max(0.0, Math.min(1.0, chance));
	}
}
