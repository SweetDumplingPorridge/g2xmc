package dev.g2xmc.player;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.WeaponLoadout;

/**
 * Root player data: active character plus every character's own state, and the
 * account-wide economy counters.
 */
public final class PlayerProfile {
	/**
	 * Bumped to 2 when {@link #loadout} (combat-mode weapon slots) was added.
	 *
	 * <p>Migration is additive and lossless: a version-1 save has no {@code loadout}
	 * field, so the optional codec falls back to {@link WeaponLoadout#empty()}. No
	 * field was renamed or removed, so no explicit rewrite step is needed; the
	 * number is still bumped so a future non-additive change has a base to branch
	 * on. A save from a *newer* schema is read by ignoring unknown fields rather
	 * than failing, per the design rule "never silently lose a save".
	 */
	public static final int SCHEMA = 2;

	public int schemaVersion = SCHEMA;
	public String active = "aya";
	public final Map<String, CharacterState> characters = new HashMap<>();
	/** Combat-mode weapon slots; independent of the hotbar and of the character. */
	public WeaponLoadout loadout = WeaponLoadout.empty();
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
			WeaponLoadout.CODEC.optionalFieldOf("loadout", WeaponLoadout.empty()).forGetter(p -> p.loadout),
			Codec.INT.optionalFieldOf("ascension", 0).forGetter(p -> p.ascension),
			Codec.LONG.optionalFieldOf("credits", 0L).forGetter(p -> p.credits),
			Codec.LONG.optionalFieldOf("tech", 0L).forGetter(p -> p.tech),
			Codec.LONG.optionalFieldOf("scrap", 0L).forGetter(p -> p.scrap)
	).apply(instance, PlayerProfile::fromCodec));

	private static PlayerProfile fromCodec(int schema, String active, Map<String, CharacterState> characters,
			WeaponLoadout loadout, int ascension, long credits, long tech, long scrap) {
		PlayerProfile profile = new PlayerProfile();
		profile.schemaVersion = SCHEMA;
		profile.active = active;
		profile.characters.putAll(characters);
		profile.loadout = loadout;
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

	/**
	 * A fresh character's starting state.
	 *
	 * <p>Two assignable stat points and two skill points: the original gives 2
	 * starting stat points on top of the 40 granted by levelling, which is where
	 * the 42 in the 282 stat cap comes from (DECISIONS D46).
	 */
	private static CharacterState starterState() {
		CharacterState state = new CharacterState();
		state.skillPoints = 2;
		state.statePoints = INITIAL_STAT_POINTS;
		return state;
	}

	/** Starting assignable stat points, part of the 42 in the stat cap budget. */
	public static final int INITIAL_STAT_POINTS = 2;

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
