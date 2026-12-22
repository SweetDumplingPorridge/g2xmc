package dev.g2xmc.data;

/**
 * One skill definition. Every character action resolves directly to a skill row:
 * {@code id/name/owner/cooldownTicks} drive the runtime, {@code description}
 * carries the plan text, and the remaining fields mirror the original
 * {@code table_spell_data} schema.
 */
public record SkillDefinition(
		String id,
		String name,
		String description,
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
