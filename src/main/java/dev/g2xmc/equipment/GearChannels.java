package dev.g2xmc.equipment;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import dev.g2xmc.stats.StatChannel;

/**
 * Converts the 55 decoded equipment affix channels into existing stat channels.
 *
 * <p>The source order is the row order of
 * {@code tools/gameplay/decoded/equipment_affixes.json}. Only channels with an
 * equivalent unit and direction are returned; all other raw channels are left
 * untouched for the caller to route to their own systems.
 *
 * <p>Percentages are already fractions in the decoded table and are copied
 * without multiplying by 0.01. Signed ranges are preserved: for example the
 * decoded spread, recoil, noise, stamina-cost and pain-decay-delay windows are
 * already negative, so they are not negated again. Only reload speed is
 * converted from "speed" to the existing time channel, which reverses its sign.
 *
 * <p>Flat scaling follows the current D46/D47 values rather than the superseded
 * HP/resistance lines of design section 7.1: at 282 points the current stats
 * give +20 maximum health and +100 stamina from VIT (+5 of each in the source),
 * and +40 shield from INT (+3 in the source).
 */
public final class GearChannels {
	public static final int MIN_RAW_CHANNEL = 1;
	public static final int MAX_RAW_CHANNEL = 55;

	private static final double MAX_HEALTH_SCALE = 20.0 / (282.0 * 5.0);
	private static final double STAMINA_SCALE = 100.0 / (282.0 * 5.0);
	public static final double SHIELD_SCALE = 40.0 / (282.0 * 3.0);

	private GearChannels() {
	}

	private record Target(StatChannel channel, double factor) {
	}

	private record Rule(int rawChannel, List<Target> targets) {
		private Rule {
			targets = List.copyOf(targets);
		}

		private void apply(EnumMap<StatChannel, Double> out, double rawValue) {
			for (Target target : targets) {
				double converted = rawValue * target.factor();
				if (!Double.isFinite(converted)) {
					throw new IllegalArgumentException(
							"raw channel " + rawChannel + " overflowed while converting " + rawValue);
				}
				if (converted == 0.0) {
					converted = 0.0;
				}
				double sum = out.getOrDefault(target.channel(), 0.0) + converted;
				if (!Double.isFinite(sum)) {
					throw new IllegalArgumentException(
							"channel " + target.channel() + " overflowed while adding "
									+ converted);
				}
				out.put(target.channel(), sum);
			}
		}
	}

	/**
	 * All 55 decoded rows in file order. A rule with no targets is deliberately
	 * unmapped and will be left for another system.
	 */
	private static final List<Rule> RULES = List.of(
			raw(1, StatChannel.GUN_DAMAGE_PERCENT),
			none(2),
			none(3),
			raw(4, StatChannel.GUN_SPREAD_PERCENT),
			inverted(5, StatChannel.RELOAD_TIME_PERCENT),
			raw(6, StatChannel.SWAP_SPEED_PERCENT),
			raw(7, StatChannel.RECOIL_PERCENT),
			none(8),
			none(9),
			raw(10, StatChannel.MELEE_DAMAGE_PERCENT),
			raw(11, StatChannel.ATTACK_SPEED_PERCENT),
			raw(12, StatChannel.SKILL_DAMAGE_PERCENT),
			multi(13,
					target(StatChannel.GUN_CRIT_CHANCE_PERCENT, 1.0),
					target(StatChannel.MELEE_CRIT_CHANCE_PERCENT, 1.0)),
			raw(14, StatChannel.CRIT_DAMAGE_PERCENT),
			scaled(15, StatChannel.SHIELD_FLAT, SHIELD_SCALE),
			raw(16, StatChannel.SHIELD_CAPACITY_PERCENT),
			raw(17, StatChannel.SHIELD_RESET_DELAY_SECONDS),
			scaled(18, StatChannel.SHIELD_ANGLE_DEGREES, 2.0),
			none(19),
			none(20),
			none(21),
			scaled(22, StatChannel.MAX_HEALTH_FLAT, MAX_HEALTH_SCALE),
			none(23),
			none(24),
			none(25),
			none(26),
			none(27),
			none(28),
			none(29),
			none(30),
			raw(31, StatChannel.DODGE_CHANCE_PERCENT),
			none(32),
			raw(33, StatChannel.NOISE_PERCENT),
			none(34),
			scaled(35, StatChannel.STAMINA_MAX_FLAT, STAMINA_SCALE),
			none(36),
			none(37),
			none(38),
			raw(39, StatChannel.STAMINA_COST_PERCENT),
			none(40),
			none(41),
			raw(42, StatChannel.PAIN_DECAY_DELAY_PERCENT),
			raw(43, StatChannel.MOVEMENT_SPEED_PERCENT),
			raw(44, StatChannel.SKILL_COOLDOWN_PERCENT),
			raw(45, StatChannel.ULT_COOLDOWN_PERCENT),
			none(46),
			none(47),
			none(48),
			raw(49, StatChannel.BACKPACK_SLOTS_FLAT),
			none(50),
			none(51),
			none(52),
			none(53),
			none(54),
			none(55));

