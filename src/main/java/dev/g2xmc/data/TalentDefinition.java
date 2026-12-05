package dev.g2xmc.data;

import java.util.List;

/**
 * One talent node from {@code talents.json}.
 *
 * <p>Structure, cost and the numeric gains are decoded from the original
 * {@code table_spell_data} (see {@code tools/gameplay/decoded/TALENTS-REPORT.md}).
 * A row whose effect lives in blueprint bytecode carries
 * {@link #scriptDriven()} and an empty {@link #effects()} list rather than a
 * fabricated number.
 */
public record TalentDefinition(
		String id,
		int number,
		String name,
		String description,
		String category,
		int layer,
		int maxLevel,
		int costPerLevel,
		Prerequisite prerequisite,
		boolean scriptDriven,
		List<Effect> effects) {

	/**
	 * Another talent that must already be at {@code level} before this one opens.
	 *
	 * <p>Decoded from {@code spell_need_spell} (6 rows in the original table all
	 * require their base talent at level 3).
	 */
	public record Prerequisite(String talentId, int level) {
	}

	/**
	 * One decoded stat gain.
	 *
	 * @param key       the original {@code spell_gain_type_Enum} display key, kept
	 *                  verbatim so the provenance is unambiguous
	 * @param stat      the key without its trailing {@code %}
	 * @param unit      {@code percent} when the original key ended in {@code %}
	 * @param perLevel  gain per talent level; a negative value is a reduction
	 */
	public record Effect(String key, String stat, String unit, double perLevel) {
		public boolean isPercent() {
			return "percent".equals(unit);
		}

		/** Total bonus at {@code level} levels (value_per_level x level). */
		public double atLevel(int level) {
			return perLevel * level;
		}
	}

	public boolean hasDecodedEffects() {
		return !effects.isEmpty();
	}

	public boolean requiresTalent() {
		return prerequisite != null;
	}
}
