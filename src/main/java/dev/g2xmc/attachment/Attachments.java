package dev.g2xmc.attachment;

import java.util.LinkedHashMap;
import java.util.Map;

import dev.g2xmc.G2xmc;
import net.minecraft.resources.Identifier;

/**
 * The attachment catalogue for the S4 slice: a static table, exactly like the
 * weapon/item definitions in {@code data/g2xmc/gameplay}, so adding an
 * attachment is one entry and not a code path.
 *
 * <p><b>Numbers (DECISIONS D89).</b> The decoded original tables carry no
 * attachment columns, so these are authored anchors, not decoded values:
 *
 * <ul>
 *   <li><b>suppressor</b> {@code noise_multiplier = 0.35} — the light pistol's
 *       noise of 1.0 puts a 11.2-block {@code NoiseBus} radius on the map, and a
 *       suppressed shot keeps 65% less of it (3.92 blocks). The report is not
 *       silenced to zero on purpose: S5 replaces the placeholder radius model
 *       with a real {@code NoiseModel}, and "a suppressor that emits nothing"
 *       would silently delete the event the model is supposed to see.</li>
 *   <li><b>scope</b> {@code ads_spread_multiplier = 0.60} — the light pistol's
 *       aimed cone of 1.05° becomes 0.63°. Only the aimed cone is scaled; the
 *       3.0° hip cone and every damage number stay where they were.</li>
 * </ul>
 *
 * <p>An attachment id that is not in this table is <em>not</em> a no-op: the
 * component codec rejects it ({@link WeaponAttachments}) and the effect lookup
 * ignores it, so a save written by a build with a removed attachment cannot
 * quietly grant its bonus.
 */
public final class Attachments {
	public static final Attachment SUPPRESSOR = new Attachment(G2xmc.id("suppressor"),
			AttachmentSlot.MUZZLE, 0.35, Attachment.MAX_MULTIPLIER);
	public static final Attachment SCOPE = new Attachment(G2xmc.id("scope"),
			AttachmentSlot.OPTIC, Attachment.MAX_MULTIPLIER, 0.60);

	private static final Map<Identifier, Attachment> BY_ID;

	static {
		Map<Identifier, Attachment> byId = new LinkedHashMap<>();
		for (Attachment attachment : new Attachment[] { SUPPRESSOR, SCOPE }) {
			byId.put(attachment.id(), attachment);
		}
		BY_ID = Map.copyOf(byId);
	}

	private Attachments() {
	}

	/** The definition for {@code id}, or {@code null} when this build does not know it. */
	public static Attachment byId(Identifier id) {
		return id == null ? null : BY_ID.get(id);
	}
}
