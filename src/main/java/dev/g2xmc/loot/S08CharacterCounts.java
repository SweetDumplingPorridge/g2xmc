package dev.g2xmc.loot;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Six-character S08 kill-count state.
 *
 * <p>Original v1.0.52 evidence: {@code GSS_S_8_load_data} and
 * {@code SSS_S_8_save_data} switch on {@code character_type} between
 * {@code GG_save_D.S8_kill_count_AYA/MMJ/NUE/YUK/TEN/RES}; the original pak
 * {@code GG_save_D} CDO sets all six defaults to 1 (confirmed from the
 * extracted original asset and ReleaseProbe readbacks). This class models
 * those six slots with that default single-integer state per slot, including
 * the static sentinel ambiguity: default/first-kill cache 1 and armed sentinel
 * 1 encode identically in the original. New MC writes distinguish them. Actual original save/relogin and
 * character-switch runtime results have not been verified; attached to
 * players through {@code Profiles.S08_CHARACTER_COUNTS} for six-slot
 * persistence and legacy single-attachment migration.
 */
public final class S08CharacterCounts {
	public static final int DEFAULT_SAVED_COUNT = S08FoodTalent.ORIGINAL_SAVED_DEFAULT;
	public static final List<String> CHARACTERS =
			List.of("aya", "mmj", "nue", "yuk", "ten", "res");

	private record SavedSlot(int cache, boolean ready) {
		private static final Codec<SavedSlot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.INT.fieldOf("cache").forGetter(SavedSlot::cache),
				Codec.BOOL.fieldOf("ready").forGetter(SavedSlot::ready)
		).apply(instance, SavedSlot::new));
	}

	private static final Codec<S08FoodTalent> SLOT_STATE_CODEC = SavedSlot.CODEC.comapFlatMap(
			S08CharacterCounts::slotFromSaved, S08CharacterCounts::savedFromSlot);
	/**
	 * Encodes the separate cache and ready fields; still accepts the legacy
	 * single-integer slot encoding with original load semantics (1 = ready).
	 */
	private static final Codec<S08FoodTalent> SLOT_CODEC = Codec.either(SLOT_STATE_CODEC, S08FoodTalent.CODEC)
			.xmap(either -> either.map(talent -> talent, talent -> talent), Either::left);
	public static final Codec<S08CharacterCounts> CODEC =
			Codec.unboundedMap(Codec.STRING, SLOT_CODEC)
					.comapFlatMap(S08CharacterCounts::fromMap, S08CharacterCounts::asMap);

	private final LinkedHashMap<String, S08FoodTalent> slots = new LinkedHashMap<>();

	private static DataResult<S08FoodTalent> slotFromSaved(SavedSlot saved) {
		int cache = saved.cache();
		if (cache < 0) {
			return DataResult.error(() -> "S08 kill count cache must be >= 0, was " + cache);
		}
		if (saved.ready() && cache != S08FoodTalent.READY_SENTINEL) {
			return DataResult.error(() -> "S08 ready slot must use cache 1, was " + cache);
		}
		return DataResult.success(S08FoodTalent.fromSlot(cache, saved.ready()));
	}

	private static SavedSlot savedFromSlot(S08FoodTalent talent) {
		return new SavedSlot(talent.cacheValue(), talent.readyForFoodDrop());
	}

	public S08CharacterCounts() {
		for (String character : CHARACTERS) {
			slots.put(character, S08FoodTalent.restored(DEFAULT_SAVED_COUNT));
		}
	}

	private static DataResult<S08CharacterCounts> fromMap(Map<String, S08FoodTalent> map) {
		if (map == null) {
			return DataResult.error(() -> "S08 character counts map must not be null");
		}
		S08CharacterCounts counts = new S08CharacterCounts();
		for (Map.Entry<String, S08FoodTalent> entry : map.entrySet()) {
			if (!CHARACTERS.contains(entry.getKey())) {
				return DataResult.error(() -> "unknown S08 character slot " + entry.getKey());
			}
			if (entry.getValue() == null) {
				return DataResult.error(() -> "S08 character slot " + entry.getKey() + " is null");
			}
			counts.slots.put(entry.getKey(), entry.getValue());
		}
		return DataResult.success(counts);
	}

	private Map<String, S08FoodTalent> asMap() {
		return Map.copyOf(slots);
	}

	private S08FoodTalent requireSlot(String character) {
		if (character == null || !CHARACTERS.contains(character)) {
			throw new IllegalArgumentException("unknown S08 character slot " + character);
		}
		return Objects.requireNonNull(slots.get(character));
	}

	public S08FoodTalent slot(String character) {
		return requireSlot(character);
	}

	/** Replaces one character's slot without touching the other five. */
	public void setSlot(String character, S08FoodTalent talent) {
		requireSlot(character);
		slots.put(character, Objects.requireNonNull(talent, "talent"));
	}

	public int cache(String character) {
		return requireSlot(character).cacheValue();
	}

	public boolean ready(String character) {
		return requireSlot(character).readyForFoodDrop();
	}

	/** Applies a kill to one character's slot only, returning that slot's armed flag. */
	public boolean recordEnemyKill(String character, int level) {
		return requireSlot(character).recordEnemyKill(level);
	}
}
