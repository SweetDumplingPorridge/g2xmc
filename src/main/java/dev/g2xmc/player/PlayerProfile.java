package dev.g2xmc.player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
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
import net.minecraft.core.UUIDUtil;

/**
 * Root player data: active character plus every character's own state, and the
 * account-wide economy counters.
 */
public final class PlayerProfile {
	/**
	 * Bumped to 2 when {@link #loadout} (combat-mode weapon slots) was added, and
	 * to 3 for {@link CharacterState#paid}, to 4 for the camp settlement ledgers,
	 * and to 5 for the camp visit flag.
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
	public static final int SCHEMA = 5;

	// The codec omits values equal to its default. Keep this sentinel below
	// every real version so current saves always write their schema explicitly.
	// On read, fromCodec normalizes this sentinel to SCHEMA via migratedSchema.
	private static final int UNVERSIONED_SCHEMA = 0;

	/** Field names this build's codec emits; anything else is preserved verbatim. */
	public static final Set<String> FIELDS = Set.of("schema", "active", "characters", "loadout", "ascension",
			"credits", "tech", "scrap", "press_level", "settled", "pending", "camp_history", "camp_gifts",
			"camp_visited");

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
	public int pressLevel;
	/** Workstation UI choice only, never persisted. */
	public transient int pressTarget = -1;
	/**
	 * Settlement ids this player has already been charged for.
	 *
	 * <p>Why this exists (PR #32 review, required fix 1): the balance and the world
	 * receipt persist separately, so a crash between "money left the account" and
	 * "the receipt says paid" leaves a state where replaying the settlement would
	 * charge again. The receipt alone cannot tell "never charged" from "charged, record
	 * lost"; this ledger can, because it is written in the same save as the balance.
	 *
	 * <p><b>Not evicted.</b> An earlier version kept the newest 64 ids, which made the
	 * deduplication guarantee depend on that bound: after enough purchases, an old
	 * settlement whose receipt lost its paid flag would no longer be recognised and could
	 * be charged twice (PR #31 review). Growth is one 16-byte id per <em>paid</em>
	 * settlement; there is no eviction rule that is safe without a cross-store
	 * acknowledgement, so this keeps them all until one exists.
	 *
	 * <p>A set, not a list: reconciliation asks "is this id here" once per receipt on
	 * every login, and a list made that quadratic in the number of purchases
	 * (PR #34 review, NOTE-2). The codec still writes a list.
	 */
	public final Set<UUID> settled = new LinkedHashSet<>();
	/**
	 * Purchases this player has been charged for whose world receipt is not confirmed yet.
	 *
	 * <p>Why this exists (cloud review on `dfe4aac`): the charge lives here and the ledger
	 * lives in the world save. If the world write is lost while the player save lands, the
	 * money is gone and the world has no record of what it was for — the {@link #settled}
	 * ids alone cannot rebuild an authorization. Recording the purchase content in this
	 * save, next to the balance, makes that impossible: one save carries both the debit and
	 * the reason for it.
	 *
	 * <p>Entries are dropped once the world receipt is complete.
	 */
	public final List<PendingCharge> pending = new ArrayList<>();
	/** Confirmed payment details survive later rollback of the independent world file. */
	public final List<PendingCharge> campHistory = new ArrayList<>();
	/** Deterministic world/facility gift ids. Record only after successful delivery. */
	public final List<String> campGifts = new ArrayList<>();
	public boolean campVisited;

