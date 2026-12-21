package dev.g2xmc.data;

import java.util.Objects;

/**
 * Shop price rules derived from decoded original tables.
 *
 * <p>Equipment price = rarity money base (table_price_info) times the item's
 * money_rate. Non-equipment price = the table's own price. Rounding to integer
 * credits is an owner-authorized MC configuration because the decoded tables do
 * not define integer shop rounding.
 */
public final class ShopPricing {
	private ShopPricing() {
	}

	/** Raw positive base price, or 0 when the item is not sellable. */
	public static double basePrice(ItemDefinitions.Entry entry) {
		Objects.requireNonNull(entry, "entry");
		double money = entry.money();
		if (!Double.isFinite(money) || money <= 0.0) {
			return 0.0;
		}
		if (!"equipment".equals(entry.section())) {
			return money;
		}
		FormalPriceBases.Tier tier = FormalPriceBases.current().tier(entry.rarityEnum());
		if (tier == null) {
			throw new IllegalStateException(
					"no formal price base for rarity " + entry.rarityEnum());
		}
		return tier.moneyBase() * money;
	}

	/** Buy price: base times multiplier, rounded up, minimum 1. */
	public static long buyPrice(ItemDefinitions.Entry entry, double multiplier) {
		if (!Double.isFinite(multiplier) || multiplier <= 0.0) {
			throw new IllegalArgumentException("buy multiplier must be finite and > 0");
		}
		double base = basePrice(entry);
		if (base <= 0.0) {
			return 0L;
		}
		double raw = base * multiplier;
		if (!Double.isFinite(raw) || raw >= Long.MAX_VALUE) {
			return Long.MAX_VALUE;
		}
		return Math.max(1L, (long) Math.ceil(raw));
	}

	/** Sell price: base times multiplier, rounded half-up, minimum minSell. */
	public static long sellPrice(ItemDefinitions.Entry entry, double multiplier,
			long minSell) {
		if (!Double.isFinite(multiplier) || multiplier < 0.0) {
			throw new IllegalArgumentException("sell multiplier must be finite and >= 0");
		}
		if (minSell < 1L) {
			throw new IllegalArgumentException("minSell must be >= 1");
		}
		double base = basePrice(entry);
		if (base <= 0.0) {
			return 0L;
		}
		double raw = base * multiplier;
		if (!Double.isFinite(raw) || raw >= Long.MAX_VALUE) {
			return Long.MAX_VALUE;
		}
		return Math.max(minSell, (long) Math.floor(raw + 0.5));
	}
}
