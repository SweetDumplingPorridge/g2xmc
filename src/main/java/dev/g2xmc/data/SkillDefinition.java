package dev.g2xmc.data;

/**
 * One skill definition. Only {@code id/name/owner/cooldownTicks} are consumed by
 * the current runtime; the remaining fields mirror the original
 * {@code table_spell_data} schema so the data stays aligned with G2 while the
 * deeper progression system is still out of scope.
 */
public record SkillDefinition(
		String id,
		String name,
		String owner,
		int cooldownTicks,
		int cost,
		double power,
		int maxLevel,
		double gainPerLevel,
		int unlockLevel,
		int skillPointCost,
		String sourceAsset) {
}
