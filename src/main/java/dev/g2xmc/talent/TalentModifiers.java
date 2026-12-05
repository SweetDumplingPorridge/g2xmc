package dev.g2xmc.talent;

import java.util.LinkedHashMap;
import java.util.Map;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.player.CharacterState;

/**
 * Aggregates a character's talent effects into the handful of channels this mod
 * actually has.
 *
 * <p>The original table has 63 distinct stat keys, but most describe G2 systems
 * Minecraft does not have (shield, stamina, recoil, loot rate, hiding). Mapping
 * those onto a vanilla attribute would be an invented mechanic, so
 * {@link #SUPPORTED} lists only the keys with a faithful channel. Everything else
 * stays decoded data that the talent screen displays; it applies nothing.
 *
 * <p>Percentages are summed linearly and applied once (design rule: add all
 * modifiers, then clamp), never multiplied together.
 */
public final class TalentModifiers {
	/** Original effect key -> the channel it feeds. */
	public enum Channel {
		/** ADD_MULTIPLIED_TOTAL on MOVEMENT_SPEED. */
		MOVEMENT_SPEED,
		/** Multiplier on melee ATTACK_DAMAGE. */
		MELEE_DAMAGE,
		/** Multiplier on gun damage. */
		GUN_DAMAGE,
		/** Multiplier on the gun's spread cone. */
		GUN_SPREAD,
		/** Multiplier on reload duration. */
		RELOAD_TIME
	}

	/**
	 * Only these keys map to a real channel; the value is the channel.
	 *
	 * <p>{@code S19_ammo_max_gain} is deliberately absent: magazine capacity is
	 * baked into the item component and read by the HUD without a player context,
	 * so applying it needs a client-sync change first. It stays decoded data.
	 */
	private static final Map<String, Channel> SUPPORTED = Map.of(
			"s01_movement_speed_gain", Channel.MOVEMENT_SPEED,
			"s13_melee_DMG_gain", Channel.MELEE_DAMAGE,
			"s12_shooting_DMG_gain", Channel.GUN_DAMAGE,
			"s11_shooting_spread_gain", Channel.GUN_SPREAD,
			"s09_reloading_timer_gain", Channel.RELOAD_TIME);

	private TalentModifiers() {
	}

	/** Whether a decoded key feeds a real channel in this mod. */
	public static boolean isSupported(String statKey) {
		return SUPPORTED.containsKey(statKey);
	}

	/**
	 * Sums every supported talent effect for the given character.
	 *
	 * @return channel -> summed relative bonus (0.05 = +5%); channels that no
	 *         talent touches are absent
	 */
	public static Map<Channel, Double> forCharacter(CharacterState state) {
		Map<Channel, Double> totals = new LinkedHashMap<>();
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
				Channel channel = SUPPORTED.get(effect.stat());
				if (channel == null) {
					continue;
				}
				totals.merge(channel, effect.atLevel(level), Double::sum);
			}
		}
		return Map.copyOf(totals);
	}

	public static double value(CharacterState state, Channel channel) {
		return forCharacter(state).getOrDefault(channel, 0.0);
	}

	/**
	 * Applies a relative bonus to a base number: {@code base * (1 + bonus)}.
	 * Clamped so a stack of reductions cannot turn a value negative or zero.
	 */
	public static double scale(double base, double bonus) {
		return Math.max(0.0, base * (1.0 + bonus));
	}

	/** Applies a relative bonus to an integer count, never below 1. */
	public static int scaleCount(int base, double bonus) {
		return Math.max(1, (int) Math.round(base * (1.0 + bonus)));
	}
}
