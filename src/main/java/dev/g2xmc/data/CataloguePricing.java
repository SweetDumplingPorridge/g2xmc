package dev.g2xmc.data;

import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * Turns a price window into one concrete value.
 *
 * <h2>Why this exists after the workbook import</h2>
 * The extraction workbook supplies a real per-item range, so the catalogue's
 * stored {@code price.sell} / {@code price.dismantle} are simply those
 * midpoints — no randomness is needed to produce the table itself.
 *
 * <p>The owner still asked for "生成时在区间内按照正态分布赋值", which is what a
 * <em>roll</em> does: when a vendor offers to buy, or a dismantle bench pays out,
 * the amount is drawn from the item's own window rather than always paying the
 * midpoint. Keeping the draw here (pure JDK, deterministic given a seed) means
 * the payout rule is unit-testable without a running game.
 */
public final class CataloguePricing {
	/**
	 * Standard deviation as a fraction of the half-window.
	 *
	 * <p>0.5 of the half-width puts the clamp at ±2σ, so about 95% of draws land
	 * inside the window unclamped and the remaining 5% pile up symmetrically at
	 * the edges. That keeps the window meaningful without making the generator
	 * depend on rejection sampling.
	 */
	public static final double SIGMA_FRACTION = 0.5;

	private CataloguePricing() {
	}

	/**
	 * The window a price is drawn from, built around a tier value.
	 *
	 * <p>Only used when an item has no decoded window of its own; the workbook
	 * covers all 666 current items, so this is a fallback for future rows.
	 *
	 * @param spreadPercent how far the window reaches either side of the tier
	 *                      value, as a percentage
	 */
	public static CatalogueItem.Range window(double tierValue, double spreadPercent) {
		double spread = Math.max(0.0, tierValue * spreadPercent / 100.0);
		return new CatalogueItem.Range(Math.max(0.0, tierValue - spread), tierValue + spread);
	}

	/**
	 * Draws one value inside {@code window}, centred on its midpoint.
	 *
	 * @param random source of the gaussian draw; seeded by the caller so a payout
	 *               can be reproduced
	 */
	public static double draw(CatalogueItem.Range window, RandomGenerator random) {
		if (window.width() <= 1e-9) {
			return window.low();
		}
		double mean = window.midpoint();
		double sigma = Math.max(1e-9, window.width() / 4.0 * SIGMA_FRACTION * 2.0);
		double sampled = mean + random.nextGaussian() * sigma;
		return Math.max(window.low(), Math.min(window.high(), sampled));
	}

	/** Whole-point form of {@link #draw}, for currencies that have no fractions. */
	public static long drawWhole(CatalogueItem.Range window, RandomGenerator random) {
		return Math.round(draw(window, random));
	}

	/**
	 * Normalises a per-tier table into {@code quality -> value}, 1-based.
	 *
	 * <p>The original's enum is sparse ({@code NE0, NE3, NE4, NE5, NE6, NE7}) but
	 * its display names are {@code LV_1..LV_6}, so the mapping is by the display
	 * name's ordinal, not by the raw enum value.
	 */
	public static Map<Integer, Integer> byQuality(Map<String, Integer> byDisplayName) {
		Map<Integer, Integer> out = new java.util.LinkedHashMap<>();
		for (Map.Entry<String, Integer> entry : byDisplayName.entrySet()) {
			int quality = Integer.parseInt(entry.getKey());
			out.put(quality, entry.getValue());
		}
		return Map.copyOf(out);
	}
}
