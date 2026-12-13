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
 */
public enum AttachmentSlot {
	MUZZLE,
	OPTIC
}
