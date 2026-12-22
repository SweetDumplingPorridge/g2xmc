package dev.g2xmc.talent;

import java.util.LinkedHashMap;
import java.util.Map;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.equipment.ArmorPlates;
import net.minecraft.server.level.ServerPlayer;
import dev.g2xmc.stats.StatChannel;

/**
 * Maps decoded original talent gains onto the channels that the mod actually
 * consumes.
 *
 * <p>A route keeps percent and absolute effects separate when the original table
 * uses the same stat key for both units. Values are summed linearly and applied
 * once by the owning system; no consumer may separately multiply by a legacy
 * talent value.
 *
 * <p>Conditional actions use the original effect key at their call sites.
 * Script effects enter only through an explicit {@link TalentScriptChannel}.
 */
public final class TalentModifiers {
	/**
	 * A decoded key can have different channels for percent and absolute units.
	 * A {@code null} branch means that unit is not mapped.
	 */
	public record Route(StatChannel percent, StatChannel absolute) {
	}

	private static final Map<String, Route> ROUTES = Map.ofEntries(
			Map.entry("s01_movement_speed_gain",
					new Route(StatChannel.MOVEMENT_SPEED_PERCENT, null)),
			Map.entry("s12_shooting_range_gain",
					new Route(StatChannel.GUN_RANGE_PERCENT, null)),
			Map.entry("s13_melee_DMG_gain",
					new Route(StatChannel.MELEE_DAMAGE_PERCENT, null)),
			Map.entry("s12_shooting_DMG_gain",
					new Route(StatChannel.GUN_DAMAGE_PERCENT, null)),
			Map.entry("s11_shooting_spread_gain",
					new Route(StatChannel.GUN_SPREAD_PERCENT, null)),
			Map.entry("s11_shooting_recoil_gain",
					new Route(StatChannel.RECOIL_PERCENT, null)),
			Map.entry("s09_reloading_timer_gain",
					new Route(StatChannel.RELOAD_TIME_PERCENT, null)),
			Map.entry("s12_shooting_Crit_gain",
					new Route(StatChannel.GUN_CRIT_CHANCE_PERCENT, null)),
			Map.entry("s13_melee_Crit_gain",
					new Route(StatChannel.MELEE_CRIT_CHANCE_PERCENT, null)),
			Map.entry("S13_melee_anim_rate",
					new Route(StatChannel.ATTACK_SPEED_PERCENT, null)),
			Map.entry("S_18_skill_damage_gain",
					new Route(StatChannel.SKILL_DAMAGE_PERCENT, null)),
			Map.entry("S_18_U_skill_damage_gain",
					new Route(StatChannel.ULT_DAMAGE_PERCENT, null)),
			Map.entry("S_18_U_skill_CD_gain",
					new Route(StatChannel.ULT_COOLDOWN_PERCENT, null)),
			Map.entry("s08_dodge_gain",
					new Route(StatChannel.DODGE_CHANCE_PERCENT, null)),
			Map.entry("s03_HP_max_gain",
					new Route(StatChannel.MAX_HEALTH_PERCENT, StatChannel.MAX_HEALTH_FLAT)),
			Map.entry("s06_stamina_max_gain",
					new Route(StatChannel.STAMINA_MAX_PERCENT, null)),
			Map.entry("s06_stamina_cost_gain",
					new Route(StatChannel.STAMINA_COST_PERCENT, null)),
			Map.entry("s06_stamina_reset_gain",
					new Route(StatChannel.STAMINA_REGEN_PERCENT, null)),
			Map.entry("s06_stamina_reset_delay",
					new Route(null, StatChannel.STAMINA_RESET_DELAY_FLAT)),
			Map.entry("s05_shield_reset_delay_gain",
					new Route(null, StatChannel.SHIELD_RESET_DELAY_FLAT)),
			Map.entry("s07_resistence_gain",
					new Route(StatChannel.PAIN_MAX_PERCENT, StatChannel.PAIN_MAX_FLAT)));

	private TalentModifiers() {
	}

	/** Whether at least one unit of this decoded key has a real channel. */
	public static boolean isMapped(String statKey) {
		return ROUTES.containsKey(statKey);
	}

