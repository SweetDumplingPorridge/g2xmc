package dev.g2xmc.player;

import java.util.Objects;

import dev.g2xmc.data.EconomyRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side disassembly quote and atomic apply chain (D113 first slice).
 *
 * <p>This is deliberately not a player-facing entry: there is no command,
 * network packet, menu or block here. A caller supplies the fixed {@link Rule}
 * explicitly; the first slice is exercised by the test fixture only. Production
 * rules, rounding, the block/menu and persistence are the next slice.
 *
 * <p>Quote returns no consumption when the item, slot, count or rule is invalid
 * or when the computed output is zero. Apply shrinks and credits only after the
 * same checks pass, so an invalid request cannot eat an item or mint scrap.
 */
public final class Disassembly {
	/** A single-item test rule; the caller owns the production decision. */
	public record Rule(Item input, long scrapPerItem) {
		public Rule {
			Objects.requireNonNull(input, "a disassembly rule needs an input item");
			if (scrapPerItem < 0) {
				throw new IllegalArgumentException("scrapPerItem must be >= 0, was " + scrapPerItem);
			}
		}
	}

	/** A non-mutating quote; {@code count == 0} means refused. */
	public record Quote(int count, long scrap) {
		public boolean empty() {
			return count <= 0 || scrap <= 0;
		}
	}

	public enum Status {
		DISMANTLED,
		INVALID_INPUT,
		ZERO_OUTPUT,
		BALANCE_FULL
	}

	/** Result of an apply attempt; only {@link Status#DISMANTLED} changed state. */
	public record Result(Status status, int consumed, long scrap) {
		public boolean applied() {
			return status == Status.DISMANTLED;
		}
	}

	private Disassembly() {
	}

	/** Quotes the stack currently in {@code slot}; never mutates it. */
	public static Quote quote(ServerPlayer player, int slot, int count, Rule rule) {
		if (player == null || slot < 0 || slot >= player.getInventory().getContainerSize()) {
			return new Quote(0, 0);
		}
		return quote(player.getInventory().getItem(slot), count, rule);
	}

	/** Pure quote over a stack and an explicit rule. */
	public static Quote quote(ItemStack stack, int count, Rule rule) {
		if (stack == null || stack.isEmpty() || rule == null || count <= 0
				|| count > stack.getCount() || !stack.is(rule.input())
				|| rule.scrapPerItem() <= 0) {
			return new Quote(0, 0);
		}
		long scrap;
		try {
			scrap = Math.multiplyExact((long) count, rule.scrapPerItem());
		} catch (ArithmeticException e) {
			return new Quote(0, 0);
		}
		return scrap <= 0 ? new Quote(0, 0) : new Quote(count, scrap);
	}

	/**
	 * Atomically deducts the quoted items and credits scrap points.
	 *
	 * <p>Invalid input, a zero rule or a zero quote never shrinks the stack and
	 * never touches the player's balance.
	 */
	public static Result dismantle(ServerPlayer player, int slot, int count, Rule rule) {
		if (player == null || slot < 0 || slot >= player.getInventory().getContainerSize()
				|| rule == null || count <= 0) {
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		ItemStack stack = player.getInventory().getItem(slot);
		if (stack.isEmpty() || !stack.is(rule.input()) || count > stack.getCount()) {
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		if (rule.scrapPerItem() <= 0) {
			return new Result(Status.ZERO_OUTPUT, 0, 0);
		}
		Quote quote = quote(stack, count, rule);
		if (quote.empty()) {
			return new Result(Status.ZERO_OUTPUT, 0, 0);
		}
		PlayerProfile profile = Profiles.get(player);
		long balance = Economy.get(profile, EconomyRules.Currency.SCRAP);
		if (quote.scrap() > Long.MAX_VALUE - balance) {
			return new Result(Status.BALANCE_FULL, 0, 0);
		}
		stack.shrink(quote.count());
		Economy.add(profile, EconomyRules.Currency.SCRAP, quote.scrap());
		return new Result(Status.DISMANTLED, quote.count(), quote.scrap());
	}
}
