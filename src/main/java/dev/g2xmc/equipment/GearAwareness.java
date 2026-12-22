package dev.g2xmc.equipment;

import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.character.CharacterPassives;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import dev.g2xmc.talent.TalentModifiers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Minecraft adaptation of decoded equipment channels 33 (action noise) and
 * 34 (concealment). Worn gear and stat points are read through EffectiveStats
 * and GearChannels; inventory and held items are not inspected.
 *
 * <p>Noise is a signed change; positive concealment reduces detection range. The adaptation clamps the resulting factor to
 * [0.05, 1.0]: it cannot amplify noise or vision beyond the vanilla baseline
 * and cannot delete an event by producing a zero or negative multiplier.
 */
public final class GearAwareness {
	public static final int ACTION_NOISE_CHANNEL = 33;
	public static final int CONCEALMENT_CHANNEL = 34;
	public static final double MIN_FACTOR = 0.05;
	public static final double MAX_FACTOR = 1.0;

	private GearAwareness() {
	}

	/**
	 * Combines the attachment multiplier with worn equipment once. HURT is
	 * deliberately returned unchanged so the existing closed HURT rule stays
	 * closed; no later system scales the same event again.
	 */
	public static double noiseMultiplier(Player player, NoiseKind kind, double attachmentMultiplier) {
		if (kind == NoiseKind.HURT) {
			return attachmentMultiplier;
		}
		return attachmentMultiplier * noiseFactor(player, kind);
	}

	/** Worn channel 33 + stat noise factor for a player; non-server players use the baseline. */
	public static double noiseFactor(Player player) {
		return noiseFactor(player, null);
	}

	private static double noiseFactor(Player player, NoiseKind kind) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return 1.0;
		}
		CharacterState state = Profiles.get(serverPlayer).current();
		double gain = StatMath.channel(
				EffectiveStats.of(serverPlayer, state), StatChannel.NOISE_PERCENT)
				+ TalentModifiers.effect(state, "S_21noise_DEF_gain%");
		if (kind == NoiseKind.FIRE) gain += TalentModifiers.effect(state, "S_21_noise_gun_gain%");
		if (player.isShiftKeyDown()) gain += TalentModifiers.effect(state, "S_21_noise_crouch_gain%");
		gain -= CharacterPassives.actionNoiseReduction(player);
		return noiseFactor(gain);
	}

	/** Worn channel 34 factor for a visible target; non-players use the baseline. */
	public static double visionFactor(LivingEntity target) {
		if (!(target instanceof ServerPlayer serverPlayer)) {
			return 1.0;
		}
		return visionFactor(GearBonus.value(serverPlayer, CONCEALMENT_CHANNEL)
				+ TalentModifiers.effect(serverPlayer, "S_21_hide_gain%")
				+ CharacterPassives.concealmentGain(serverPlayer));
	}

	static double noiseFactor(double rawChannelValue) {
		return factor(rawChannelValue);
	}

	static double visionFactor(double rawChannelValue) {
		return factor(-rawChannelValue);
	}

	private static double factor(double rawChannelValue) {
		if (!Double.isFinite(rawChannelValue)) {
			return 1.0;
		}
		double factor = 1.0 + rawChannelValue;
		return Math.max(MIN_FACTOR, Math.min(MAX_FACTOR, factor));
	}
}
