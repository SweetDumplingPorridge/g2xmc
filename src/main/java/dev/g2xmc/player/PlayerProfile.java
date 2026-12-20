package dev.g2xmc.player;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.Encoder;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.WeaponLoadout;

/**
 * Root player data: active character plus every character's own state, and the
 * account-wide economy counters.
 */
public final class PlayerProfile {
	/**
	 * Bumped to 2 when {@link #loadout} (combat-mode weapon slots) was added, and
	 * to 3 when {@link CharacterState#paid} (the skill refund ledger) was added.
	 *
	 * <p>Migration is additive and lossless: a version-1 save has no {@code loadout}
	 * field and a version-2 save has no {@code paid} map, so the optional codecs
	 * fall back to their defaults. No field was renamed or removed, so no explicit
	 * rewrite step is needed; the number is still bumped because the payload now
	 * carries a field older builds cannot interpret, and the ledger they cannot see
	 * would make their refunds wrong rather than merely stale.
	 *
	 * <p>A save from a <em>newer</em> schema is read leniently <b>and written back
	 * with the fields this build does not understand intact</b> (see
	 * {@link SchemaCompat}): the schema number is kept at the loaded value so the
	 * newer build still recognises its own data, and no known field is allowed to
	 * shadow an unknown one. Without that, "read leniently" would mean "silently
	 * delete on the next autosave".
	 */
	public static final int SCHEMA = 3;

	// The codec omits values equal to its default. Keep this sentinel below
	// every real version so current saves always write their schema explicitly.
	// On read, fromCodec normalizes this sentinel to SCHEMA via migratedSchema.
	private static final int UNVERSIONED_SCHEMA = 0;

	/** Field names this build's codec emits; anything else is preserved verbatim. */
	public static final Set<String> FIELDS = Set.of("schema", "active", "characters", "loadout", "ascension",
			"credits", "tech", "scrap");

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
	/** Fields of a newer schema, preserved so a save cannot downgrade them away. */
	private Map<String, Dynamic<?>> unknownFields = Map.of();
	/**
	 * Complete payload of a unreadable save. When present it is written
	 * back unchanged instead of encoding live/default fields over the original.
	 */
	private Dynamic<?> originalPayload;

	private static final Codec<PlayerProfile> RECORD = RecordCodecBuilder.<PlayerProfile>create(instance -> instance.group(
			Codec.INT.optionalFieldOf("schema", UNVERSIONED_SCHEMA).forGetter(p -> p.schemaVersion),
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

	private static final Codec<PlayerProfile> PRESERVING = SchemaCompat.preservingUnknown(RECORD, FIELDS,
			PlayerProfile::unknownFields, PlayerProfile::unknownFields);

	public static final Codec<PlayerProfile> CODEC = guarded(PRESERVING);

	private static Codec<PlayerProfile> guarded(Codec<PlayerProfile> known) {
		Encoder<PlayerProfile> encoder = new Encoder<PlayerProfile>() {
			@Override
			public <T> DataResult<T> encode(PlayerProfile value, DynamicOps<T> ops, T prefix) {
				if (value.originalPayload != null) {
					return DataResult.success(value.originalPayload.castTyped(ops).getValue());
				}
				return known.encode(value, ops, prefix);
			}
		};
		Decoder<PlayerProfile> decoder = new Decoder<PlayerProfile>() {
			@Override
			public <T> DataResult<Pair<PlayerProfile, T>> decode(DynamicOps<T> ops, T input) {
				Optional<PlayerProfile> parsed = known.parse(ops, input).result();
				if (parsed.isPresent()) {
					PlayerProfile profile = parsed.get();
					return DataResult.success(Pair.of(profile, input));
				}
				return DataResult.success(Pair.of(quarantined(ops, input), input));
			}
		};
		return Codec.of(encoder, decoder);
	}

	private static <T> PlayerProfile quarantined(DynamicOps<T> ops, T input) {
		PlayerProfile profile = new PlayerProfile();
		profile.originalPayload = new Dynamic<>(ops, input);
		profile.ensureDefaults();
		return profile;
	}

	/** True when the known codec could not read this save. */
	public boolean quarantined() {
		return originalPayload != null;
	}

	private static PlayerProfile fromCodec(int schema, String active, Map<String, CharacterState> characters,
			WeaponLoadout loadout, int ascension, long credits, long tech, long scrap) {
		PlayerProfile profile = new PlayerProfile();
		// Never lower the number: after this build saves, the file really is at least
		// SCHEMA. Never invent a higher one either, so a newer build can still see
		// that the payload came from its own schema.
		profile.schemaVersion = migratedSchema(schema);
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

	/**
	 * Both upgrades are additive. The optional codecs materialize missing
	 * fields before this point. Never reset a backported rack or paid map.
	 */
	private static int migratedSchema(int schema) {
		int version = Math.max(1, schema);
		if (version == 1) {
			version = 2; // WeaponLoadout.empty() for an absent rack
		}
		if (version == 2) {
			version = 3; // CharacterState.paid defaults to an empty ledger
		}
		return version;
	}

	/** True when the save was written by a build with a newer schema. */
	public boolean foreign() {
		return schemaVersion > SCHEMA;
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
