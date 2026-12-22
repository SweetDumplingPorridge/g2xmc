package dev.g2xmc.stats;

/**
 * The channels a stat point (or an equipment affix) can feed.
 *
 * <p>Closed enum on purpose: {@code stats.json} may only reference these names,
 * so a typo fails at startup instead of silently doing nothing.
 */
public enum StatChannel {
	// ---- offence ----
	MELEE_DAMAGE_PERCENT,
	GUN_DAMAGE_PERCENT,
	SKILL_DAMAGE_PERCENT,
	GUN_SPREAD_PERCENT,
	RECOIL_PERCENT,
	GUN_CRIT_CHANCE_PERCENT,
	MELEE_CRIT_CHANCE_PERCENT,
	CRIT_DAMAGE_PERCENT,

	// ---- defence ----
	MAX_HEALTH_FLAT,
	MAX_HEALTH_PERCENT,
	STAMINA_REGEN_PERCENT,
	ARMOR_FLAT,
	SHIELD_FLAT,
	SHIELD_CAPACITY_PERCENT,
	DODGE_CHANCE_PERCENT,
	SHIELD_RESET_DELAY_PERCENT,
	SHIELD_RESET_DELAY_FLAT,
	SHIELD_RESET_DELAY_SECONDS,
	SHIELD_ANGLE_DEGREES,

	// ---- stamina ----
	STAMINA_MAX_FLAT,
	STAMINA_MAX_PERCENT,
	STAMINA_RESET_DELAY_FLAT,
	STAMINA_COST_PERCENT,
	STAMINA_RESET_FLAT,
	STAMINA_RESET_DELAY_PERCENT,

	// ---- pain tolerance ----
	PAIN_MAX_FLAT,
	PAIN_MAX_PERCENT,
	PAIN_REDUCTION_PERCENT,
	PAIN_DECAY_DELAY_PERCENT,

	// ---- handling / agility ----
	MOVEMENT_SPEED_PERCENT,
	GUN_RANGE_PERCENT,
	ATTACK_SPEED_PERCENT,
	RELOAD_TIME_PERCENT,
	ROLL_COOLDOWN_PERCENT,
	SWAP_SPEED_PERCENT,
	NOISE_PERCENT,
	SKILL_COOLDOWN_PERCENT,
	ULT_DAMAGE_PERCENT,
	ULT_COOLDOWN_PERCENT,

	// ---- inventory ----
	BACKPACK_SLOTS_FLAT;

	/**
	 * Parses a channel name from data; throws so a typo fails fast.
	 *
	 * <p>Case-insensitive because {@code stats.json} uses readable
	 * {@code lower_snake_case} while the enum stays upper-case.
	 */
	public static StatChannel of(String name) {
		String normalized = name.toUpperCase(java.util.Locale.ROOT);
		for (StatChannel channel : values()) {
			if (channel.name().equals(normalized)) {
				return channel;
			}
		}
		throw new IllegalArgumentException("unknown stat channel '" + name + "'");
	}
}
