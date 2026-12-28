package dev.g2xmc.attachment;

import java.util.Objects;
import java.util.Optional;

import dev.g2xmc.combat.AttachmentEffects;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.data.WeaponDefinition;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side install / remove of weapon attachments.
 *
 * <p>This is the only place that moves a part between an inventory and a gun.
 * The target is a live {@link GunState}; the caller persists it through the
 * loadout write-back after {@link Result#changed()}. Every mounted part is kept
 * as its exact one-item stack in {@link GunState#parts()}, so names, enchantments,
 * custom components and counts survive unmounting. All changes are server-side.
 */
public final class AttachmentInstall {
	public enum Outcome {
		/** The part was mounted and one item consumed. */
		INSTALLED,
		/** The part was unmounted and returned to the player's inventory. */
		REMOVED,
		/** The target is not one of this mod's guns. */
		NOT_A_GUN,
		/** The part stack was empty. */
		EMPTY_ATTACHMENT,
		/** The stack is not an attachment item this build knows. */
		UNKNOWN_ATTACHMENT,
		/** The part belongs to another slot (e.g. a scope into the muzzle). */
		WRONG_SLOT,
		/** Kept for the existing wire/command vocabulary; mounts preserve components now. */
		MODIFIED_ATTACHMENT,
		/** The target slot already holds a part; unmount it first. */
		SLOT_OCCUPIED,
		/** Unmounting a slot that holds nothing. */
		NO_ATTACHMENT,
		/** Unmounting would have nowhere to put the part or its displaced rounds. */
		INVENTORY_FULL,
		/** The gun's per-weapon whitelist does not allow this attachment slot (D120). */
		INCOMPATIBLE_GUN
	}

	/**
	 * @param outcome    what happened
	 * @param attachment the part involved, or {@code null} when the call was
	 *                   refused before a definition was resolved
	 */
	public record Result(Outcome outcome, Attachment attachment) {
		public Result {
			Objects.requireNonNull(outcome, "outcome");
		}

		public boolean changed() {
			return outcome == Outcome.INSTALLED || outcome == Outcome.REMOVED;
		}

		static Result refused(Outcome outcome) {
			return new Result(outcome, null);
		}

		static Result done(Outcome outcome, Attachment attachment) {
			return new Result(outcome, attachment);
		}
	}

	private AttachmentInstall() {
	}

	public static Result install(Player player, GunState gun, ItemStack attachment) {
		Attachment definition = AttachmentItems.of(attachment);
		AttachmentSlot slot = definition == null ? AttachmentSlot.MUZZLE : definition.slot();
		return install(player, gun, attachment, slot);
	}

	public static Result install(Player player, GunState gun, ItemStack attachment, AttachmentSlot slot) {
		requireServer(player);
		Objects.requireNonNull(slot, "slot");
		if (!isGun(gun) || dev.g2xmc.player.Profiles.get(player).loadout.onLoan(gun.id())) {
			return Result.refused(Outcome.NOT_A_GUN);
		}
		if (attachment == null || attachment.isEmpty()) {
			return Result.refused(Outcome.EMPTY_ATTACHMENT);
		}
		Attachment definition = AttachmentItems.of(attachment);
		if (definition == null) {
			return Result.refused(Outcome.UNKNOWN_ATTACHMENT);
		}
		if (definition.slot() != slot) {
			return Result.done(Outcome.WRONG_SLOT, definition);
		}
		if (!AttachmentCompatibility.allows(gun, definition)) {
			return Result.done(Outcome.INCOMPATIBLE_GUN, definition);
		}
		WeaponAttachments mounted = WeaponAttachments.of(gun);
		if (mounted.get(slot).isPresent()) {
			return Result.refused(Outcome.SLOT_OCCUPIED);
		}
		WeaponAttachments updated = mounted.with(slot, definition.id());
		if (slot == AttachmentSlot.MAG && !fitMagazine(player, gun, updated)) {
			return Result.refused(Outcome.INVENTORY_FULL);
		}
		NonNullList<ItemStack> parts = parts(gun);
		parts.set(slot.code(), attachment.copyWithCount(1));
		gun.setAttachments(updated);
		gun.setParts(parts);
		attachment.shrink(1);
		return Result.done(Outcome.INSTALLED, definition);
	}

	/** Preflight both directions before changing the gun or consuming the part. */
	private static boolean fitMagazine(Player player, GunState gun, WeaponAttachments updated) {
		ServerPlayer serverPlayer = player instanceof ServerPlayer server ? server : null;
		WeaponDefinition weapon = gun.definition();
		int capacity = AttachmentEffects.resolve(weapon.id(), updated)
				.magazineCapacity(serverPlayer, weapon.mc().magazine(), gun);
		int loaded = gun.magazine();
		if (loaded <= capacity) {
			return true;
		}
		int overflow = loaded - capacity;
		if (WeaponReserve.unlimited(weapon, gun.equippedSlot(), gun)) {
			gun.setMagazine(capacity);
			return true;
		}
		int reserve = WeaponReserve.of(gun);
		if (WeaponReserve.capacity(serverPlayer, weapon, gun) - reserve < overflow) {
			return false;
		}
		WeaponReserve.set(gun, reserve + overflow);
		gun.setMagazine(capacity);
		return true;
	}

	/**
	 * Unmounts whatever sits in {@code slot} and puts the exact part stack back
	 * into the player's main inventory.
	 */
	public static Result remove(Player player, GunState gun, AttachmentSlot slot) {
		requireServer(player);
		Objects.requireNonNull(slot, "slot");
		if (!isGun(gun) || dev.g2xmc.player.Profiles.get(player).loadout.onLoan(gun.id())) {
			return Result.refused(Outcome.NOT_A_GUN);
		}
		WeaponAttachments mounted = WeaponAttachments.of(gun);
		Optional<Identifier> mountedId = mounted.get(slot);
		if (mountedId.isEmpty()) {
			return Result.refused(Outcome.NO_ATTACHMENT);
		}
		Attachment definition = Attachments.byId(mountedId.get());
		if (definition == null) {
			return Result.refused(Outcome.UNKNOWN_ATTACHMENT);
		}
		NonNullList<ItemStack> parts = parts(gun);
		ItemStack returned = parts.get(slot.code());
		if (returned.isEmpty()) {
			returned = AttachmentItems.stackOf(definition);
		} else if (AttachmentItems.of(returned) != definition || returned.getCount() != 1) {
			return Result.refused(Outcome.UNKNOWN_ATTACHMENT);
		}
		if (returned.isEmpty()) {
			return Result.refused(Outcome.UNKNOWN_ATTACHMENT);
		}
		int target = roomFor(player, returned);
		if (target == Inventory.NOT_FOUND_INDEX) {
			return Result.refused(Outcome.INVENTORY_FULL);
		}
		WeaponAttachments remaining = mounted.without(slot);
		if (slot == AttachmentSlot.MAG && !fitMagazine(player, gun, remaining)) {
			return Result.refused(Outcome.INVENTORY_FULL);
		}
		addToSlot(player.getInventory(), target, returned);
		parts.set(slot.code(), ItemStack.EMPTY);
		gun.setAttachments(remaining);
		gun.setParts(parts);
		return Result.done(Outcome.REMOVED, definition);
	}

	/** True when {@code gun} is a non-empty GunState with a known definition. */
	public static boolean isGun(GunState gun) {
		return gun != null && !gun.isEmpty() && gun.definition() != null;
	}

	/**
	 * True when {@code stack} carries no component of its own, i.e. it is
	 * indistinguishable from a freshly built stack of the same item.
	 */
	static boolean hasDefaultComponents(ItemStack stack) {
		return ItemStack.isSameItemSameComponents(stack, new ItemStack(stack.getItem()));
	}

	private static NonNullList<ItemStack> parts(GunState gun) {
		NonNullList<ItemStack> items = NonNullList.withSize(
				AttachmentSlot.values().length, ItemStack.EMPTY);
		java.util.Collections.copy(items, gun.parts());
		return items;
	}

	private static int roomFor(Player player, ItemStack one) {
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack existing = inventory.getItem(slot);
			if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, one)
					&& existing.getCount() < existing.getMaxStackSize()) {
				return slot;
			}
		}
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			if (inventory.getItem(slot).isEmpty()) {
				return slot;
			}
		}
		return Inventory.NOT_FOUND_INDEX;
	}

	private static void addToSlot(Inventory inventory, int slot, ItemStack one) {
		ItemStack existing = inventory.getItem(slot);
		if (existing.isEmpty()) {
			inventory.setItem(slot, one);
		} else {
			existing.grow(one.getCount());
		}
	}

	private static void requireServer(Player player) {
		Objects.requireNonNull(player, "player");
		if (player.level().isClientSide()) {
			throw new IllegalStateException(
					"attachments are installed and removed on the server; the client only sends the intent");
		}
	}
}
