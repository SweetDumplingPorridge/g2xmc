package dev.g2xmc.skill;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.g2xmc.data.CharacterActions;
import dev.g2xmc.data.CharacterDefinition;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.SkillDefinition;

/** Runtime actions. Every action resolves directly to its {@code skills.json} row. */
public final class Skills {
	public record Def(String id, String name, int cooldownTicks, String owner) {
	}

	private static final Map<String, Def> ALL = build();

	private Skills() {
	}

	private static Map<String, Def> build() {
		Map<String, Def> out = new LinkedHashMap<>();
		for (CharacterActions.CharacterEntry character : CharacterActions.current().characters()) {
			CharacterDefinition definition = GameplayData.character(character.id());
			if (definition == null) {
				throw new IllegalStateException("character " + character.id()
						+ " is missing from characters.json");
			}
			if (!definition.passive().equals(character.passive().id())) {
				throw new IllegalStateException("character " + character.id() + " passive drift: "
						+ definition.passive() + " vs " + character.passive().id());
			}
			List<String> expectedOrder = character.actions().stream()
					.map(CharacterActions.Action::id)
					.toList();
			if (!definition.skills().equals(expectedOrder)) {
				throw new IllegalStateException("character " + character.id()
						+ " skills must match CharacterActions order " + expectedOrder
						+ ", got " + definition.skills());
			}
			for (CharacterActions.Action action : character.actions()) {
				SkillDefinition skill = GameplayData.skill(action.effect());
				if (skill == null) {
					throw new IllegalStateException("action " + action.id()
							+ " references unknown skill " + action.effect());
				}
				if (!skill.id().equals(action.id())) {
					throw new IllegalStateException("action " + action.id()
							+ " effect must be its own skill id, got " + skill.id());
				}
				if (!skill.owner().equals(character.id())) {
					throw new IllegalStateException("skill " + action.id() + " is owned by "
							+ skill.owner() + ", not " + character.id());
				}
				if (skill.cooldownTicks() != action.cooldownTicks()) {
					throw new IllegalStateException("skill " + action.id() + " cooldown drift: "
							+ skill.cooldownTicks() + " vs " + action.cooldownTicks());
				}
				if (!skill.name().equals(action.name())) {
					throw new IllegalStateException("skill " + action.id() + " name drift: "
							+ skill.name() + " vs " + action.name());
				}
				out.put(action.id(), new Def(action.id(), skill.name(), skill.cooldownTicks(), character.id()));
			}
		}
		if (out.size() != GameplayData.skills().size()) {
			throw new IllegalStateException("skills.json declares skills not owned by any CharacterActions entry");
		}
		return Collections.unmodifiableMap(out);
	}

	public static Def of(String id) {
		return ALL.get(id);
	}

	public static Map<String, Def> all() {
		return ALL;
	}

	/** Full definition (schema-aligned fields) for callers that need more than the runtime view. */
	public static SkillDefinition definition(String id) {
		if (CharacterActions.current().action(id) == null) {
			return null;
		}
		return GameplayData.skill(id);
	}
}
