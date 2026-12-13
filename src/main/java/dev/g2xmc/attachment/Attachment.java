package dev.g2xmc.attachment;

import net.minecraft.resources.Identifier;

/**
 * One attachment definition: what it is, where it fits, and the two multipliers
 * it contributes.
 *
 * <p>The numbers are <b>multipliers</b> on the weapon's own values, never
 * absolute numbers, so an attachment cannot silently rebalance a gun it was
 * tuned for. Both are in {@code (0, 1]}: an attachment in this slice may reduce
 * a value or leave it alone, never increase it. That is what keeps the
 * "no attachment means the old behaviour" invariant checkable — see
 * {@code DECISIONS D89}.
 *
 * <p>Both knobs are accepted for every attachment because a future definition
 * may touch both (a suppressor that also steadies the aim); what actually
 * applies is decided by {@link AttachmentSlot} at the call site:
 * {@link WeaponAttachments#noiseMultiplier()} only reads the muzzle,
 * {@link WeaponAttachments#adsSpreadMultiplier()} only reads the optic. Neither
 * ever touches damage, range, armour piercing or the hip cone.
 *
 * @param id                  stable id, stored in the component
 * @param slot                the only slot this attachment fits
 * @param noiseMultiplier     factor on the shot's {@code NoiseBus} loudness
 * @param adsSpreadMultiplier factor on the aimed (ADS) cone half-angle
 */
public record Attachment(Identifier id, AttachmentSlot slot, double noiseMultiplier, double adsSpreadMultiplier) {
	/** A multiplier of 1.0 means "no change"; anything above that is not allowed. */
	public static final double MAX_MULTIPLIER = 1.0;

	public Attachment {
		if (id == null || slot == null) {
			throw new IllegalArgumentException("an attachment needs an id and a slot");
		}
		checkMultiplier(id, "noise_multiplier", noiseMultiplier);
		checkMultiplier(id, "ads_spread_multiplier", adsSpreadMultiplier);
	}

	private static void checkMultiplier(Identifier id, String field, double value) {
		if (!(value > 0.0 && value <= MAX_MULTIPLIER)) {
			throw new IllegalArgumentException("attachment " + id + " has " + field + "=" + value
					+ ", which is outside (0, " + MAX_MULTIPLIER + "]: an attachment may not make a gun"
					+ " louder, wider or free");
		}
	}
}
