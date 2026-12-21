package dev.g2xmc.attachment;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;

import dev.g2xmc.G2xmc;
import net.minecraft.resources.Identifier;

/**
 * Attachment definitions and identifier conventions.
 *
 * <p>The two original definitions remain the only entries with gameplay
 * effects. The decoded table uses numeric {@code attach_type} values; those
 * are represented as {@code g2xmc:attach/<number>} so one component can hold
 * legacy named parts and decoded parts without a heterogeneous value type.
 * Numeric references are validated by the state codecs, but no effect is
 * applied until a later catalogue slice supplies a real definition.
 */
public final class Attachments {
	public static final Attachment SUPPRESSOR = new Attachment(G2xmc.id("suppressor"),
			AttachmentSlot.MUZZLE, 0.35, Attachment.MAX_MULTIPLIER);
	public static final Attachment SCOPE = new Attachment(G2xmc.id("scope"),
			AttachmentSlot.OPTIC, Attachment.MAX_MULTIPLIER, 0.60);

	public static final String ORIGINAL_PATH_PREFIX = "attach/";

	private static final Map<Identifier, Attachment> BY_ID;

	static {
		Map<Identifier, Attachment> byId = new LinkedHashMap<>();
		for (Attachment attachment : new Attachment[] { SUPPRESSOR, SCOPE }) {
			byId.put(attachment.id(), attachment);
		}
		for (var row : dev.g2xmc.data.AttachmentRules.entries()) {
			var id = original(row.attachId());
			if (byId.put(id, new Attachment(id, row.slot(), 1, 1)) != null)
				throw new IllegalArgumentException("duplicate attachment " + id);
		}
		BY_ID = Map.copyOf(byId);
	}

	private Attachments() {
	}

	/** The gameplay definition for {@code id}, or {@code null} if this build has none. */
	public static Attachment byId(Identifier id) {
		return id == null ? null : BY_ID.get(id);
	}

	/** Stable identifier for a decoded source {@code attach_type} number. */
	public static Identifier original(int number) {
		if (number < 0) {
			throw new IllegalArgumentException("original attachment number must be >= 0, got " + number);
		}
		return G2xmc.id(ORIGINAL_PATH_PREFIX + number);
	}

	/**
	 * The source number for a canonical {@link #original(int)} identifier.
	 * Non-canonical spellings such as leading zeroes are not accepted, so the
	 * same source row has exactly one persisted identifier.
	 */
	public static OptionalInt originalNumber(Identifier id) {
		if (id == null || !id.getPath().startsWith(ORIGINAL_PATH_PREFIX)) {
			return OptionalInt.empty();
		}
		String digits = id.getPath().substring(ORIGINAL_PATH_PREFIX.length());
		if (digits.isEmpty()) {
			return OptionalInt.empty();
		}
		for (int i = 0; i < digits.length(); i++) {
			char c = digits.charAt(i);
			if (c < '0' || c > '9') {
				return OptionalInt.empty();
			}
		}
		try {
			int number = Integer.parseInt(digits);
			return original(number).equals(id) ? OptionalInt.of(number) : OptionalInt.empty();
		} catch (NumberFormatException ignored) {
			return OptionalInt.empty();
		}
	}

	/** True for a defined attachment or a canonical decoded-table reference. */
	public static boolean isValidReference(Identifier id) {
		return byId(id) != null;
	}
}
