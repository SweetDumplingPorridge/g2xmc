package dev.g2xmc.attachment;

import java.util.Map;
import java.util.Set;

import dev.g2xmc.combat.GunItem;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side per-gun whitelist for the existing suppressor and scope (D120).
 *
 * <p>This is an authored compatibility mapping for the two authored S4 parts:
 * it mirrors whether the decoded select table gives the corresponding gun type
 * a muzzle or scope slot. The decoded original table uses different attachment
 * rows than these two generic parts, so this is not a claim about original
 * attachment ids; formal compatibility still needs confirmation. Other
 * attachment rows are not mounted by this build.
 *
 * <p>Camera and revolver have no optic or muzzle slot in the decoded matrix;
 * heavy pistol has no muzzle slot. No production acquisition source is added:
 * the existing operator-gated {@link AttachmentSample} remains the only source.
 */
public final class AttachmentCompatibility {
	private static final Map<String, Set<AttachmentSlot>> ALLOWED = Map.of(
			"light_pistol", Set.of(AttachmentSlot.MUZZLE, AttachmentSlot.OPTIC),
			"pistol_heavy", Set.of(AttachmentSlot.OPTIC),
			"shotgun", Set.of(AttachmentSlot.MUZZLE, AttachmentSlot.OPTIC),
			"smg", Set.of(AttachmentSlot.MUZZLE, AttachmentSlot.OPTIC),
			"ar", Set.of(AttachmentSlot.MUZZLE, AttachmentSlot.OPTIC),
			"rf", Set.of(AttachmentSlot.MUZZLE, AttachmentSlot.OPTIC),
			"lmg", Set.of(AttachmentSlot.MUZZLE, AttachmentSlot.OPTIC));

	private AttachmentCompatibility() {
	}

	/** Slots allowed for a weapon id; camera/revolve and unknown ids have none. */
	public static Set<AttachmentSlot> slotsFor(String weaponId) {
		return ALLOWED.getOrDefault(weaponId, Set.of());
	}

	/** True when {@code gun} may accept {@code attachment} on the server. */
	public static boolean allows(ItemStack gun, Attachment attachment) {
		if (!(gun != null && !gun.isEmpty() && gun.getItem() instanceof GunItem gunItem)) {
			return false;
		}
		if (attachment == null) {
			return false;
		}
		var number = Attachments.originalNumber(attachment.id());
		if (number.isPresent()) {
			return dev.g2xmc.data.AttachmentRules.entries().stream().anyMatch(row ->
					row.attachId() == number.getAsInt() && row.slot() == attachment.slot()
					&& row.weapons().contains(gunItem.definition().id()));
		}
		return slotsFor(gunItem.definition().id()).contains(attachment.slot());
	}
}
