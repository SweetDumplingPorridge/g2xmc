package dev.g2xmc.data;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The economy knobs ({@code economy.json}): which legacy items convert into
 * which point currency, what the ammo press charges and pays, how large a
 * weapon's reserve is, how much an unload loses and what a necromorph drops.
 *
 * <p>Kept as data rather than constants because the numbers come from three
 * different places: the owner's rulings (18-magazine reserve, 1% floored unload
 * loss with a minimum of one), decoded game data (the enemy loot row and the
 * tech-per-kill talent) and authored fallbacks (legacy conversion rates, press
 * price). The {@code source} block in the JSON says which is which, so a data
 * edit cannot quietly turn an authored value into a claimed decoded one.
 *
 * <p>Pure JDK: no Minecraft type is touched, so the rules are unit-testable
 * without a game bootstrap. Item ids stay strings here and are resolved through
 * the item registry by {@code player.Economy} at runtime.
 */
public record EconomyRules(
		Map<Currency, CurrencyRule> currencies,
		Press press,
		Recycle recycle,
		Reserve reserve,
		Unload unload,
		Loot loot) {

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

	/**
	 * @param scrapCost points spent per press, {@code rounds} granted per press
	 */
	public record Press(int scrapCost, int rounds) {
		public Press {
			if (scrapCost <= 0 || rounds <= 0) {
				throw new IllegalArgumentException("press must charge and pay a positive amount");
			}
		}

		/**
		 * Material a batch of {@code count} rounds is worth, before any loss.
		 *
		 * <p>This is the inverse of what the press charges, and it lives here so
		 * both directions read the same ratio. A press of 3 material for 6 rounds
		 * means one round is worth half a material; paying a round back at par
		 * (the old behaviour) let a player press and unload in a loop for a net
		 * gain of {@code rounds - scrapCost} material per cycle.
		 *
		 * <p>Rounds that do not add up to a whole material are returned as a
		 * fraction, which callers floor: {@code 1} round at 3:6 is worth 0.5, so a
		 * single leftover round pays nothing rather than being rounded up into free
		 * material.
		 */
		public double materialPerRound() {
			return (double) scrapCost / rounds;
		}

		/** Material value of {@code count} rounds at this press ratio, unrounded. */
		public double materialFor(int count) {
			return Math.max(0, count) * materialPerRound();
		}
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

	/** @param scrapPerItem material points granted per recycled item */
	public record Recycle(String item, long scrapPerItem) {
	}

	/**
	 * @param lossPercent percentage of an unload lost
	 * @param minimumLoss material always lost by a non-empty unload (at least 1)
	 */
	public record Unload(double lossPercent, int minimumLoss) {
	}

	/**
	 * Necromorph loot, one row per tier.
	 *
	 * <p>Decoded from {@code table_enemy_loot_row} (104 rows). The names carry no
	 * tier marker and {@code monster_type_26} is empty on every row, so the tiers
	 * come from the numbers: ordinary enemies roll a fractional chance for 1-3
	 * items, elites roll 0.75, and boss-grade rows drop 1.0 for 4 or more.
	 *
	 * @param salvage shared catalogue ids of recyclable junk, in stable table order
	 * @param small ordinary necromorphs
	 * @param elite the {@code g2_elite} tag
	 * @param boss  the {@code g2_boss} tag
	 */
	public record Loot(List<Integer> salvage, LootTier small, LootTier elite, LootTier boss) {
		public Loot {
			salvage = List.copyOf(salvage);
			if (salvage.isEmpty()) throw new IllegalArgumentException("empty salvage pool");
		}

		/** The row applied to a given tier; never {@code null}. */
		public LootTier forTier(Tier tier) {
			return switch (tier) {
				case SMALL -> small;
				case ELITE -> elite;
				case BOSS -> boss;
			};
		}
	}

	/** Which loot row a kill uses. */
	public enum Tier {
		SMALL,
		ELITE,
		BOSS
	}

	/**
	 * @param chance   drop chance in 0..1
	 * @param countMin minimum items per drop
	 * @param countMax maximum items per drop
	 */
	public record LootTier(double chance, int countMin, int countMax) {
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
