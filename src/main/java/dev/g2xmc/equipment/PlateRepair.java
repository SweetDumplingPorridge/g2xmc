package dev.g2xmc.equipment;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative credit transaction for repairing one currently worn
 * formal NewEnumerator9 chest piece.
 *
 * <p>The original armor-bench repair price is UNKNOWN in the design documents.
 * {@link #DEFAULT_PRICE_CREDITS} is therefore an explicitly configurable MC
 * adaptation, not an original rule. A server operator may override it with
 * {@code -Dg2xmc.plateRepair.credits=N}, or an admin workstation may pass its
 * own server-side price to {@link #repair(ServerPlayer, long)}.
 *
 * <p>This class does not check admin permission and has no client entry point.
 * The admin workstation must enforce its own permission check and invoke this
 * only on the logical server thread.
 */
public final class PlateRepair {
	public static final long DEFAULT_PRICE_CREDITS = 10L;
	public static final String PRICE_PROPERTY = "g2xmc.plateRepair.credits";

	private static final double EPSILON = 1e-9;

	public enum Status {
		READY,
		REPAIRED,
		INVALID_PLAYER,
		INVALID_PRICE,
		NOT_ELIGIBLE,
		NOT_DAMAGED,
		INSUFFICIENT_CREDITS,
		COMMIT_FAILED
	}

	public record Quote(Status status, long priceCredits, double maximum, double remaining) {
		public boolean repairable() {
			return status == Status.READY;
		}
	}

	public record Result(Status status, long chargedCredits, double repairedAmount) {
		public boolean repaired() {
			return status == Status.REPAIRED;
		}
	}

	private PlateRepair() {
	}

	/**
	 * Reads the server-side override, or returns the adapter default when absent.
	 * A malformed or negative override returns {@code -1}, which is rejected by
	 * {@link #quote(ServerPlayer, long)} without changing any state.
	 */
	public static long configuredPriceCredits() {
		String raw = System.getProperty(PRICE_PROPERTY);
		if (raw == null || raw.isBlank()) {
			return DEFAULT_PRICE_CREDITS;
		}
		try {
			return Long.parseLong(raw.trim());
		} catch (NumberFormatException invalid) {
			return -1L;
		}
	}

	/**
	 * Computes the current price and eligibility without changing the player,
	 * inventory or balance.
	 */
	public static Quote quote(ServerPlayer player, long priceCredits) {
		if (player == null) {
			return new Quote(Status.INVALID_PLAYER, priceCredits, 0.0, 0.0);
		}
		if (priceCredits < 0L) {
			return new Quote(Status.INVALID_PRICE, priceCredits, 0.0, 0.0);
		}
		if (!ArmorPlates.hasWorn(player)) {
			return new Quote(Status.NOT_ELIGIBLE, priceCredits, 0.0, 0.0);
		}
		double maximum = ArmorPlates.maximum(player);
		if (!Double.isFinite(maximum) || maximum <= 0.0) {
			return new Quote(Status.NOT_ELIGIBLE, priceCredits, 0.0, 0.0);
		}
		double remaining = ArmorPlates.remaining(player);
		if (!Double.isFinite(remaining)) {
			return new Quote(Status.NOT_ELIGIBLE, priceCredits, maximum, 0.0);
		}
		if (remaining >= maximum - EPSILON) {
			return new Quote(Status.NOT_DAMAGED, priceCredits, maximum, remaining);
		}
		return new Quote(Status.READY, priceCredits, maximum, remaining);
	}

	public static Result repair(ServerPlayer player) {
		return repair(player, configuredPriceCredits());
	}

	/**
	 * Charges first, then replaces the worn chest stack with the precomputed
	 * repaired stack. The precomputed stack changes only {@code ARMOR_PLATE};
	 * every other item component is preserved by {@link ItemStack#copy()}.
	 */
	public static Result repair(ServerPlayer player, long priceCredits) {
		Quote quote = quote(player, priceCredits);
		if (!quote.repairable()) {
			return new Result(quote.status(), 0L, 0.0);
		}

		ItemStack[] planned = new ItemStack[1];
		boolean canRepair = ArmorPlates.repairWorn(player,
				(target, slot, stack) -> planned[0] = stack);
		if (!canRepair || planned[0] == null || planned[0].isEmpty()) {
			return new Result(Status.COMMIT_FAILED, 0L, 0.0);
		}

		PlayerProfile profile = Profiles.get(player);
		if (!Economy.spend(profile, EconomyRules.Currency.CREDITS, priceCredits)) {
			return new Result(Status.INSUFFICIENT_CREDITS, 0L, 0.0);
		}

		try {
			player.setItemSlot(EquipmentSlot.CHEST, planned[0]);
		} catch (RuntimeException failure) {
			Economy.add(profile, EconomyRules.Currency.CREDITS, priceCredits);
			throw failure;
		}

		dev.g2xmc.player.CreditSpendReward.record(player, priceCredits);
		return new Result(Status.REPAIRED, priceCredits, quote.maximum() - quote.remaining());
	}
}
