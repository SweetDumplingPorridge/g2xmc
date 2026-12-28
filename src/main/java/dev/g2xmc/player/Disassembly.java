package dev.g2xmc.player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import dev.g2xmc.block.DisassemblyMachineBlockEntity;
import dev.g2xmc.data.EconomyRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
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
		BALANCE_FULL,
		PREPARED,
		REPLAYED,
		PENDING_MISSING,
		EMPTY,
		NO_RECYCLE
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
		long balanceBefore = profile.scrap;
		long credited = Economy.add(profile, EconomyRules.Currency.SCRAP, quote.scrap()) - balanceBefore;
		dev.g2xmc.block.CommissionBoard.progress(player, dev.g2xmc.block.CommissionBoard.Kind.DISASSEMBLE, credited);
		return new Result(Status.DISMANTLED, quote.count(), quote.scrap());
	}

	/**
	 * Records a disassembly intent without changing inventory or balance (D122).
	 * An already completed request replays its receipt; an existing pending
	 * request is refreshed without creating a second entry.
	 */
	public static Result prepare(ServerPlayer player, String requestId, int slot, int count, Rule rule) {
		if (player == null || requestId == null || requestId.isBlank()) {
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		DisassemblyLedger ledger = Profiles.ledger(player);
		DisassemblyLedger.Receipt done = ledger.completed(requestId);
		if (done != null) {
			return new Result(Status.REPLAYED, done.consumed(), done.scrap());
		}
		DisassemblyLedger.Pending existing = ledger.pending(requestId);
		if (existing != null) {
			return new Result(Status.PREPARED, existing.count(), existing.scrap());
		}
		if (slot < 0 || slot >= player.getInventory().getContainerSize() || rule == null || count <= 0) {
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
		if (!canHold(player, quote.scrap())) {
			return new Result(Status.BALANCE_FULL, 0, 0);
		}
		String itemId = BuiltInRegistries.ITEM.getKey(rule.input()).toString();
		ledger.putPending(requestId, new DisassemblyLedger.Pending(
				itemId, slot, quote.count(), rule.scrapPerItem(), quote.scrap()));
		return new Result(Status.PREPARED, quote.count(), quote.scrap());
	}

	/**
	 * Commits a prepared request exactly once. The balance capacity is rechecked
	 * against the authoritative current balance before either side is changed.
	 */
	public static Result commit(ServerPlayer player, String requestId) {
		if (player == null || requestId == null || requestId.isBlank()) {
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		DisassemblyLedger ledger = Profiles.ledger(player);
		DisassemblyLedger.Receipt done = ledger.completed(requestId);
		if (done != null) {
			return new Result(Status.REPLAYED, done.consumed(), done.scrap());
		}
		DisassemblyLedger.Pending pending = ledger.pending(requestId);
		if (pending == null) {
			return new Result(Status.PENDING_MISSING, 0, 0);
		}
		if (DisassemblyLedger.MACHINE_SOURCE.equals(pending.source())) {
			return commitMachine(player, requestId, pending, ledger);
		}
		if (pending.slot() < 0 || pending.slot() >= player.getInventory().getContainerSize()) {
			ledger.removePending(requestId);
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		Identifier id = Identifier.tryParse(pending.itemId());
		Item expected = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
		ItemStack stack = player.getInventory().getItem(pending.slot());
		if (expected == null || stack.isEmpty() || !stack.is(expected)
				|| stack.getCount() < pending.count()) {
			ledger.removePending(requestId);
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		if (!canHold(player, pending.scrap())) {
			return new Result(Status.BALANCE_FULL, 0, 0);
		}
		stack.shrink(pending.count());
		long balanceBefore = Profiles.get(player).scrap;
		long credited = Economy.add(Profiles.get(player), EconomyRules.Currency.SCRAP, pending.scrap()) - balanceBefore;
		ledger.removePending(requestId);
		ledger.complete(requestId, new DisassemblyLedger.Receipt(pending.count(), pending.scrap()));
		dev.g2xmc.block.CommissionBoard.progress(player, dev.g2xmc.block.CommissionBoard.Kind.DISASSEMBLE, credited);
		return new Result(Status.DISMANTLED, pending.count(), pending.scrap());
	}

	/** Prepare and commit one idempotent request; duplicates return the original receipt. */
	public static Result dismantleOnce(ServerPlayer player, String requestId, int slot, int count, Rule rule) {
		if (player == null || requestId == null || requestId.isBlank()) {
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		DisassemblyLedger ledger = Profiles.ledger(player);
		DisassemblyLedger.Receipt done = ledger.completed(requestId);
		if (done != null) {
			return new Result(Status.REPLAYED, done.consumed(), done.scrap());
		}
		if (ledger.pending(requestId) == null) {
			Result prepared = prepare(player, requestId, slot, count, rule);
			if (prepared.status() != Status.PREPARED && prepared.status() != Status.REPLAYED) {
				return prepared;
			}
			if (prepared.status() == Status.REPLAYED) {
				return prepared;
			}
		}
		return commit(player, requestId);
	}

	/**
	 * Prepares a machine-container request without consuming. The first slot in
	 * vanilla hopper order with a positive recycle amount is recorded, skipping
	 * empty and zero-recycle slots.
	 */
	public static Result prepareMachine(ServerPlayer player, String requestId, BlockPos machinePos) {
		if (player == null || requestId == null || requestId.isBlank() || machinePos == null) {
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		DisassemblyLedger ledger = Profiles.ledger(player);
		DisassemblyLedger.Receipt done = ledger.completed(requestId);
		if (done != null) {
			return new Result(Status.REPLAYED, done.consumed(), done.scrap());
		}
		DisassemblyLedger.Pending existing = ledger.pending(requestId);
		if (existing != null) {
			return new Result(Status.PREPARED, existing.count(), existing.scrap());
		}
		if (!(player.level().getBlockEntity(machinePos) instanceof DisassemblyMachineBlockEntity machine)) {
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		boolean any = false;
		for (int slot = 0; slot < machine.getContainerSize(); slot++) {
			ItemStack stack = machine.getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}
			any = true;
			long base = RecycleAmount.of(stack);
			if (base <= 0) {
				continue;
			}
			long amount = DisassemblyMachineBlockEntity.scrapWithGear(player, stack, base);
			if (!canHold(player, amount)) {
				return new Result(Status.BALANCE_FULL, 0, 0);
			}
			String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
			ledger.putPending(requestId, new DisassemblyLedger.Pending(
					itemId, slot, 1, base, amount,
					DisassemblyLedger.MACHINE_SOURCE, machinePos.asLong()));
			return new Result(Status.PREPARED, 1, amount);
		}
		return new Result(any ? Status.NO_RECYCLE : Status.EMPTY, 0, 0);
	}

	private static Result commitMachine(ServerPlayer player, String requestId,
			DisassemblyLedger.Pending pending, DisassemblyLedger ledger) {
		BlockPos pos = BlockPos.of(pending.machinePos());
		if (!(player.level().getBlockEntity(pos) instanceof DisassemblyMachineBlockEntity machine)) {
			ledger.removePending(requestId);
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		if (pending.slot() < 0 || pending.slot() >= machine.getContainerSize()) {
			ledger.removePending(requestId);
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		Identifier id = Identifier.tryParse(pending.itemId());
		Item expected = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
		ItemStack stack = machine.getItem(pending.slot());
		if (expected == null || stack.isEmpty() || !stack.is(expected)
				|| stack.getCount() < pending.count()
				|| RecycleAmount.of(stack) != pending.scrapPerItem()) {
			ledger.removePending(requestId);
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		if (!canHold(player, pending.scrap())) {
			return new Result(Status.BALANCE_FULL, 0, 0);
		}
		stack.shrink(pending.count());
		machine.setItem(pending.slot(), stack);
		long balanceBefore = Profiles.get(player).scrap;
		long credited = Economy.add(Profiles.get(player), EconomyRules.Currency.SCRAP, pending.scrap()) - balanceBefore;
		ledger.removePending(requestId);
		ledger.complete(requestId, new DisassemblyLedger.Receipt(pending.count(), pending.scrap()));
		dev.g2xmc.block.CommissionBoard.progress(player, dev.g2xmc.block.CommissionBoard.Kind.DISASSEMBLE, credited);
		return new Result(Status.DISMANTLED, pending.count(), pending.scrap());
	}

	/** Prepare and commit one machine-container request; duplicates replay the receipt. */
	public static Result dismantleOnceMachine(ServerPlayer player, String requestId, BlockPos machinePos) {
		if (player == null || requestId == null || requestId.isBlank() || machinePos == null) {
			return new Result(Status.INVALID_INPUT, 0, 0);
		}
		DisassemblyLedger ledger = Profiles.ledger(player);
		DisassemblyLedger.Receipt done = ledger.completed(requestId);
		if (done != null) {
			return new Result(Status.REPLAYED, done.consumed(), done.scrap());
		}
		if (ledger.pending(requestId) == null) {
			Result prepared = prepareMachine(player, requestId, machinePos);
			if (prepared.status() != Status.PREPARED && prepared.status() != Status.REPLAYED) {
				return prepared;
			}
			if (prepared.status() == Status.REPLAYED) {
				return prepared;
			}
		}
		return commit(player, requestId);
	}

	/** Commits every pending request for the joining player; returns how many applied. */
	public static int recover(ServerPlayer player) {
		if (player == null) {
			return 0;
		}
		List<String> ids = new ArrayList<>(Profiles.ledger(player).pendingIds());
		int applied = 0;
		for (String id : ids) {
			if (commit(player, id).applied()) {
				applied++;
			}
		}
		return applied;
	}

	private static boolean canHold(ServerPlayer player, long scrap) {
		long balance = Economy.get(Profiles.get(player), EconomyRules.Currency.SCRAP);
		return scrap <= Long.MAX_VALUE - balance;
	}
}
