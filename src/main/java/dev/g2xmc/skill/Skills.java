package dev.g2xmc.skill;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.SkillDefinition;

/**
 * Skill catalogue. Definitions come from {@code data/g2xmc/gameplay/skills.json}
 * via {@link GameplayData}; this class is only a thin runtime view that keeps
 * the original {@link Def} shape so HUD, commands, network payloads and
 * GameTests need no changes.
 *
 * <p>Cooldowns are in ticks. The richer fields (cost, power, max level, ...) live
 * in {@link SkillDefinition} and are accessible through {@link #definition(String)}.
 */
public final class Skills {
	public record Def(String id, String name, int cooldownTicks, String owner) {
	}

	private static final Map<String, Def> ALL = build();

	private Skills() {
	}

	private static Map<String, Def> build() {
		Map<String, Def> out = new LinkedHashMap<>();
		for (SkillDefinition def : GameplayData.skills().values()) {
			out.put(def.id(), new Def(def.id(), def.name(), def.cooldownTicks(), def.owner()));
		}
		return Collections.unmodifiableMap(out);
	}

	public static Def of(String id) {
		return ALL.get(id);
	}

	public static Map<String, Def> all() {
		return ALL;
	}

	/** Full definition (schema-aligned fields) for callers that need more than the legacy view. */
	public static SkillDefinition definition(String id) {
		return GameplayData.skill(id);
	}
}
