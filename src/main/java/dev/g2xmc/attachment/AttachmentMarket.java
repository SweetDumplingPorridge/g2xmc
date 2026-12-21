package dev.g2xmc.attachment;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.data.AttachmentRules;
import dev.g2xmc.data.AttachmentRules.Entry;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative admin-trial shop API for decoded attachments.
 *
 * <p>Default access is the same gamemaster permission bar as the attachment
 * debug entry. Payment reuses the existing economy; the source research cost is
 * charged as TECH points. No ordinary-player route is opened here.
 */
public final class AttachmentMarket {
	private AttachmentMarket() {
	}

	public enum Outcome {
		PURCHASED,
		NOT_ALLOWED,
		UNKNOWN_GOODS,
		UNAVAILABLE,
		NO_SPACE,
		INSUFFICIENT_FUNDS,
		DELIVERY_FAILED
	}

	public record Offer(
			String key,
			int rowId,
			int attachId,
			AttachmentSlot slot,
			Identifier itemId,
			String name,
			long price,
			EconomyRules.Currency currency) {

		public Offer {
			if (key == null || key.isBlank()) {
				throw new IllegalArgumentException("offer key must not be blank");
			}
			if (rowId < 0 || attachId <= 0) {
				throw new IllegalArgumentException("offer ids must be valid");
			}
			if (slot == null || itemId == null || name == null || name.isBlank()) {
				throw new IllegalArgumentException("offer metadata must not be null or blank");
			}
			if (price < 0) {
				throw new IllegalArgumentException("offer price must not be negative");
			}
			if (currency == null) {
				throw new IllegalArgumentException("offer currency must not be null");
			}
		}
	}

	public record Result(Outcome outcome, Offer offer, long charged) {
		public Result {
			if (outcome == null) {
				throw new IllegalArgumentException("purchase outcome must not be null");
			}
			if (charged < 0) {
				throw new IllegalArgumentException("charged amount must not be negative");
			}
		}

		public boolean purchased() {
			return outcome == Outcome.PURCHASED;
		}

		/**
		 * True only when payment succeeded and the item was already inserted into
		 * the player's inventory. No separate stack is returned, so a caller cannot
		 * deliver the same purchase a second time.
		 */
		public boolean delivered() {
			return outcome == Outcome.PURCHASED;
		}
	}

	/** Every active decoded attachment, in source row order. */
	public static List<Offer> offers() {
		List<Offer> out = new ArrayList<>();
		for (Entry entry : AttachmentRules.entries()) {
			out.add(offerOf(entry));
		}
		return List.copyOf(out);
	}

	/** Looks up an active offer by its attachment_rules key such as attach:26. */
	public static Offer offer(String key) {
		if (key == null) {
			return null;
		}
		return offers().stream().filter(o -> o.key().equals(key)).findFirst().orElse(null);
	}

	public static Result purchase(ServerPlayer player, int attachId) {
		Offer offer = offer("attach:" + attachId);
		return offer == null ? refused(Outcome.UNKNOWN_GOODS, null) : purchase(player, offer);
	}

	private static Offer offerOf(Entry entry) {
		return new Offer(
				"attach:" + entry.attachId(),
				entry.attachId(),
				entry.attachId(),
				entry.slot(),
				Attachments.original(entry.attachId()),
				entry.displayName(),
				entry.techPrice(),
				EconomyRules.Currency.TECH);
	}

	private static Result purchase(ServerPlayer player, Offer offer) {
		if (player == null
				|| !player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
			return refused(Outcome.NOT_ALLOWED, offer);
		}
		Item item = AttachmentItems.item(Attachments.byId(offer.itemId()));
		if (item == null) {
			return refused(Outcome.UNAVAILABLE, offer);
		}
		Inventory inventory = player.getInventory();
		if (!hasRoom(inventory, item)) {
			return refused(Outcome.NO_SPACE, offer);
		}
		var profile = Profiles.get(player);
		if (!Economy.spend(profile, offer.currency(), offer.price())) {
			return refused(Outcome.INSUFFICIENT_FUNDS, offer);
		}
		if (!inventory.add(new ItemStack(item))) {
			Economy.add(profile, offer.currency(), offer.price());
			return refused(Outcome.DELIVERY_FAILED, offer);
		}
		return new Result(Outcome.PURCHASED, offer, offer.price());
	}

	private static boolean hasRoom(Inventory inventory, Item item) {
		ItemStack sample = new ItemStack(item);
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack existing = inventory.getItem(slot);
			if (existing.isEmpty()) {
				return true;
			}
			if (ItemStack.isSameItemSameComponents(existing, sample)
					&& existing.getCount() < existing.getMaxStackSize()) {
				return true;
			}
		}
		return false;
	}

	private static Result refused(Outcome outcome, Offer offer) {
		return new Result(outcome, offer, 0L);
	}
}
