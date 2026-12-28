package dev.g2xmc.loot;

import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * S08 food-guarantee service composing the existing {@code survival_008}
 * talent level with the D145 state and D147 selection prototype (D149).
 *
 * <p>The active character's learned talent level ({@code > 0}) is used as the
 * original {@code S8_on} proxy and fed to the original threshold formula. The
 * original has a separate runtime {@code S8_on} flag; an independent toggle
 * has not been verified and is not invented here.
 *
 * <p>MC production adapter (D145-D172): the original death flow runs
 * {@code LT_loot_update} (check S8_on/S8_is_enable and pick food) before
 * {@code API_kill_enemy_P2P} counts the kill. In 26.2 the necromorph death hook
 * resolves the authoritative server killer via {@code LivingEntity#getKillCredit}
 * and calls {@link #handleEnemyDeath}. That method checks pre-kill readiness,
 * reads {@code entity.getRandom().nextLong()} only when due, rolls one formal
 * S08 food, spawns one stack through {@code Entity#spawnAtLocation(ServerLevel,
 * ItemStack)} using the WP2 catalogue item, and only then records the kill.
 * A null killer or an unlearned character neither rolls nor mutates state, so
 * the original ammo loot path stays unchanged. The six-character persistence is
 * supplied uniformly through {@code Profiles.s08FoodTalent} by the other group;
 * a friendly AI uses its own slot. The independent S8_on toggle remains unverified.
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
	 * Server-side real death adapter: original drop-before-count order (D153).
	 *
	 * <p>Only when the pre-kill state is due does it take the entity random seed
	 * and roll one of the formal S08 foods. The selected food is spawned as one
	 * stack at the dead entity's position via {@code spawnAtLocation(ServerLevel,
	 * ItemStack)}. The credited kill is recorded afterwards (arming or clearing
	 * the state exactly as the original counter does). No random number is read
	 * when not due, and no state is touched for a null killer or inactive talent.
	 */
	public static S08FoodDrop.Result handleEnemyDeath(ServerLevel level, Entity entity, Player killer) {
		return handleEnemyDeath(level, entity, killer, null);
	}

	public static S08FoodDrop.Result handleEnemyDeath(ServerLevel level, Entity entity, Player killer,
			dev.g2xmc.entity.FieldCompanion unit) {
		if (entity == null || killer == null || entity.level() != level || killer.level() != level) {
			return S08FoodDrop.Result.none();
		}
		if (unit != null && unit.leader() != killer) return S08FoodDrop.Result.none();
		var profile = Profiles.get(killer);
		var actor = unit == null ? profile.active : unit.character();
		var state = profile.characters.get(actor);
		if (state == null || state.talentLevel(TALENT_ID) <= 0) return S08FoodDrop.Result.none();
		var counter = Profiles.s08CharacterCounts(killer).slot(actor);
		S08FoodDrop.Result drop = counter.readyForFoodDrop()
				? S08FoodDrop.roll(counter, true, entity.getRandom().nextLong())
				: S08FoodDrop.Result.none();
		if (drop.selected()) {
			Item food = G2Items.catalogueItem(drop.foodGlobalId());
			if (!(food instanceof S08FoodItem)) {
				throw new IllegalStateException("unregistered S08 food " + drop.foodGlobalId());
			}
			entity.spawnAtLocation(level, new ItemStack(food));
		}
		counter.recordEnemyKill(state.talentLevel(TALENT_ID));
		return drop;
	}

	/**
	 * Seed-driven death-order preview used by tests; production deaths use
	 * {@link #handleEnemyDeath}. It reads pre-kill readiness, rolls a candidate
	 * if due, then applies the credited kill. It spawns no item by itself.
	 */
	public static S08FoodDrop.Result previewEnemyDeath(Player player, long seed) {
		S08FoodDrop.Result drop = foodDropDue(player)
				? rollFoodDrop(player, seed)
				: S08FoodDrop.Result.none();
		recordEnemyKill(player);
		return drop;
	}
}
