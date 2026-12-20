package dev.g2xmc.loot;

import java.util.List;
import java.util.Objects;

/**
 * Unattached read-only preview of the original v1.0.52
 * {@code Player_BP_Child.item_use_and_destroy_food} food candidate filter
 * (Export 2714).
 *
 * <p>Static evidence: the function initializes
 * {@code EQ_specal_item_state_index_cache = [40, 168, 197, 216, 225, 256, 266,
 * 625]}, requires local control, loads the backpack, and scans
 * {@code EQ_backpack_array} in order. A row qualifies only when
 * {@code item_class_main == 1} and {@code item_class_self_USE == 1} and its
 * {@code item_index_state} is not in the excluded array; the first match is
 * removed via {@code LOCO_remove_EQ_from_backpack} and the function returns
 * {@code get_food? = true} (after {@code update_all_slot(false)} when the
 * backpack widget is valid). None of the 11 S08 food ids are in the excluded
 * array. This class models only the pure filter/order; backpack mutation, UI
 * updates, item definitions/registration and runtime behavior are not wired.
 */
public final class FoodBackpackSelection {
	public static final int FOOD_MAIN_CLASS_ORDINAL = 1;
	public static final int FOOD_USE_CLASS_ORDINAL = 1;
	public static final List<Integer> EXCLUDED_SPECIAL_INDEX_STATES =
			List.of(40, 168, 197, 216, 225, 256, 266, 625);

	public record Candidate(int itemIndexState, int mainClassOrdinal, int useClassOrdinal) {
	}

	private FoodBackpackSelection() {
	}

	public static boolean isConsumableFood(Candidate candidate) {
		Objects.requireNonNull(candidate, "candidate");
		return candidate.mainClassOrdinal() == FOOD_MAIN_CLASS_ORDINAL
				&& candidate.useClassOrdinal() == FOOD_USE_CLASS_ORDINAL
				&& !EXCLUDED_SPECIAL_INDEX_STATES.contains(candidate.itemIndexState());
	}

	public static int firstConsumableFoodIndex(List<Candidate> backpack) {
		Objects.requireNonNull(backpack, "backpack");
		for (int index = 0; index < backpack.size(); index++) {
			if (isConsumableFood(backpack.get(index))) {
				return index;
			}
		}
		return -1;
	}
}
