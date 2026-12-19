package dev.g2xmc.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side manual pickup slice (D121).
 *
 * <p>The manual path is the combat backpack session: while it is open, a combat
 * player may inspect nearby dropped items and take a requested amount. Only in
 * that state does the server close vanilla auto-pickup for the player; leaving
 * combat, closing the backpack, or an expired session restores ordinary
 * pickup. The ordinary (non-combat) state is never changed.
 *
 * <p>All moves are atomic on the server thread: the destination inventory is
 * offered a copy first and only the amount actually added is removed from the
 * item entity. A full inventory leaves the entity untouched. Nearby radius is
 * an authored first-slice pick (4 blocks); the decoded data has no distance.
 */
public final class CombatManualPickup {
	/** Nearby-list radius in blocks; first-slice authored value (not decoded). */
	public static final double NEARBY_RADIUS = 4.0;

	public enum Outcome {
		PICKED_UP,
		PARTIAL,
		INVENTORY_FULL,
		NOT_FOUND,
		NOT_OPEN,
		INVALID,
		NOT_ALLOWED
	}

	public record Result(Outcome outcome, int moved) {
		public Result {
			Objects.requireNonNull(outcome, "outcome");
		}

		public boolean changed() {
			return moved > 0;
		}

		static Result refused(Outcome outcome) {
			return new Result(outcome, 0);
		}
	}

	public record Nearby(UUID id, ItemStack stack, double distance) {
		public Nearby {
			Objects.requireNonNull(id, "id");
			Objects.requireNonNull(stack, "stack");
		}
	}

	private CombatManualPickup() {
	}

	/** True only while a combat backpack session is the active manual path. */
	public static boolean manualPathOpen(ServerPlayer player) {
		if (player == null || !CombatState.isActive(player.getUUID())
				|| !ActionGate.canAct(player)) {
			return false;
		}
		return CombatBackpack.isOpen(player)
				|| (player.containerMenu instanceof CombatBackpackMenu menu
						&& menu.stillValid(player));
	}

	/** Server-side gate called by the ItemEntity mixin before vanilla pickup. */
	public static boolean blocksAutoPickup(ServerPlayer player) {
		return manualPathOpen(player);
	}

	/** Snapshot of nearby dropped items visible to this manual path. */
	public static List<Nearby> nearby(ServerPlayer player) {
		if (!manualPathOpen(player) || !(player.level() instanceof ServerLevel level)) {
			return List.of();
		}
		double maxSq = NEARBY_RADIUS * NEARBY_RADIUS;
		List<Nearby> found = new ArrayList<>();
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class,
				player.getBoundingBox().inflate(NEARBY_RADIUS),
				item -> item.isAlive() && !item.isRemoved() && !item.getItem().isEmpty())) {
			double distanceSq = player.distanceToSqr(item);
			if (distanceSq <= maxSq) {
				found.add(new Nearby(item.getUUID(), item.getItem().copy(), Math.sqrt(distanceSq)));
			}
		}
		found.sort(Comparator.comparingDouble(Nearby::distance).thenComparing(n -> n.id().toString()));
		return List.copyOf(found);
	}

	/** Takes up to {@code requested} items from one nearby item entity. */
	public static Result pick(ServerPlayer player, UUID entityId, int requested) {
		if (!manualPathOpen(player)) {
			return Result.refused(Outcome.NOT_OPEN);
		}
		if (player.isCreative()) {
			return Result.refused(Outcome.NOT_ALLOWED);
		}
		if (entityId == null || requested <= 0 || !(player.level() instanceof ServerLevel level)) {
			return Result.refused(Outcome.INVALID);
		}
		Entity found = level.getEntity(entityId);
		if (!(found instanceof ItemEntity item) || !item.isAlive() || item.isRemoved()
				|| player.distanceToSqr(item) > NEARBY_RADIUS * NEARBY_RADIUS) {
			return Result.refused(Outcome.NOT_FOUND);
		}
		ItemStack source = item.getItem();
		if (source.isEmpty()) {
			return Result.refused(Outcome.NOT_FOUND);
		}
		int original = source.getCount();
		int want = Math.min(requested, original);
		ItemStack offer = source.copy();
		offer.setCount(want);
		int before = offer.getCount();
		player.getInventory().add(offer);
		int moved = before - offer.getCount();
		if (moved <= 0) {
			return Result.refused(Outcome.INVENTORY_FULL);
		}
		source.shrink(moved);
		if (source.isEmpty()) {
			item.discard();
		} else {
			item.setItem(source);
		}
		return new Result(moved < original ? Outcome.PARTIAL : Outcome.PICKED_UP, moved);
	}
}
