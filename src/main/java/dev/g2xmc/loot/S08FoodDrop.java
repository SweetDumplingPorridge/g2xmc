package dev.g2xmc.loot;

import java.util.Objects;

import dev.g2xmc.data.FormalS08FoodTable;
import net.minecraft.util.RandomSource;

/**
 * S08 food-drop roll prototype (D147).
 *
 * <p>Original v1.0.52 static evidence (read-only bytecode inspection, #118):
 * {@code check_S_8_EX_food_drop} checks {@code S8_on && S8_is_enable}, takes
 * the food array's last index and calls {@code RandomIntegerInRange(0,
 * lastIndex)} (inclusive) to pick one of the 11 entries, then appends that
 * item to the current drop array. It does not clear readiness; the next
 * {@code CC_S_08_kill_count} does that. This class reproduces that eligibility
 * and inclusive index range with a caller-supplied fixed seed and the formal
 * D146 food table, returning only a candidate global id.
 *
 * <p>This is an unattached prototype: it does not apply talent unlock/level,
 * mutate any player/state, spawn items, touch NecromorphLoot, choose the
 * original engine RNG stream, or register food items. Production wiring,
 * nutrition/effects and item definitions remain NOT RUN.
 */
public final class S08FoodDrop {
	public record Result(boolean selected, int foodGlobalId) {
		public Result {
			if (selected && foodGlobalId < 1) {
				throw new IllegalArgumentException(
						"selected S08 food global id must be >= 1, was " + foodGlobalId);
			}
			if (!selected && foodGlobalId != 0) {
				throw new IllegalArgumentException(
						"unselected S08 result must not carry a food id, was " + foodGlobalId);
			}
		}

		public static Result none() {
			return new Result(false, 0);
		}
	}

	private S08FoodDrop() {
	}

	/** Rolls against the current formal S08 food table; no state is mutated. */
	public static Result roll(S08FoodTalent talent, boolean talentOn, long seed) {
		return roll(FormalS08FoodTable.current(), talent, talentOn, seed);
	}

	/**
	 * Original eligibility {@code S8_on && S8_is_enable} plus inclusive
	 * {@code RandomIntegerInRange(0, lastIndex)} index range, using a supplied
	 * fixed seed prototype RNG. Readiness is deliberately not cleared here.
	 */
	public static Result roll(FormalS08FoodTable table, S08FoodTalent talent,
			boolean talentOn, long seed) {
		Objects.requireNonNull(table, "table");
		Objects.requireNonNull(talent, "talent");
		if (!talentOn || !talent.readyForFoodDrop()) {
			return Result.none();
		}
		int lastIndex = table.size() - 1;
		RandomSource random = RandomSource.create(seed);
		int index = random.nextInt(lastIndex + 1);
		FormalS08FoodTable.Entry entry = table.entries().get(index);
		return new Result(true, entry.globalId());
	}
}
