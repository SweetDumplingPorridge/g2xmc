package dev.g2xmc.player;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The player-bound point economy (PLAN.md section 8.5).
 *
 * <p>Scrap, credits and tech used to be item stacks; they are now counters on
 * {@link PlayerProfile}, which buys three properties the item form could not:
 *
 * <ul>
 *   <li><b>Kept on death</b> — the profile attachment is {@code copyOnDeath}, so
 *       the counters survive a death the inventory does not;</li>
 *   <li><b>Never lost to a full inventory</b> — points need no slot, which is the
 *       "满背包迁移不丢账" acceptance item;</li>
 *   <li><b>No dupe surface</b> — a stack converted into points is deleted in the
 *       same step and the conversion is idempotent (a second pass finds nothing).</li>
 * </ul>
 *
 * <p>{@link #migrate} is the one-time conversion of legacy item stacks. It is
 * also the only place the retired item forms can still be consumed, so a save
 * written before the economy existed is not silently wiped: the items become
 * points at the rates in {@code economy.json}.
 *
 * <p>All of this is server-side (it mutates the profile and the inventory).
 */
public final class Economy {
	/** Item id -> the currency it converts into. Built once from {@code economy.json}. */
	private static Map<Item, EconomyRules.CurrencyRule> legacyIndex;

	private Economy() {
	}

	/**
	 * Builds the legacy-item index and fails loudly on an unresolvable id.
	 *
	 * <p>Called from the mod initialiser <em>after</em> item registration: the ids
	 * live in {@code economy.json}, so a typo there would otherwise silently make a
	 * currency unconvertible and every old stack would just sit in the inventory
	 * forever.
	 */
	public static void init() {
		legacyIndex();
	}

	public static long get(PlayerProfile profile, EconomyRules.Currency currency) {
		return switch (currency) {
			case SCRAP -> profile.scrap;
			case CREDITS -> profile.credits;
			case TECH -> profile.tech;
		};
	}

	/**
	 * Adds points, saturating instead of overflowing.
	 *
	 * @return the new balance
	 */
	public static long add(PlayerProfile profile, EconomyRules.Currency currency, long amount) {
		if (amount <= 0) {
			return get(profile, currency);
		}
		long next = saturatedAdd(get(profile, currency), amount);
		switch (currency) {
			case SCRAP -> profile.scrap = next;
			case CREDITS -> profile.credits = next;
			case TECH -> profile.tech = next;
		}
		return next;
	}

	/**
	 * Spends points.
	 *
	 * @return {@code false} (and no change) when the balance cannot cover it
	 */
	public static boolean spend(PlayerProfile profile, EconomyRules.Currency currency, long amount) {
		long balance = get(profile, currency);
		if (amount < 0 || balance < amount) {
			return false;
		}
		switch (currency) {
			case SCRAP -> profile.scrap = balance - amount;
			case CREDITS -> profile.credits = balance - amount;
			case TECH -> profile.tech = balance - amount;
		}
		return true;
	}

	/**
	 * Converts every legacy currency item in the player's inventory into points.
	 *
	 * <p>Idempotent by construction: the stacks are emptied, so running it again
	 * (next login, or right after a pickup) finds nothing and grants nothing. The
	 * inventory never needs a free slot — that is the point of the migration.
	 *
	 * @return what was converted, for the caller's message and for tests
	 */
	public static Migration migrate(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		Map<EconomyRules.Currency, Long> granted = new EnumMap<>(EconomyRules.Currency.class);
		Map<String, Integer> items = new LinkedHashMap<>();
		int stacks = 0;
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			EconomyRules.CurrencyRule rule = ruleFor(stack.getItem());
			if (rule == null) {
				continue;
			}
			int count = stack.getCount();
			if (count <= 0) {
				continue;
			}
			long points = saturatedMultiply(count, rule.pointsPerItem());
			granted.merge(rule.currency(), points, Economy::saturatedAdd);
			items.merge(stack.getItem().toString(), count, Integer::sum);
			stack.setCount(0);
			stacks++;
		}
		for (Map.Entry<EconomyRules.Currency, Long> entry : granted.entrySet()) {
			add(profile, entry.getKey(), entry.getValue());
		}
		return new Migration(stacks, Map.copyOf(granted), Map.copyOf(items));
	}

	/** Points granted by a migration, keyed by currency. */
	public record Migration(int stacks, Map<EconomyRules.Currency, Long> granted,
			Map<String, Integer> items) {
		public boolean empty() {
			return stacks == 0;
		}

		public long of(EconomyRules.Currency currency) {
			return granted.getOrDefault(currency, 0L);
		}

		/** Human-readable summary such as {@code 废料 +6 信用点 +25}. */
		public String describe() {
			StringBuilder out = new StringBuilder();
			for (EconomyRules.Currency currency : EconomyRules.Currency.values()) {
				long amount = of(currency);
				if (amount > 0) {
					if (!out.isEmpty()) {
						out.append(' ');
					}
					out.append(currency.display()).append(" +").append(amount);
				}
			}
			return out.toString();
		}
	}

	/** The rule for an item, or {@code null} when it is not a legacy currency item. */
	public static EconomyRules.CurrencyRule ruleFor(Item item) {
		if (item == null) {
			return null;
		}
		return legacyIndex().get(item);
	}

	/**
	 * Builds the item -> rule index once.
	 *
	 * <p>Deliberately lazy and read-only: item registration happens during mod
	 * init, but this class may be touched from a command handler, a join event or a
	 * unit-adjacent test, so it must not assume it runs after {@code G2Items.init()}.
	 */
	private static Map<Item, EconomyRules.CurrencyRule> legacyIndex() {
		Map<Item, EconomyRules.CurrencyRule> index = legacyIndex;
		if (index != null) {
			return index;
		}
		Map<Item, EconomyRules.CurrencyRule> built = new LinkedHashMap<>();
		for (EconomyRules.CurrencyRule rule : GameplayData.economyRules().currencies().values()) {
			for (String id : rule.legacyItems()) {
				Identifier key = Identifier.tryParse(id);
				if (key == null) {
					continue;
				}
				Item item = BuiltInRegistries.ITEM.getValue(key);
				// An unresolvable id yields AIR. Failing here (rather than skipping)
				// keeps a typo in economy.json from making an old currency stack
				// permanently unconvertible; item registration has already run when
				// this index is built (see init()).
				if (item == null || item == net.minecraft.world.item.Items.AIR) {
					throw new IllegalStateException("economy.json lists unknown legacy item '" + id + "'");
				}
				built.put(item, rule);
			}
		}
		legacyIndex = Map.copyOf(built);
		return legacyIndex;
	}

	private static long saturatedAdd(long left, long right) {
		long sum = left + right;
		if (((left ^ sum) & (right ^ sum)) < 0) {
			return Long.MAX_VALUE;
		}
		return sum;
	}

	private static long saturatedMultiply(long count, long perItem) {
		try {
			return Math.multiplyExact(count, perItem);
		} catch (ArithmeticException e) {
			return Long.MAX_VALUE;
		}
	}
}