	/**
	 * The part of an intent a player save needs to recreate the world receipt.
	 *
	 * <p>Facility and kind are stored by name: an unknown name from a newer build is
	 * dropped on load instead of failing the whole profile, the same rule the rest of this
	 * class uses.
	 */
	public record PendingCharge(UUID settlementId, UUID worldId, UUID campId, String facility,
			String kind, long fee, boolean giftDue) {
		public static final Codec<PendingCharge> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("settlement").forGetter(PendingCharge::settlementId),
				UUIDUtil.CODEC.fieldOf("world").forGetter(PendingCharge::worldId),
				UUIDUtil.CODEC.fieldOf("camp").forGetter(PendingCharge::campId),
				Codec.STRING.fieldOf("facility").forGetter(PendingCharge::facility),
				Codec.STRING.fieldOf("kind").forGetter(PendingCharge::kind),
				Codec.LONG.fieldOf("fee").forGetter(PendingCharge::fee),
				Codec.BOOL.optionalFieldOf("gift_due", false).forGetter(PendingCharge::giftDue)
		).apply(i, PendingCharge::new));
	}
	/** Fields of a newer schema, preserved so a save cannot downgrade them away. */
	private Map<String, Dynamic<?>> unknownFields = Map.of();
	/**
	 * Complete payload of a unreadable save. When present it is written
	 * back unchanged instead of encoding live/default fields over the original.
	 */
	private Dynamic<?> originalPayload;

	/**
	 * The pending list, decoded entry by entry.
	 *
	 * <p>A strict list would fail the whole field on one bad entry, and Fabric treats a
	 * failed attachment as "skip it" — the player would lose the balance and every
	 * authorization with it. This matches the rest of the save: unreadable entries are
	 * dropped and logged, the profile survives (PR #34 review, P2).
	 */
	private static final Codec<List<PendingCharge>> PENDING_LIST = new Codec<>() {
		@Override
		public <T> com.mojang.serialization.DataResult<com.mojang.datafixers.util.Pair<List<PendingCharge>, T>>
				decode(com.mojang.serialization.DynamicOps<T> ops, T input) {
			List<PendingCharge> kept = new ArrayList<>();
			var list = ops.getList(input);
			if (list.result().isEmpty()) {
				list.error().ifPresent(error -> dev.g2xmc.G2xmc.LOGGER.warn(
						"player profile: 'pending' is not a list, treating it as empty: {}", error.message()));
				return com.mojang.serialization.DataResult.success(
						com.mojang.datafixers.util.Pair.of(kept, input));
			}
			list.result().get().accept(element ->
					PendingCharge.CODEC.parse(ops, element)
							.resultOrPartial(error -> dev.g2xmc.G2xmc.LOGGER.warn(
									"player profile: dropping an unreadable pending settlement: {}", error))
							.ifPresent(kept::add));
			return com.mojang.serialization.DataResult.success(
					com.mojang.datafixers.util.Pair.of(kept, input));
		}

		@Override
		public <T> com.mojang.serialization.DataResult<T> encode(List<PendingCharge> input,
				com.mojang.serialization.DynamicOps<T> ops, T prefix) {
			com.mojang.serialization.ListBuilder<T> builder = ops.listBuilder();
			for (PendingCharge pending : input) {
				// One unencodable entry must not make the whole profile save fail.
				PendingCharge.CODEC.encodeStart(ops, pending)
						.resultOrPartial(error -> dev.g2xmc.G2xmc.LOGGER.warn(
								"player profile: dropping an unencodable pending settlement: {}", error))
						.ifPresent(builder::add);
			}
			return builder.build(prefix);
		}
	};

	private static final WeaponLoadout DEFAULT_LOADOUT = WeaponLoadout.empty();

	private static final Codec<PlayerProfile> RECORD = RecordCodecBuilder.<PlayerProfile>create(instance -> instance.group(
			Codec.INT.optionalFieldOf("schema", UNVERSIONED_SCHEMA).forGetter(p -> p.schemaVersion),
			Codec.STRING.optionalFieldOf("active", "aya").forGetter(p -> p.active),
			Codec.unboundedMap(Codec.STRING, CharacterState.CODEC)
					.optionalFieldOf("characters", Map.of())
					.forGetter(p -> p.characters),
			WeaponLoadout.CODEC.optionalFieldOf("loadout", DEFAULT_LOADOUT).forGetter(p -> p.loadout),
			Codec.INT.optionalFieldOf("ascension", 0).forGetter(p -> p.ascension),
			Codec.LONG.optionalFieldOf("credits", 0L).forGetter(p -> p.credits),
			Codec.LONG.optionalFieldOf("tech", 0L).forGetter(p -> p.tech),
			Codec.LONG.optionalFieldOf("scrap", 0L).forGetter(p -> p.scrap),
			Codec.intRange(0, 4).optionalFieldOf("press_level", 0).forGetter(p -> p.pressLevel),
			Codec.STRING.listOf().optionalFieldOf("settled", List.of()).forGetter(
					p -> p.settled.stream().map(UUID::toString).toList()),
			PENDING_LIST.optionalFieldOf("pending", List.of())
					.forGetter(p -> p.pending),
			PENDING_LIST.optionalFieldOf("camp_history", List.of()).forGetter(p -> p.campHistory),
			Codec.STRING.listOf().optionalFieldOf("camp_gifts", List.of()).forGetter(p -> p.campGifts),
			Codec.BOOL.optionalFieldOf("camp_visited", false).forGetter(p -> p.campVisited)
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
			WeaponLoadout loadout, int ascension, long credits, long tech, long scrap, int pressLevel,
			List<String> settled, List<PendingCharge> pending, List<PendingCharge> history, List<String> gifts,
			boolean campVisited) {
		PlayerProfile profile = new PlayerProfile();
		// Never lower the number: after this build saves, the file really is at least
		// SCHEMA. Never invent a higher one either, so a newer build can still see
		// that the payload came from its own schema.
		profile.schemaVersion = migratedSchema(schema);
		profile.active = active;
		profile.characters.putAll(characters);
		profile.loadout = loadout == DEFAULT_LOADOUT ? WeaponLoadout.empty() : loadout;
		profile.ascension = ascension;
		profile.credits = credits;
		profile.tech = tech;
		profile.scrap = scrap;
		profile.pressLevel = pressLevel;
		for (String id : settled) {
			try {
				profile.settled.add(UUID.fromString(id));
			} catch (IllegalArgumentException ignored) {
				// A malformed id is dropped; refusing the whole profile over it would
				// cost the player everything else they own.
			}
		}
		profile.pending.addAll(pending);
		profile.campHistory.addAll(history);
		profile.campGifts.addAll(gifts);
		profile.campVisited = campVisited;
		profile.ensureDefaults();
		Progression.restoreProgress(profile);
		return profile;
	}

	/**
	 * All upgrades are additive. The optional codecs materialize missing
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
		if (version == 3) {
			version = 4; // Absent camp charges, receipt history and gifts default to empty.
		}
		if (version == 4) {
			version = 5; // Absent camp visit flag defaults to false.
		}
		return version;
	}

	// --- settlement charge ledger ------------------------------------------

	/** True when this profile already recorded a charge for {@code settlementId}. */
	public boolean hasSettled(UUID settlementId) {
		return settled.contains(settlementId);
	}

	/**
	 * Records that {@code settlementId} was charged, in the same save as the balance.
	 *
	 * <p>Called in the same save as the balance change, which is what makes it
	 * authoritative: a receipt that lost its {@code paid} flag can be replayed, and this
	 * says the money already left. Ids are never dropped; see {@link #settled}.
	 */
	public void markSettled(UUID settlementId) {
		if (settled.contains(settlementId)) {
			return;
		}
		settled.add(settlementId);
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
		state.skillPoints = dev.g2xmc.progression.LevelCurve.talentsAt(state.level);
		state.statePoints = INITIAL_STAT_POINTS;
		return state;
	}

	/** Starting assignable stat points, part of the 42 in the stat cap budget. */
	public static final int INITIAL_STAT_POINTS = dev.g2xmc.progression.LevelCurve.statsAt(1);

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
