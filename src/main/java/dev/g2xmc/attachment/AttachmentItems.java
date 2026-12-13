package dev.g2xmc.attachment;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The item side of an attachment: which stack carries which definition.
 *
 * <p><b>One id, not two tables.</b> An attachment's item is registered under the
 * attachment's own id ({@code g2xmc:suppressor} the definition and
 * {@code g2xmc:suppressor} the item are the same id, on purpose), so the mapping
 * is read back from the item registry instead of being kept in a second static
 * map that could drift. Registering the item under any other id therefore does
 * not silently "work": the stack stops being an attachment and
 * {@link #of(ItemStack)} returns {@code null}. {@code
 * AttachmentInstallGameTest.theAttachmentItemsAreRegisteredUnderTheirDefinitionIds}
 * pins that.
 *
 * <p>The item itself carries no effect. What a part does is read from the gun's
 * {@code g2xmc:attachments} component and the {@link Attachments} table; the
 * item is only the thing that can be carried, given and installed. See DECISIONS
 * D89 (data/effects) and D92 (this slice).
 */
public final class AttachmentItems {
	private AttachmentItems() {
	}

	/** The definition {@code stack} is an item of, or {@code null} for any other stack. */
	public static Attachment of(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return null;
		}
		return of(stack.getItem());
	}

	/**
	 * The definition {@code item} carries, or {@code null}.
	 *
	 * <p>Uses the registry key so an unregistered item (a hand-built stack, or a
	 * save from a build where the item was removed) simply is not an attachment
	 * rather than throwing.
	 */
	public static Attachment of(Item item) {
		if (item == null) {
			return null;
		}
		Identifier key = BuiltInRegistries.ITEM.getKey(item);
		return key == null ? null : Attachments.byId(key);
	}

	/** The registered item that carries {@code attachment}, or {@code null} when this build has none. */
	public static Item item(Attachment attachment) {
		if (attachment == null) {
			return null;
		}
		Item item = BuiltInRegistries.ITEM.getValue(attachment.id());
		return item == null || item == Items.AIR ? null : item;
	}

	/**
	 * A one-part stack of {@code attachment} — what is given back when it is
	 * unmounted. {@link ItemStack#EMPTY} when this build has no such item, so the
	 * caller refuses instead of handing out air.
	 */
	public static ItemStack stackOf(Attachment attachment) {
		Item item = item(attachment);
		return item == null ? ItemStack.EMPTY : new ItemStack(item);
	}
}
