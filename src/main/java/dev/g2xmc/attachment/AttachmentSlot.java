package dev.g2xmc.attachment;

/**
 * The eight slots used by the decoded attachment table.
 *
 * <p>Wire codes 0 and 1 are the pre-WP6 muzzle/optic codes and stay pinned.
 * Codes 2..7 are the six slots added for the decoded table. The declaration
 * order follows the source table S01..S08; the wire code, not the ordinal,
 * is the stable protocol value.
 */
public enum AttachmentSlot {
	LASER(2, "laser", "S01_Laser"),
	GRIP(3, "grip", "S02_Grip"),
	KNIFE(4, "knife", "S03_Knife"),
	BUTT(5, "butt", "S04_Butt"),
	MAG(6, "mag", "S05_Mag"),
	OPTIC(1, "optic", "S06_Scope"),
	MUZZLE(0, "muzzle", "S07_Muzzle"),
	TRIPOD(7, "tripod", "S08_Tripod");

	private final int code;
	private final String key;
	private final String sourceName;

	AttachmentSlot(int code, String key, String sourceName) {
		this.code = code;
		this.key = key;
		this.sourceName = sourceName;
	}

	/** Stable wire code. */
	public int code() {
		return code;
	}

	/**
	 * Persisted component key. {@code optic} and {@code muzzle} intentionally
	 * keep their pre-WP6 names so existing NBT is not rewritten on load/save.
	 */
	public String key() {
		return key;
	}

	/** Decoded source enum display name, for diagnostics and UI labels. */
	public String sourceName() {
		return sourceName;
	}

	/** The slot for a wire code, or {@code null} for an unknown code. */
	public static AttachmentSlot byCode(int code) {
		for (AttachmentSlot slot : values()) {
			if (slot.code == code) {
				return slot;
			}
		}
		return null;
	}
}
