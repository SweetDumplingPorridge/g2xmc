package dev.g2xmc.loot;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.entity.NecromorphEntity;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What a necromorph drops and what a kill is worth, per the owner's ruling of
 * 2026-12-06.
 *
 * <p>Two separate things happen on a kill:
 *
 * <ol>
 *   <li><b>Loot</b>: a small chance of scavenged ammo ({@code ammo_recyclable}),
 *       which the ammo press recycles into material. The chance and count come
 *       from {@code table_enemy_loot_row}, extracted from the game pak: the
 *       generic small-enemy cohort (rows 1–22) gives 7.5%–37.5% with 1–3 items,
 *       so the row stored in {@code economy.json} is that cohort's median (9%).</li>
 *   <li><b>Tech</b>: only through the talent {@code battle_006} (认清现状,
 *       "每当杀死一个怪物后，获得1点/2点/3点科研点"). A kill alone pays nothing —
 *       the currency is player-bound and its main sources are the market and
 *       daily tasks, which this slice does not have yet.</li>
 * </ol>
 *
 * <p>Why no per-body-type table: {@code table_enemy_loot_row} indexes G2's own
 * 104-enemy roster, while this mod's necromorphs are vanilla-mob proxies. Picking
 * a row per proxy would be a mapping guess, so one decoded row is applied to all
 * of them and the mapping is recorded as an open question instead.
 *
 * <p>The talent values are read from the decoded talent description, not from
 * {@code effects}: {@code battle_006} is flagged {@code script_driven} with an
 * empty effect list because its effect key lives in a blueprint.
 *
 * <p>D133: a credited player kill also records the consecutive drop outcome in
 * that player's {@link LootPity} under {@link #PITY_TABLE}. This slice only
 * counts misses and clears the count on a drop; no threshold, guaranteed reward
 * or config key is chosen here.
 */
public final class NecromorphLoot {
	/** The talent that pays tech per kill; its level is the amount (1/2/3). */
	public static final String TECH_TALENT = "battle_006";
	/** Pity counter key for the necromorph kill drop, owning player = killer. */
	public static final String PITY_TABLE = "necromorph_loot";

	private NecromorphLoot() {
	}

	/**
	 * Rolls the loot and the talent payout for one necromorph death.
	 *
	 * <p>Server-side only; called from the death hook.
	 *
	 * @param killer the player credited with the kill, or {@code null}
	 * @return how many loot items were spawned
	 */
	public static int onDeath(ServerLevel level, Entity entity, ServerPlayer killer) {
		EconomyRules.Loot loot = GameplayData.economyRules().loot();
		EconomyRules.LootTier row = loot.forTier(tierOf(entity));
		int dropped = drop(level, entity, row.chance(), row.countMin(), row.countMax());
		if (killer != null) {
			recordPityOutcome(killer, dropped);
			int tech = techPerKill(killer);
			if (tech > 0) {
				Economy.add(Profiles.get(killer), EconomyRules.Currency.TECH, tech);
			}
		}
		return dropped;
	}

	/**
	 * Records the drop outcome for the credited player: a drop clears the
	 * consecutive-miss counter, no drop increments it. No guarantee is applied.
	 */
	static void recordPityOutcome(ServerPlayer killer, int dropped) {
		if (killer == null) {
			return;
		}
		LootPity pity = Profiles.pity(killer);
		if (dropped > 0) {
			pity.recordHit(PITY_TABLE);
		} else {
			pity.recordMiss(PITY_TABLE);
		}
	}

	/**
	 * Which loot row a kill uses.
	 *
	 * <p>Driven by the entity tags {@code NecromorphEntity} already persists
	 * ({@code g2_boss} / {@code g2_elite}). A non-necromorph entity never reaches
	 * here, so anything untagged is an ordinary one.
	 */
	public static EconomyRules.Tier tierOf(Entity entity) {
		if (entity instanceof NecromorphEntity necromorph) {
			if (necromorph.isBoss()) {
				return EconomyRules.Tier.BOSS;
			}
			if (necromorph.isElite()) {
				return EconomyRules.Tier.ELITE;
			}
		}
		return EconomyRules.Tier.SMALL;
	}

	/**
	 * Spawns {@code 1..max} loot items with the given chance.
	 *
	 * <p>Parameterised instead of reading the JSON directly so a GameTest can drive
	 * both ends (chance 0 = never, chance 1 = always) without waiting on a random
	 * roll, and so a future per-type table only has to change the arguments.
	 *
	 * @return the number of items spawned
	 */
	public static int drop(ServerLevel level, Entity entity, double chance, int countMin, int countMax) {
		if (chance <= 0.0 || entity == null) {
			return 0;
		}
		if (chance < 1.0 && level.getRandom().nextDouble() >= chance) {
			return 0;
		}
		Item item = lootItem();
		if (item == null) {
			return 0;
		}
		int min = Math.max(1, countMin);
		int max = Math.max(min, countMax);
		int count = min + (max == min ? 0 : level.getRandom().nextInt(max - min + 1));
		entity.spawnAtLocation(level, new ItemStack(item, count));
		return count;
	}

	/** Tech granted per kill by the talent at its current level (0 when unknown). */
	public static int techPerKill(ServerPlayer killer) {
		return Math.max(0, Profiles.get(killer).current().talentLevel(TECH_TALENT));
	}

	/** Resolves the loot item id from {@code economy.json}, or {@code null} on a typo. */
	private static Item lootItem() {
		Identifier id = Identifier.tryParse(GameplayData.economyRules().loot().small().item());
		if (id == null) {
			return null;
		}
		// 26.2: Registry#getValue is @Nullable and returns null for an absent id
		// (it does not fall back to air), so this must be a null check.
		return BuiltInRegistries.ITEM.getValue(id);
	}
}