	private static final Map<Integer, Rule> BY_RAW_CHANNEL = indexRules();

	private static Map<Integer, Rule> indexRules() {
		if (RULES.size() != MAX_RAW_CHANNEL) {
			throw new IllegalStateException(
					"expected " + MAX_RAW_CHANNEL + " affix rules, found " + RULES.size());
		}
		Map<Integer, Rule> indexed = new LinkedHashMap<>();
		for (int index = 0; index < RULES.size(); index++) {
			Rule rule = RULES.get(index);
			int expected = MIN_RAW_CHANNEL + index;
			if (rule.rawChannel() != expected) {
				throw new IllegalStateException(
						"affix rules must stay in decoded order: expected " + expected
								+ ", found " + rule.rawChannel());
			}
			indexed.put(expected, rule);
		}
		return Collections.unmodifiableMap(indexed);
	}

	/**
	 * Maps a subset of raw channels 1..55 to existing stat channels.
	 *
	 * <p>The input is not modified. Unmapped channels are omitted from the
	 * result; their original values remain in {@code raw} for the caller.
	 * Values are never clamped, so negative decoded windows stay negative unless
	 * the target channel itself represents the inverse quantity.
	 *
	 * @param raw raw channel id to decoded value
	 * @return an unmodifiable map containing only converted target channels
	 * @throws IllegalArgumentException if a channel id is outside 1..55 or a
	 *                                  value is not finite
	 */
	public static Map<StatChannel, Double> mapped(Map<Integer, Double> raw) {
		Objects.requireNonNull(raw, "raw");
		EnumMap<StatChannel, Double> out = new EnumMap<>(StatChannel.class);
		for (Map.Entry<Integer, Double> entry : raw.entrySet()) {
			Integer channel = entry.getKey();
			if (channel == null) {
				throw new IllegalArgumentException("raw channel id must not be null");
			}
			Rule rule = BY_RAW_CHANNEL.get(channel);
			if (rule == null) {
				throw new IllegalArgumentException(
						"raw channel must be in [" + MIN_RAW_CHANNEL + ", " + MAX_RAW_CHANNEL
								+ "], was " + channel);
			}
			Double value = entry.getValue();
			if (value == null || !Double.isFinite(value)) {
				throw new IllegalArgumentException(
						"raw channel " + channel + " must have a finite value, was " + value);
			}
			rule.apply(out, value);
		}
		return Collections.unmodifiableMap(out);
	}

	private static Rule none(int rawChannel) {
		return new Rule(rawChannel, List.of());
	}

	private static Rule raw(int rawChannel, StatChannel channel) {
		return scaled(rawChannel, channel, 1.0);
	}

	private static Rule inverted(int rawChannel, StatChannel channel) {
		return scaled(rawChannel, channel, -1.0);
	}

	private static Rule scaled(int rawChannel, StatChannel channel, double factor) {
		return multi(rawChannel, target(channel, factor));
	}

	private static Rule multi(int rawChannel, Target... targets) {
		return new Rule(rawChannel, List.of(targets));
	}

	private static Target target(StatChannel channel, double factor) {
		return new Target(channel, factor);
	}
}
