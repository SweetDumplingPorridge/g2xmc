package dev.g2xmc.character;

import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.KitTools;
import dev.g2xmc.skill.TenKit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/**
 * Runtime-only racial passives that are not attribute modifiers: Nue's noise,
 * concealment and light exposure, Tenshi's item drop rate, and the immunity
 * ticks for Momiji and Reisen.
 *
 * <p>Night open-air stamina regeneration stays with the caller, as do the
 * active/ultimate kits. The main controller calls {@link #tick(Player)} once
 * per server tick for each online player.
 */
public final class CharacterPassives {
	public static final String NUE = "nue";
	public static final String MMJ = "mmj";
	public static final String RES = "res";
	public static final String TEN = "ten";

	/** Below this fraction of max health Reisen ignores the injury debuff. */
	public static final double LOW_HEALTH_FRACTION = 0.5;

	private CharacterPassives() {
	}

	/** Nue action-noise reduction as a positive fraction; other characters return 0. */
	public static double actionNoiseReduction(Player player) {
		return active(player, NUE)
				? nonNegative(KitTools.tune("nue.passive.noise_reduction", 0.10)) : 0.0;
	}

	/** Nue concealment bonus as a positive fraction; other characters return 0. */
	public static double concealmentGain(Player player) {
		return active(player, NUE)
				? nonNegative(KitTools.tune("nue.passive.concealment_gain", 0.40)) : 0.0;
	}

	/** Multiplier for light-only exposure; 0 means light cannot directly expose Nue. */
	public static double lightExposureMultiplier(Player player) {
		return active(player, NUE) ? 0.0 : 1.0;
	}

	/** Tenshi item-drop rate bonus as a positive fraction; other characters return 0. */
	public static double itemDropGain(Player player) {
		if (!active(player, TEN) || !(player instanceof ServerPlayer serverPlayer)) {
			return 0.0;
		}
		double multiplier = TenKit.lootRateMultiplier(serverPlayer);
		return Double.isFinite(multiplier) ? Math.max(0.0, multiplier - 1.0) : 0.0;
	}

	/** Whether a negative darkness effect must be skipped for this player. */
	public static boolean immuneToDarkness(Player player) {
		return active(player, MMJ);
	}

	/** Whether a low-health negative effect must be skipped for this player. */
	public static boolean immuneToLowHealthDebuff(Player player) {
		return active(player, RES) || player instanceof ServerPlayer server
				&& dev.g2xmc.talent.TalentActions.desperate(server);
	}

	/**
	 * Keeps the racial immunities on an online server player. Momiji's vanilla
	 * Darkness is removed outright. Reisen's low-health injury debuffs are
	 * adapted to Weakness, Slowness and Blindness while below half health.
	 */
	public static void tick(Player player) {
		if (!(player instanceof ServerPlayer) || !player.isAlive() || player.isSpectator()) {
			return;
		}
		if (immuneToDarkness(player) && player.hasEffect(MobEffects.DARKNESS)) {
			player.removeEffect(MobEffects.DARKNESS);
		}
		if (immuneToLowHealthDebuff(player)
				&& player.getHealth() < player.getMaxHealth() * LOW_HEALTH_FRACTION) {
			if (player.hasEffect(MobEffects.WEAKNESS)) {
				player.removeEffect(MobEffects.WEAKNESS);
			}
			if (player.hasEffect(MobEffects.SLOWNESS)) {
				player.removeEffect(MobEffects.SLOWNESS);
			}
			if (player.hasEffect(MobEffects.BLINDNESS)) {
				player.removeEffect(MobEffects.BLINDNESS);
			}
		}
	}

	private static boolean active(Player player, String characterId) {
		return player != null && characterId.equals(Profiles.get(player).active);
	}

	private static double nonNegative(double value) {
		return Double.isFinite(value) ? Math.max(0.0, value) : 0.0;
	}
}
