package dev.g2xmc.data;

import java.util.List;

/**
 * One playable character definition.
 *
 * <p>Values are only those with a decoded source. The original game ships six
 * characters (`aya/mmj/nue/res/ten/yuk`); the per-character skill damage
 * formulas are decoded for four of them and explicitly UNKNOWN for
 * {@code ten}/{@code yuk} (see {@code 详细设计-属性与装备-v0.1.md} §2.2). Those
 * two keep {@code formula == null} instead of inventing a number — the code then
 * falls back to the documented generic formula.
 *
 * @param passive       passive implementation id (for example {@code aya_passive})
 * @param skills        active/ultimate skill ids in slot order, resolved from {@code skills.json}
 * @param sidearm       weapon definition ids the sidearm slot accepts for this character
 * @param sourceAssets  original blueprint assets, for provenance only
 * @param skillDamage   decoded skill-damage formula, or {@code null} when UNKNOWN
 */
public record CharacterDefinition(
		String id,
		String display,
		String passive,
		List<String> skills,
		List<String> sidearm,
		List<String> sourceAssets,
		SkillDamage skillDamage) {

	/**
	 * Decoded per-character skill damage formula.
	 *
	 * @param base     flat part
	 * @param perPoint multiplier applied to the summed stats
	 * @param stats    stat keys that feed the formula, in order
	 * @param generic  {@code true} for the documented "generic" fallback formulas
	 *                 used by characters whose own formula is UNKNOWN
	 */
	public record SkillDamage(double base, double perPoint, List<String> stats, boolean generic) {
		public double evaluate(CharacterDefinition.StatLookup stats) {
			double sum = 0;
			for (String key : this.stats) {
				sum += stats.stat(key);
			}
			return this.base + this.perPoint * sum;
		}
	}

	/** Minimal view over per-character stats so the formula is unit-testable. */
	public interface StatLookup {
		int stat(String key);
	}

	/** Q/G scaling is known for TenKit and YukKit even though their damage tables use generic fallbacks. */
	public List<String> primaryStats() {
		return switch (id) {
			case "ten" -> List.of("str", "int");
			case "yuk" -> List.of("vit", "pow");
			default -> skillDamageKnown() ? skillDamage.stats() : List.of();
		};
	}

	public boolean skillDamageKnown() {
		return skillDamage != null && !skillDamage.generic();
	}
}
