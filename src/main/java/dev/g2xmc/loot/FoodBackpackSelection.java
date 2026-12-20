package dev.g2xmc.loot;

import java.util.ArrayList;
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
 * <p>D170 static evidence: original {@code LOCO_remove_EQ_from_backpack}
 * (Export 2535) requires local control, reloads backpack, scans
 * {@code EQ_backpack_array} in order comparing {@code item_index_2} against
 * the input row, calls {@code Array_Remove} on the first matching position
 * (removing that entry, not decrementing a count), then calls
 * {@code item_save_backpack(false)},
 * {@code item_bag_array_index_change_single(item_index_cache, -1)},
 * {@code EQ_clear_and_fit_bag_array()}, {@code item_update_bandage_count()} and
 * {@code UI_update_bandage_count(bandage_count)}. {@link #removeFirstByItemIndex}
 * previews only the first-match removal on a copy; persistence/index-map/UI
 * side effects and runtime are not modeled.
 * <p>D172 static evidence: {@code LOCO_item_buy_EQ_to_backpack} /
 * {@code LOCO_item_loot_EQ_to_backpack} (and related builders) assign
 * {@code item_index_2 = EQ_index} while
 * {@code item_index_state_144 = STR_EQ.item_index_state_144};
 * {@code EQ_fix_item_STR} matches {@code item_index_2} against
 * {@code EQ_item_index_cache} and builds the item from
 * {@code item_index_state_144}. The two fields are therefore not equivalent:
 * {@link Candidate#itemIndexState()} is the catalogue/use state checked by
 * {@code item_use_and_destroy_food}, and {@link Candidate#itemIndex()} is the
 * stored slot/remove key compared by {@code LOCO_remove_EQ_from_backpack}.
 */
public final class FoodBackpackSelection {
	public static final int FOOD_MAIN_CLASS_ORDINAL = 1;
	public static final int FOOD_USE_CLASS_ORDINAL = 1;
	public static final List<Integer> EXCLUDED_SPECIAL_INDEX_STATES =
			List.of(40, 168, 197, 216, 225, 256, 266, 625);

	public record Candidate(int itemIndexState, int itemIndex, int mainClassOrdinal, int useClassOrdinal) {
	}

	public record RemovalResult(boolean removed, int removedBackpackIndex, List<Candidate> remaining) {
		public RemovalResult {
			if (removed && removedBackpackIndex < 0) {
				throw new IllegalArgumentException("removed=true requires removedBackpackIndex >= 0");
			}
			if (!removed && removedBackpackIndex != -1) {
				throw new IllegalArgumentException("removed=false requires removedBackpackIndex == -1");
			}
			remaining = List.copyOf(Objects.requireNonNull(remaining, "remaining"));
		}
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

	public static RemovalResult removeFirstByItemIndex(List<Candidate> backpack, int itemIndex) {
		Objects.requireNonNull(backpack, "backpack");
		for (int index = 0; index < backpack.size(); index++) {
			Candidate candidate = Objects.requireNonNull(backpack.get(index), "candidate");
			if (candidate.itemIndex() == itemIndex) {
				List<Candidate> remaining = new ArrayList<>(backpack);
				remaining.remove(index);
				return new RemovalResult(true, index, remaining);
			}
		}
		return new RemovalResult(false, -1, backpack);
	}
}
