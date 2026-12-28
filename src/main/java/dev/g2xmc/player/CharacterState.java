package dev.g2xmc.player;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Per-character progression, mirroring the original {@code GG_save_D} layout
 * ({@code LV_current_<CHAR>}, {@code Spell_map_save_data_<CHAR>}, ...).
 *
 * <p>Unlike the original, every character is persisted even when not active, so
 * switching characters never loses progress.
 *
 * <p>Fields this build does not know are preserved across a load/save cycle
 * ({@link SchemaCompat}), because most future schema additions land here — one
 * talent tree level or one new point pool is exactly the kind of field a newer
 * build adds, and dropping it would silently delete a character's progress.
 */
public final class CharacterState {
	// The active character has no second inventory here. Its live slots are authoritative.
	java.util.Optional<CharacterInventory> stowed = java.util.Optional.empty();

	public java.util.Optional<CharacterInventory> storedInventory() { return stowed; }
	public int level = 1;
	public double exp;
	public int skillPoints;
	public int statePoints;
	public final Map<String, Integer> stats = new HashMap<>();
	/** Active and ultimate levels, keyed by action id. */
	public final Map<String, Integer> skills = new HashMap<>();
	/**
	 * Talent-tree levels, keyed by talent id, kept separate from {@link #skills}:
	 * the design has two independent point pools (talent points vs skill unlocks),
	 * and merging them would make a talent spend look like a skill unlock.
	 */
	public final Map<String, Integer> talents = new HashMap<>();
	/**
	 * Points actually paid per skill. Zero records a free camp unlock.
	 *
	 * <p>Recorded instead of recomputed from the definition table: the refund path
	 * used to read {@code skillPointCost} from the <em>current</em> data, so a data
	 * retune silently paid back a different amount than the player spent (and, with
	 * a cost above 1, would have minted points on every character switch). Saves
	 * written before this field existed have no entry, which the refund treats as
	 * "paid exactly what the table says" — the old behaviour, preserved.
	 */
	public final Map<String, Integer> paid = new HashMap<>();
	/** Fields of a newer schema, preserved so a save cannot downgrade them away. */
	private Map<String, Dynamic<?>> unknownFields = Map.of();

	/** Field names this build's codec emits; anything else is preserved verbatim. */
	public static final Set<String> FIELDS = Set.of("level", "exp", "skill_points", "state_points", "stats",
			"skills", "talents", "paid", "stowed");

	private static final Codec<CharacterState> RECORD = RecordCodecBuilder.<CharacterState>create(instance -> instance.group(
			Codec.INT.optionalFieldOf("level", 1).forGetter(s -> s.level),
			Codec.DOUBLE.optionalFieldOf("exp", 0.0).forGetter(s -> s.exp),
			Codec.INT.optionalFieldOf("skill_points", 0).forGetter(s -> s.skillPoints),
			Codec.INT.optionalFieldOf("state_points", 0).forGetter(s -> s.statePoints),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("stats", Map.of()).forGetter(s -> s.stats),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("skills", Map.of()).forGetter(s -> s.skills),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("talents", Map.of()).forGetter(s -> s.talents),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("paid", Map.of()).forGetter(s -> s.paid),
			Codec.lazyInitialized(() -> CharacterInventory.CODEC).optionalFieldOf("stowed").forGetter(s -> s.stowed)
	).apply(instance, CharacterState::fromCodec));

	public static final Codec<CharacterState> CODEC = SchemaCompat.preservingUnknown(RECORD, FIELDS,
			CharacterState::unknownFields, CharacterState::unknownFields);

	private static CharacterState fromCodec(int level, double exp, int skillPoints, int statePoints,
			Map<String, Integer> stats, Map<String, Integer> skills, Map<String, Integer> talents,
			Map<String, Integer> paid, java.util.Optional<CharacterInventory> stowed) {
		CharacterState state = new CharacterState();
		state.stowed = stowed;
		state.level = level;
		state.exp = exp;
		state.skillPoints = skillPoints;
		state.statePoints = statePoints;
		state.stats.putAll(stats);
		state.skills.putAll(skills);
		state.talents.putAll(talents);
		state.paid.putAll(paid);
		return state;
	}

	/** Names of the fields preserved from a newer schema, for diagnostics and tests. */
	public Set<String> unknownFieldNames() {
		return unknownFields.keySet();
	}

	Map<String, Dynamic<?>> unknownFields() {
		return unknownFields;
	}

	void unknownFields(Map<String, Dynamic<?>> fields) {
		unknownFields = Map.copyOf(fields);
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
		state.stowed = stowed;
		state.level = level;
		state.exp = exp;
		state.skillPoints = skillPoints;
		state.statePoints = statePoints;
		state.stats.putAll(stats);
		state.skills.putAll(skills);
		state.talents.putAll(talents);
		state.paid.putAll(paid);
		state.unknownFields = unknownFields;
		return state;
	}
}
