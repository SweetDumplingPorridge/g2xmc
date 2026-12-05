package dev.g2xmc.data;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The economy knobs ({@code economy.json}): which legacy items convert into
 * which point currency, what the ammo press charges, how large a weapon's
 * reserve is and how much a refund loses.
 *
 * <p>Kept as data rather than constants because none of these numbers is
 * decoded from the original game: the original economy tables are not in this
 * repository. Making them data means the owner can retune the economy without a
 * code change, and the {@code source} block in the JSON says plainly which
 * numbers are authored and which one (the 1% refund loss) comes from the plan.
 *
 * <p>Pure JDK: no Minecraft type is touched, so the rules are unit-testable
 * without a game bootstrap. Item ids stay strings here and are resolved through
 * the item registry by {@code player.Economy} at runtime.
 */
public record EconomyRules(
		Map<Currency, CurrencyRule> currencies,
		Press press,
		Reserve reserve,
		Refund refund) {

	/** The three player-bound point currencies (PLAN.md section 8.5). */
	public enum Currency {
		/** ECO_bullet equivalent: the ammunition material. */
		SCRAP("scrap", "废料"),
		/** ECO_money equivalent. */
		CREDITS("credits", "信用点"),
		/** ECO_tech equivalent. */
		TECH("tech", "科研点");

		private final String id;
		private final String display;

		Currency(String id, String display) {
			this.id = id;
			this.display = display;
		}

		/** Profile field / JSON id. */
		public String id() {
			return id;
		}

		/** Player-facing name, with no translation layer yet. */
		public String display() {
			return display;
		}

		public static Currency byId(String id) {
			for (Currency currency : values()) {
				if (currency.id.equals(id)) {
					return currency;
				}
			}
			return null;
		}
	}

	/**
	 * @param legacyItems   item ids that convert into this currency
	 * @param pointsPerItem points granted per item, must be positive
	 */
	public record CurrencyRule(Currency currency, List<String> legacyItems, long pointsPerItem) {
		public CurrencyRule {
			legacyItems = List.copyOf(legacyItems);
		}
	}

	/** @param scrapCost points spent per press, {@code rounds} granted per press */
	public record Press(int scrapCost, int rounds) {
	}

	/**
	 * @param magazines         reserve capacity expressed in magazines of the gun
	 * @param infiniteWeapons   weapon definition ids whose reserve never depletes
	 */
	public record Reserve(int magazines, Set<String> infiniteWeapons) {
		public Reserve {
			infiniteWeapons = Set.copyOf(infiniteWeapons);
		}
	}

	/** @param lossPercent percentage of a refund lost, rounded up */
	public record Refund(double lossPercent) {
	}

	public EconomyRules {
		Map<Currency, CurrencyRule> copy = new LinkedHashMap<>();
		for (CurrencyRule rule : currencies.values()) {
			copy.put(rule.currency(), rule);
		}
		currencies = Collections.unmodifiableMap(copy);
	}

	/** Rule for one currency; never {@code null} — every currency has a row. */
	public CurrencyRule rule(Currency currency) {
		CurrencyRule rule = currencies.get(currency);
		if (rule == null) {
			throw new IllegalStateException("economy.json has no row for currency " + currency.id());
		}
		return rule;
	}

	/** Reserve capacity in rounds for a gun whose magazine holds {@code magazine}. */
	public int reserveCapacity(int magazine) {
		return Math.max(0, magazine) * Math.max(1, reserve.magazines());
	}
}
