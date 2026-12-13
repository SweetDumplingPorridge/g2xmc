package dev.g2xmc.attachment;

/**
 * Where an attachment mounts on a gun.
 *
 * <p>First slice (S4): the muzzle takes a suppressor (noise only) and the optic
 * takes a scope (aimed spread only) — see DECISIONS D89. Nothing else is
 * modelled yet: per-gun legality, magazines, barrels and stocks belong to the
 * item/acquisition slice (S4-4), which is deferred.
 *
 * <p>An unknown slot is a compile error rather than a string comparison, so a
 * persisted attachment id can only ever be mapped to one of these two places.
 *
 * <p><b>The number is part of the wire format.</b> The C2S intent packets
 * ({@code dev.g2xmc.attachment.AttachmentNetwork}) address a slot by its
 * {@link #code()}, not by {@link #ordinal()}: reordering the constants would
 * silently change what an old client asks for, so the codes are explicit and
 * pinned by a test. An unknown code is a malformed intent, never a fallback.
 */
public enum AttachmentSlot {
	MUZZLE(0),
	OPTIC(1);

	private final int code;

	AttachmentSlot(int code) {
		this.code = code;
	}

	/** The value written on the wire. */
	public int code() {
		return code;
	}

	/** The slot for a wire code, or {@code null} when this build does not model it. */
	public static AttachmentSlot byCode(int code) {
		for (AttachmentSlot slot : values()) {
			if (slot.code == code) {
				return slot;
			}
		}
		return null;
	}
}
