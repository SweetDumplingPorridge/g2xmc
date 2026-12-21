package dev.g2xmc.skill;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import dev.g2xmc.data.CharacterActions;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.SkillDefinition;

/** Runtime actions. Each action inherits the point cost of its effect template. */
public final class Skills {
	public record Def(String id, String name, int cooldownTicks, String owner) {
	}

	private static final Map<String, Def> ALL = build();

	private Skills() {
	}

	private static Map<String, Def> build() {
		Map<String, Def> out = new LinkedHashMap<>();
		for (var character : CharacterActions.current().characters()) {
			for (var action : character.actions()) {
				SkillDefinition template = GameplayData.skill(action.effect());
				if (template == null) {
					// CharacterActions.EFFECT_IDS is a hand-written set; nothing else
					// checks it against skills.json. Without this, an action naming an
					// undefined effect still starts the server and then NPEs inside
					// definition() when unlock() reads the point cost.
					throw new IllegalStateException("action " + action.id()
							+ " references unknown effect template " + action.effect());
				}
				SkillDefinition legacy = GameplayData.skill(action.id());
				if (legacy != null && (!legacy.owner().equals(character.id())
						|| legacy.cooldownTicks() != action.cooldownTicks())) {
					throw new IllegalStateException("legacy skill drift: " + action.id());
				}
				String name = legacy == null ? action.name() : legacy.name();
				out.put(action.id(), new Def(action.id(), name, action.cooldownTicks(), character.id()));
			}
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
		var action = CharacterActions.current().action(id);
		if (action == null) {
			return null;
		}
		SkillDefinition template = GameplayData.skill(action.effect());
		if (template == null) {
			return null;
		}
		if (action.id().equals(action.effect())) {
			return template;
		}
		Def def = of(id);
		if (def == null) {
			return null;
		}
		return new SkillDefinition(id, def.name(), def.owner(), def.cooldownTicks(), template.cost(),
				template.power(), template.maxLevel(), template.gainPerLevel(), template.unlockLevel(),
				template.skillPointCost(), action.sourceAssets().isEmpty() ? "" : action.sourceAssets().getFirst());
	}
}
