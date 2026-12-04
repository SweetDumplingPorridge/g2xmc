package dev.g2xmc.player;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.g2xmc.character.Characters;

/**
 * Root player data: active character plus every character's own state, and the
 * account-wide economy counters.
 */
public final class PlayerProfile {
	public static final int SCHEMA = 1;

	public int schemaVersion = SCHEMA;
	public String active = "aya";
	public final Map<String, CharacterState> characters = new HashMap<>();
	/** Ascension mastery, 0..1000, currently cosmetic. */
	public int ascension;
	/** ECO_money equivalent. */
	public long credits;
	/** ECO_tech equivalent. */
	public long tech;
	/** ECO_bullet equivalent, kept as a counter next to the item form. */
	public long scrap;

	public static final Codec<PlayerProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("schema", SCHEMA).forGetter(p -> p.schemaVersion),
			Codec.STRING.optionalFieldOf("active", "aya").forGetter(p -> p.active),
			Codec.unboundedMap(Codec.STRING, CharacterState.CODEC)
					.optionalFieldOf("characters", Map.of())
					.forGetter(p -> p.characters),
			Codec.INT.optionalFieldOf("ascension", 0).forGetter(p -> p.ascension),
			Codec.LONG.optionalFieldOf("credits", 0L).forGetter(p -> p.credits),
			Codec.LONG.optionalFieldOf("tech", 0L).forGetter(p -> p.tech),
			Codec.LONG.optionalFieldOf("scrap", 0L).forGetter(p -> p.scrap)
	).apply(instance, PlayerProfile::fromCodec));

	private static PlayerProfile fromCodec(int schema, String active, Map<String, CharacterState> characters,
			int ascension, long credits, long tech, long scrap) {
		PlayerProfile profile = new PlayerProfile();
		profile.schemaVersion = schema;
		profile.active = active;
		profile.characters.putAll(characters);
		profile.ascension = ascension;
		profile.credits = credits;
		profile.tech = tech;
		profile.scrap = scrap;
		profile.ensureDefaults();
		return profile;
	}

	/** Makes sure every registered character has a state object. */
	public void ensureDefaults() {
		for (String id : Characters.ids()) {
			characters.computeIfAbsent(id, key -> starterState());
		}
		if (!characters.containsKey(active)) {
			active = Characters.ids().iterator().next();
		}
	}

	/** Fresh characters can unlock both starting skills immediately. */
	private static CharacterState starterState() {
		CharacterState state = new CharacterState();
		state.skillPoints = 2;
		return state;
	}

	public CharacterState current() {
		ensureDefaults();
		return characters.computeIfAbsent(active, key -> new CharacterState());
	}

	public CharacterState of(String characterId) {
		ensureDefaults();
		return characters.computeIfAbsent(characterId, key -> new CharacterState());
	}

	public <T> T map(Function<PlayerProfile, T> reader) {
		return reader.apply(this);
	}
}
