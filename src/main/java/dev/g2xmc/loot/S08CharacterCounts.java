package dev.g2xmc.loot;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

/**
 * Unattached six-character S08 kill-count shape prototype (D155).
 *
 * <p>Original v1.0.52 evidence: {@code GSS_S_8_load_data} and
 * {@code SSS_S_8_save_data} switch on {@code character_type} between
 * {@code GG_save_D.S8_kill_count_AYA/MMJ/NUE/YUK/TEN/RES}; the original pak
 * {@code GG_save_D} CDO sets all six defaults to 1 (confirmed from the
 * extracted original asset and ReleaseProbe readbacks). This class models
 * those six slots with that default single-integer state per slot, including
 * the static sentinel ambiguity: default/first-kill cache 1 and armed sentinel
 * 1 encode identically and decode as ready. Actual original save/relogin and
 * character-switch runtime results have not been verified; this class is not
 * attached to any player, does not change Profiles/S08FoodService, and must
 * not be used for production drops before that evidence exists.
 */
public final class S08CharacterCounts {
	public static final int DEFAULT_SAVED_COUNT = S08FoodTalent.ORIGINAL_SAVED_DEFAULT;
	public static final List<String> CHARACTERS =
			List.of("aya", "mmj", "nue", "yuk", "ten", "res");
	public static final Codec<S08CharacterCounts> CODEC =
			Codec.unboundedMap(Codec.STRING, S08FoodTalent.CODEC)
					.comapFlatMap(S08CharacterCounts::fromMap, S08CharacterCounts::asMap);

	private final LinkedHashMap<String, S08FoodTalent> slots = new LinkedHashMap<>();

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