	/** Resolves the concrete channel for one decoded effect, or {@code null}. */
	public static StatChannel channelFor(TalentDefinition.Effect effect) {
		Route route = ROUTES.get(effect.stat());
		if (route == null) {
			return null;
		}
		if (effect.isPercent()) {
			return route.percent();
		}
		if ("value".equals(effect.unit()) || "absolute".equals(effect.unit())) {
			return route.absolute();
		}
		return null;
	}

	/** Decoded gains only; script-driven talents contribute nothing implicitly. */
	public static Map<StatChannel, Double> forCharacter(CharacterState state) {
		return forCharacter(state, TalentScriptChannel.NONE);
	}

	/** Decoded gains plus one explicitly supplied, verified script bridge. */
	public static Map<StatChannel, Double> forCharacter(CharacterState state,
			TalentScriptChannel scripts) {
		Map<StatChannel, Double> totals = new LinkedHashMap<>();
		for (Map.Entry<String, Integer> entry : state.talents.entrySet()) {
			int level = entry.getValue() == null ? 0 : entry.getValue();
			if (level <= 0) {
				continue;
			}
			TalentDefinition def = GameplayData.talent(entry.getKey());
			if (def == null) {
				continue;
			}
			for (TalentDefinition.Effect effect : def.effects()) {
				StatChannel channel = channelFor(effect);
				if (channel != null) {
					totals.merge(channel, scaledGain(effect, channel, Math.min(def.maxLevel(), level)), Double::sum);
				}
			}
		}
		if (scripts != null) {
			for (Map.Entry<StatChannel, Double> entry : scripts.bonuses(state).entrySet()) {
				double bonus = entry.getValue() == null ? 0.0 : entry.getValue();
				if (entry.getKey() != null && Double.isFinite(bonus) && bonus != 0.0) {
					totals.merge(entry.getKey(), bonus, Double::sum);
				}
			}
		}
		return Map.copyOf(totals);
	}

	// HP follows D46's VIT conversion, pain follows HP because its pool is
	// expressed in health units. Delay values already use seconds.
	private static double scaledGain(TalentDefinition.Effect effect, StatChannel channel, int level) {
		double raw = effect.atLevel(level);
		return switch (channel) {
			case MAX_HEALTH_FLAT, PAIN_MAX_FLAT -> raw * 20.0 / (282.0 * 5.0);
			default -> raw;
		};
	}

	/**
	 * Action-specific gains stay separate from unconditional attribute channels.
	 * Preserve the original key including its unit marker. The caller determines
	 * whether the action (e.g. a dodge, a crouched shot) is taking place.
	 */
	public static double effect(CharacterState state, String key) {
		return sum(state, null, key, null);
	}

	public static double effect(ServerPlayer player, String key) {
		return player == null ? 0 : sum(Profiles.get(player).current(), null, key, player);
	}

	public static double equippedValue(ServerPlayer player, CharacterState state, StatChannel channel) {
		return sum(state, channel, null, player);
	}

	private static double sum(CharacterState state, StatChannel channel, String key, ServerPlayer player) {
		double total = 0;
		for (var entry : state.talents.entrySet()) {
			if (entry.getValue() == null || entry.getValue() <= 0) continue;
			var def = GameplayData.talent(entry.getKey());
			if (def == null) continue;
			for (var effect : def.effects()) {
				if (key != null ? effect.key().equals(key) : channelFor(effect) == channel) {
					// Light and extreme armour require a worn plate, even for their trade-offs.
					if (player != null && (def.number() == 62 || def.number() == 73)
							&& !ArmorPlates.hasWorn(player)) continue;
					int level = Math.min(entry.getValue(), def.maxLevel());
					total += key != null ? effect.atLevel(level) : scaledGain(effect, channel, level);
				}
			}
		}
		return total;
	}

	/** Single-channel hot path avoids allocating a map per resource per tick. */
	public static double value(CharacterState state, StatChannel channel) {
		return sum(state, channel, null, null);
	}

	public static double value(CharacterState state, StatChannel channel,
			TalentScriptChannel scripts) {
		return forCharacter(state, scripts).getOrDefault(channel, 0.0);
	}

	/** Applies a relative bonus once: {@code base * (1 + bonus)}, never below zero. */
	public static double scale(double base, double bonus) {
		return Math.max(0.0, base * (1.0 + bonus));
	}

	/** Applies a relative bonus to a count, never below one. */
	public static int scaleCount(int base, double bonus) {
		return Math.max(1, (int) Math.round(base * (1.0 + bonus)));
	}
}
