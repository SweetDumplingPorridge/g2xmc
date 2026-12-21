package dev.g2xmc.attachment;

import java.util.Objects;
import java.util.Optional;

import dev.g2xmc.combat.AttachmentEffects;
import dev.g2xmc.combat.GunItem;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.registry.G2Components;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Server-side install / remove of weapon attachments (S4-4a).
 *
 * <p>This is the only place that moves a part between an inventory and a gun.
 * It is a plain server API: a client never mutates a gun, it sends an intention
 * and this runs on the logical server against the stacks the server resolved.
 * There is deliberately no packet entry point in this slice — the player-facing
 * UI and network path are S4-4b, deferred. {@code /g2 attachment …} exists as a
 * debug-gated test entry only.
 *
 * <p><b>Why the gate is "is a g2xmc gun" and not {@code stack.has(ATTACHMENTS)}.</b>
 * A gun that has never had a part mounted carries no {@code g2xmc:attachments}
 * component at all, by design: an absent component reads as
 * {@link WeaponAttachments#EMPTY}, which is what keeps a bare gun bit-identical
 * to its pre-S4 numbers (DECISIONS D89). A literal "has the component" check
 * would therefore refuse every first install. The effective gate is the same
 * thing the requirement is after — the stack must be one of this mod's guns,
 * the only items the component means anything on. A stack that carries the
 * component but is not a gun is refused as well, because the item check runs
 * first.
 *
 * <p><b>Nothing is ever destroyed.</b> Installing consumes exactly one part and
 * only after every check passed; unmounting puts the part back into the player's
 * main inventory and refuses when there is no room, leaving the gun untouched.
 * There is no "drop it on the floor" path, because a part that silently lands in
 * a wall or on a full inventory is a part the player loses.
 *
 * <p><b>Only default parts are accepted.</b> The mounted value is the part's id
 * and nothing else, and unmounting rebuilds a default stack from that id, so a
 * part carrying a custom name, enchantments or any other extra component would
 * come back as a plain one — the player would lose whatever made that particular
 * stack special. Until a component-preserving round trip exists (deferred to
 * S4-4b, DECISIONS D92 revision 1), such a stack is refused with
 * {@link Outcome#MODIFIED_ATTACHMENT} and the refusal happens before either
 * stack is touched, so the part stays exactly as the player had it.
 *
 * <p><b>Legality.</b> Unknown parts, an empty part stack and a part that belongs
 * to the other slot are refused here; {@link WeaponAttachments} refuses the same
 * things again in both codecs, so a value that reached a save by another route
 * still cannot be mounted or applied.
 */
public final class AttachmentInstall {
	/**
	 * What happened. Every refusal is a distinct value so callers (a command, a
	 * future screen, a test) can react without parsing a string, and so a test can
	 * assert <em>which</em> guard fired rather than only that something failed.
	 */
	public enum Outcome {
		/** The part was mounted and one item consumed. */
		INSTALLED,
		/** The part was unmounted and returned to the player's inventory. */
		REMOVED,
		/** The target stack is not one of this mod's guns. */
		NOT_A_GUN,
		/** The part stack was empty. */
		EMPTY_ATTACHMENT,
		/** The stack is not an attachment item this build knows. */
		UNKNOWN_ATTACHMENT,
		/** The part belongs to another slot (e.g. a scope into the muzzle). */
		WRONG_SLOT,
		/**
		 * The part stack is not a default one: it carries a custom name,
		 * enchantments or other extra components. The gun stores only the part's id
		 * and unmounting rebuilds a default stack, so installing this stack would
		 * hand back an altered part; it is refused instead and kept as it is
		 * (DECISIONS D92 revision 1).
		 */
		MODIFIED_ATTACHMENT,
		/** The target slot already holds a part; unmount it first. */
		SLOT_OCCUPIED,
		/** Unmounting a slot that holds nothing. */
		NO_ATTACHMENT,
		/**
		 * Unmounting would have nowhere to put the part or its displaced rounds,
		 * so nothing changed.
		 */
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

		/** True only for {@link Outcome#INSTALLED} and {@link Outcome#REMOVED}. */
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

	/**
	 * Mounts {@code attachment} in the slot its own definition names.
	 *
	 * @return {@link Outcome#INSTALLED}, or the reason nothing happened
	 */
	public static Result install(Player player, ItemStack gun, ItemStack attachment) {
		// A part that is not recognisable at all has no slot; the wrong-slot check
		// below is what must answer for a part that does, so an unknown stack is
		// resolved to MUZZLE only to reach the guard that names it.
		Attachment definition = AttachmentItems.of(attachment);
		AttachmentSlot slot = definition == null ? AttachmentSlot.MUZZLE : definition.slot();
		return install(player, gun, attachment, slot);
	}

	/**
	 * Mounts {@code attachment} in {@code slot}, which is what a UI or a command
	 * names. Refused with {@link Outcome#WRONG_SLOT} when the part does not fit
	 * there.
	 */
	public static Result install(Player player, ItemStack gun, ItemStack attachment, AttachmentSlot slot) {
		requireServer(player);
		Objects.requireNonNull(slot, "slot");
		if (!isGun(gun)) {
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
			// The definition is carried on the refusal so a caller can say which slot
			// the part does fit; `changed()` stays false either way.
			return Result.done(Outcome.WRONG_SLOT, definition);
		}
		if (!AttachmentCompatibility.allows(gun, definition)) {
			// Per-gun whitelist runs before either stack is touched: a refused install
			// must not consume the part or write the attachments component.
			return Result.done(Outcome.INCOMPATIBLE_GUN, definition);
		}
		if (Attachments.originalNumber(definition.id()).isEmpty() && !hasDefaultComponents(attachment)) {
			// Only the id is stored and unmounting rebuilds a default stack, so a
			// named or enchanted part would come back altered. Refuse before either
			// mutation: the pile keeps every component it had and the gun is
			// untouched (D92 revision 1).
			return Result.refused(Outcome.MODIFIED_ATTACHMENT);
		}
		WeaponAttachments mounted = WeaponAttachments.of(gun);
		if (mounted.get(slot).isPresent()) {
			return Result.refused(Outcome.SLOT_OCCUPIED);
		}
		// Both mutations are last and cannot fail: the value is legal by the
		// construction above, and a stack of at least one part is what was checked.
		gun.set(G2Components.ATTACHMENTS, mounted.with(slot, definition.id()));
		if (Attachments.originalNumber(definition.id()).isPresent()) {
			var parts = parts(gun);
			parts.set(slot.code(), attachment.copyWithCount(1));
			gun.set(G2Components.PARTS, ItemContainerContents.fromItems(parts));
		}
		attachment.shrink(1);
		return Result.done(Outcome.INSTALLED, definition);
	}

	/**
	 * Unmounts whatever sits in {@code slot} and puts it back into the player's
	 * main inventory.
	 *
	 * <p>Refuses with {@link Outcome#INVENTORY_FULL} when there is no room: the gun
	 * keeps the part, so a full inventory cannot delete it.
	 *
	 * <p>The stack handed back is a default one ({@link AttachmentItems#stackOf}).
	 * That is the minimal contract of this slice: since only default parts can be
	 * installed ({@link Outcome#MODIFIED_ATTACHMENT}), there is nothing to lose on
	 * the way out. Carrying components through the round trip is deferred — D92
	 * revision 1.
	 */
	public static Result remove(Player player, ItemStack gun, AttachmentSlot slot) {
		requireServer(player);
		Objects.requireNonNull(slot, "slot");
		if (!isGun(gun)) {
			return Result.refused(Outcome.NOT_A_GUN);
		}
		WeaponAttachments mounted = WeaponAttachments.of(gun);
		Optional<Identifier> mountedId = mounted.get(slot);
		if (mountedId.isEmpty()) {
			return Result.refused(Outcome.NO_ATTACHMENT);
		}
		// The codecs reject an id this build does not know, so this is only reachable
		// through the canonical constructor. Leave such a value alone rather than
		// clearing the slot and having nothing to hand back.
		Attachment definition = Attachments.byId(mountedId.get());
		if (definition == null) {
			return Result.refused(Outcome.UNKNOWN_ATTACHMENT);
		}
		var parts = parts(gun);
		ItemStack returned = parts.get(slot.code());
		if (returned.isEmpty()) returned = AttachmentItems.stackOf(definition);
		else if (AttachmentItems.of(returned) != definition || returned.getCount() != 1)
			return Result.refused(Outcome.UNKNOWN_ATTACHMENT);
		if (returned.isEmpty()) {
			return Result.refused(Outcome.UNKNOWN_ATTACHMENT);
		}
		int target = roomFor(player, returned);
		if (target == Inventory.NOT_FOUND_INDEX) {
			return Result.refused(Outcome.INVENTORY_FULL);
		}
		WeaponAttachments remaining = mounted.without(slot);
		int overflow = 0;
		if (slot == AttachmentSlot.MAG) {
			WeaponDefinition definitionOfGun = ((GunItem) gun.getItem()).definition();
			int loaded = gun.getOrDefault(G2Components.MAGAZINE, 0);
			int capacity = AttachmentEffects.resolve(definitionOfGun.id(), remaining)
					.magazineCapacity(definitionOfGun.mc().magazine());
			overflow = Math.max(0, loaded - capacity);
			if (overflow > 0
					&& WeaponReserve.capacity(definitionOfGun, gun) - WeaponReserve.of(gun) < overflow) {
				return Result.refused(Outcome.INVENTORY_FULL);
			}
		}
		// Move displaced rounds before shrinking the magazine. If anything is
		// interrupted between these statements, the worst case is a temporary
		// duplicate rather than lost ammunition; capacity was checked above.
		if (overflow > 0) {
			int loaded = gun.getOrDefault(G2Components.MAGAZINE, 0);
			WeaponReserve.set(gun, WeaponReserve.of(gun) + overflow);
			gun.set(G2Components.MAGAZINE, loaded - overflow);
		}
		// Room was found above, so neither line below can fail. Handing the part back
		// first means the worst imaginable interleaving duplicates a part instead of
		// deleting one.
		addToSlot(player.getInventory(), target, returned);
		gun.set(G2Components.ATTACHMENTS, remaining);
		if (!parts.get(slot.code()).isEmpty()) {
			parts.set(slot.code(), ItemStack.EMPTY);
			gun.set(G2Components.PARTS, ItemContainerContents.fromItems(parts));
		}
		return Result.done(Outcome.REMOVED, definition);
	}

	/**
	 * True when {@code stack} is one of this mod's guns, i.e. the only kind of
	 * stack an attachment can mount on.
	 */
	public static boolean isGun(ItemStack stack) {
		return stack != null && !stack.isEmpty() && stack.getItem() instanceof GunItem;
	}

	/**
	 * True when {@code stack} carries no component of its own — i.e. it is
	 * indistinguishable from a freshly built stack of the same item, which is the
	 * shape {@link AttachmentItems#stackOf} rebuilds when a part is unmounted.
	 *
	 * <p>{@link ItemStack#isSameItemSameComponents} compares the item and the whole
	 * component patch and deliberately ignores the count (26.2 sources,
	 * {@code ItemStack.java:637}), so a pile of two untouched suppressors counts as
	 * default while the same pile with a name does not. A custom name, enchantments,
	 * lore, {@code custom_data} or a damage value each show up as a non-empty patch
	 * and are therefore refused; nothing needs to enumerate the component types.
	 */
	static boolean hasDefaultComponents(ItemStack stack) {
		return ItemStack.isSameItemSameComponents(stack, new ItemStack(stack.getItem()));
	}

	/**
	 * A slot number in the player's <em>main</em> inventory (hotbar + 27) that can
	 * take {@code one}, or {@link Inventory#NOT_FOUND_INDEX}.
	 *
	 * <p>Deliberately limited to {@link Inventory#INVENTORY_SIZE}: the armour and
	 * offhand slots are not part of "the backpack", and a part appearing in the
	 * offhand mid-fight would be surprising. An existing stack of the same part is
	 * preferred, so unmounting a part the player already carries does not consume
	 * a fresh slot.
	 */
	private static net.minecraft.core.NonNullList<ItemStack> parts(ItemStack gun) {
		var items = net.minecraft.core.NonNullList.withSize(8, ItemStack.EMPTY);
		gun.getOrDefault(G2Components.PARTS, ItemContainerContents.EMPTY).copyInto(items);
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

	/**
	 * The API is authoritative state and lives on the logical server; a client
	 * calling it is a bug, not a request, so it fails loudly instead of being
	 * silently ignored on a client-only level.
	 */
	private static void requireServer(Player player) {
		Objects.requireNonNull(player, "player");
		if (player.level().isClientSide()) {
			throw new IllegalStateException(
					"attachments are installed and removed on the server; the client only sends the intent");
		}
	}
}
