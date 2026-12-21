package dev.g2xmc.skill;

import java.util.Map;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.equipment.EquipmentSetBonuses;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import dev.g2xmc.talent.TalentModifiers;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-side numeric channels for active skills.
 *
 * <p>The base damage constants are the existing Minecraft slice values used by
 * {@link SkillExecutor}. With no stat, talent or set bonus the damage and
 * cooldown are returned unchanged. The decoded character formulas are in
 * original-game units with no verified per-action mapping to these Minecraft
 * effects, so they are deliberately not substituted for these bases.
 *
 * <p>A {@link Modifiers} snapshot is resolved once per cast. The executor passes
 * that same snapshot to every target and to the cooldown write, so no channel is
 * summed or applied twice.
 */
public final class SkillChannels {
	/** Existing unmodified wind_blade damage. */
	public static final float BASE_WIND_BLADE_DAMAGE = 8.0f;
	/** Existing unmodified shield_bash damage. */
	public static final float BASE_SHIELD_BASH_DAMAGE = 6.0f;

	/** Decoded POW skill-cooldown floor: total reduction is capped at 80 percent. */
	public static final double MIN_COOLDOWN_MULTIPLIER = 0.2;
	/** Active skill cooldown bonuses cannot make a cooldown longer than its base. */
	public static final double MAX_COOLDOWN_MULTIPLIER = 1.0;

	public record Modifiers(double damageBonus, double cooldownBonus) {
		public Modifiers {
			damageBonus = Double.isFinite(damageBonus) ? damageBonus : 0.0;
			cooldownBonus = Double.isFinite(cooldownBonus) ? cooldownBonus : 0.0;
		}

		/** Applies the damage channel once to the unmodified action base. */
		public float damage(float baseDamage) {
			if (baseDamage <= 0.0f) {
				return 0.0f;
			}
			double configuredCap = GameplayData.statRules().graduationTargets().skillDamageMultiplier();
			double cap = Math.max(1.0, configuredCap);
			double multiplier = clamp(1.0 + damageBonus, 0.0, cap);
			return (float) (baseDamage * multiplier);
		}

		/** Applies the cooldown channel once and returns at least one tick. */
		public int cooldownTicks(int baseCooldownTicks) {
			if (baseCooldownTicks <= 0) {
				return 0;
			}
			double multiplier = clamp(1.0 + cooldownBonus,
					MIN_COOLDOWN_MULTIPLIER, MAX_COOLDOWN_MULTIPLIER);
			long rounded = Math.round(baseCooldownTicks * multiplier);
			return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, rounded));
		}
	}

	private SkillChannels() {
	}

	/** Resolves all channel sources once for a single server-authoritative cast. */
	public static Modifiers of(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		Map<String, Integer> stats = EffectiveStats.of(player, state);
		Map<StatChannel, Double> setBonuses = EquipmentSetBonuses.active(player);
		return new Modifiers(
				channel(stats, state, setBonuses, StatChannel.SKILL_DAMAGE_PERCENT),
				channel(stats, state, setBonuses, StatChannel.SKILL_COOLDOWN_PERCENT));
	}

	private static double channel(Map<String, Integer> stats, CharacterState state,
			Map<StatChannel, Double> setBonuses, StatChannel channel) {
		double total = StatMath.channel(stats, channel)
				+ TalentModifiers.value(state, channel)
				+ setBonuses.getOrDefault(channel, 0.0);
		return Double.isFinite(total) ? total : 0.0;
	}

	private static double clamp(double value, double minimum, double maximum) {
		return Math.max(minimum, Math.min(maximum, value));
	}
}
