package dev.g2xmc.talent;

import java.util.Map;

import dev.g2xmc.player.CharacterState;
import dev.g2xmc.stats.StatChannel;

/**
 * Extension point for talents whose numeric effect exists only in scripts.
 *
 * <p>The decoded table does not contain those values, so the default is empty.
 * A future script bridge can translate its own verified state into channel
 * bonuses and pass itself explicitly to {@link TalentModifiers}. Nothing is
 * registered globally, which keeps the result server-authoritative and makes
 * double application visible at the call site.
 */
@FunctionalInterface
public interface TalentScriptChannel {
	TalentScriptChannel NONE = state -> Map.of();

	/** Bonuses are relative fractions for percent channels and native units for flat channels. */
	Map<StatChannel, Double> bonuses(CharacterState state);
}
