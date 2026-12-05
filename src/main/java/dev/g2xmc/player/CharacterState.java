package dev.g2xmc.player;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Per-character progression, mirroring the original {@code GG_save_D} layout
 * ({@code LV_current_<CHAR>}, {@code Spell_map_save_data_<CHAR>}, ...).
 *
 * <p>Unlike the original, every character is persisted even when not active, so
 * switching characters never loses progress.
 */
public final class CharacterState {
	public int level = 1;
	public double exp;
	public int skillPoints;
	public int statePoints;
	public final Map<String, Integer> stats = new HashMap<>();
	/** Active-skill levels (R/V slots). */
	public final Map<String, Integer> skills = new HashMap<>();
	/**
	 * Talent-tree levels, keyed by talent id, kept separate from {@link #skills}:
	 * the design has two independent point pools (talent points vs skill unlocks),
	 * and merging them would make a talent spend look like a skill unlock.
	 */
	public final Map<String, Integer> talents = new HashMap<>();

	public static final Codec<CharacterState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("level", 1).forGetter(s -> s.level),
			Codec.DOUBLE.optionalFieldOf("exp", 0.0).forGetter(s -> s.exp),
			Codec.INT.optionalFieldOf("skill_points", 0).forGetter(s -> s.skillPoints),
			Codec.INT.optionalFieldOf("state_points", 0).forGetter(s -> s.statePoints),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("stats", Map.of()).forGetter(s -> s.stats),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("skills", Map.of()).forGetter(s -> s.skills),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("talents", Map.of()).forGetter(s -> s.talents)
	).apply(instance, CharacterState::fromCodec));

	private static CharacterState fromCodec(int level, double exp, int skillPoints, int statePoints,
			Map<String, Integer> stats, Map<String, Integer> skills, Map<String, Integer> talents) {
		CharacterState state = new CharacterState();
		state.level = level;
		state.exp = exp;
		state.skillPoints = skillPoints;
		state.statePoints = statePoints;
		state.stats.putAll(stats);
		state.skills.putAll(skills);
		state.talents.putAll(talents);
		return state;
	}

	public int stat(String key) {
		return stats.getOrDefault(key, 0);
	}

	public int skillLevel(String id) {
		return skills.getOrDefault(id, 0);
	}

	public int talentLevel(String id) {
		return talents.getOrDefault(id, 0);
	}

	public CharacterState copy() {
		CharacterState state = new CharacterState();
		state.level = level;
		state.exp = exp;
		state.skillPoints = skillPoints;
		state.statePoints = statePoints;
		state.stats.putAll(stats);
		state.skills.putAll(skills);
		state.talents.putAll(talents);
		return state;
	}
}
