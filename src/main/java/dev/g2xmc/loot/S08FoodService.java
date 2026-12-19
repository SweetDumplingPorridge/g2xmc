package dev.g2xmc.loot;

import dev.g2xmc.player.Profiles;
import net.minecraft.world.entity.player.Player;

/**
 * S08 food-guarantee service composing the existing {@code survival_008}
 * talent level with the D145 state and D147 selection prototype (D149).
 *
 * <p>The active character's learned talent level ({@code > 0}) is used as the
 * original {@code S8_on} proxy and fed to the original threshold formula. The
 * original has a separate runtime {@code S8_on} flag; an independent toggle
 * has not been verified. This service is still not wired to creature deaths,
 * food item registration or production drops.
 */
public final class S08FoodService {
	public static final String TALENT_ID = "survival_008";

	private S08FoodService() {
	}

	public static int level(Player player) {
		return Profiles.get(player).current().talentLevel(TALENT_ID);
	}

	public static boolean talentOn(Player player) {
		return level(player) > 0;
	}

	public static int threshold(Player player) {
		return S08FoodTalent.thresholdForLevel(level(player));
	}

	/** Applies a credited kill only while the active character has the talent. */
	public static boolean recordEnemyKill(Player player) {
		int level = level(player);
		if (level <= 0) {
			return false;
		}
		return Profiles.s08FoodTalent(player).recordEnemyKill(level);
	}

	/** True only when the talent is active and the D145 state is armed. */
	public static boolean foodDropDue(Player player) {
		return talentOn(player) && Profiles.s08FoodTalent(player).readyForFoodDrop();
	}

	/** Seeded selection prototype; does not mutate state or spawn items. */
	public static S08FoodDrop.Result rollFoodDrop(Player player, long seed) {
		return S08FoodDrop.roll(Profiles.s08FoodTalent(player), talentOn(player), seed);
	}

	/**
	 * Unwired death-order preview: original {@code LT_loot_update} checks the
	 * S08 drop before {@code API_kill_enemy_P2P} increments/clears the count.
	 * This method reads the pre-kill readiness, rolls a candidate if due, then
	 * applies the credited kill. It spawns no item and is not attached to any
	 * entity death hook.
	 */
	public static S08FoodDrop.Result previewEnemyDeath(Player player, long seed) {
		S08FoodDrop.Result drop = foodDropDue(player)
				? rollFoodDrop(player, seed)
				: S08FoodDrop.Result.none();
		recordEnemyKill(player);
		return drop;
	}
}
