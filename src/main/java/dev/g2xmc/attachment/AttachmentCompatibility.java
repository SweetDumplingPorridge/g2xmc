package dev.g2xmc.attachment;

import java.util.Map;
import java.util.Set;

import dev.g2xmc.combat.GunState;

/**
 * Server-side per-gun whitelist for the existing suppressor and scope (D120).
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
	public static boolean allows(GunState gun, Attachment attachment) {
		if (gun == null || gun.isEmpty() || attachment == null || gun.definition() == null) {
			return false;
		}
		String weaponId = gun.definition().id();
		var number = Attachments.originalNumber(attachment.id());
		if (number.isPresent()) {
			return dev.g2xmc.data.AttachmentRules.entries().stream().anyMatch(row ->
					row.attachId() == number.getAsInt() && row.slot() == attachment.slot()
					&& row.weapons().contains(weaponId));
		}
		return slotsFor(weaponId).contains(attachment.slot());
	}
}
