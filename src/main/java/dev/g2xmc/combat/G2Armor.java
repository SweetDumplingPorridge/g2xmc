package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.data.ArmorRules;
import dev.g2xmc.talent.TalentModifiers;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.equipment.ArmorPlates;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.WornGear;
import dev.g2xmc.skill.KitTools;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The G2 armour plate: an independent capacity pool on top of vanilla armour.
 *
 * <p>A formal NewEnumerator9 chest piece owns its remaining capacity in a stack
 * component. Login, respawn and combat re-entry never refill that component.
 */
public final class G2Armor {
	private static final Map<UUID, Double> CAPACITY = new HashMap<>();
	private static final Map<UUID, Double> REFILL_LOCKED = new HashMap<>();

	private G2Armor() {
	}

	private static ArmorRules rules() {
		return GameplayData.armorRules();
	}

	/** Vanilla armour points, unfloored so a fractional VIT bonus still counts. */
	public static double armorPoints(ServerPlayer player) {
		return Math.max(0.0, player.getAttributeValue(Attributes.ARMOR));
	}

	public static double toughness(ServerPlayer player) {
		return Math.max(0.0, player.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
	}

	/** Coverage ratio handed to the damage pipeline, plus the formal chest channel-21 bonus. */
	public static double coverage(ServerPlayer player) {
		ArmorRules activeRules = rules();
		// A formal chest has no vanilla armour points. Reuse the configured
		// MC plate-to-armour conversion to give it coverage on its own.
		double points = armorPoints(player);
		if (ArmorPlates.hasWorn(player) && activeRules.capacityPerArmorPoint() > 0.0) {
			points += ArmorPlates.maximum(player) / activeRules.capacityPerArmorPoint();
		}
		double base = ArmorMath.coverage(activeRules, points);
		double bonus = ArmorPlates.coverageBonus(player);
		bonus += mmjArmorPieceBonus(player);
		if (points > 0) bonus += TalentModifiers.effect(player, "S_04_armor_cover_rate_gain%");
		double max = Math.max(0.0, Math.min(1.0, activeRules.coverageMax()));
		return Math.max(0.0, Math.min(max, base + bonus));
	}

	public static double maxCapacity(ServerPlayer player) {
		if (ArmorPlates.hasWorn(player)) {
			return ArmorPlates.maximum(player);
		}
		ArmorRules activeRules = rules();
		return Math.max(activeRules.capacityMinimum(),
				armorPoints(player) * activeRules.capacityPerArmorPoint());
	}

	/** Remaining plate capacity; a formal chest piece reads its persistent stack component. */
	public static double capacity(ServerPlayer player) {
		if (ArmorPlates.hasWorn(player)) {
			return ArmorPlates.remaining(player);
		}
		return CAPACITY.computeIfAbsent(player.getUUID(), key -> maxCapacity(player));
	}

	public static double efficiency(ServerPlayer player, DamageKind kind) {
		double base = ArmorMath.efficiency(rules(), DamageLayer.ARMOR, kind, toughness(player));
		double layerBonus = GearBonus.value(player, DamagePipeline.CHANNEL_ARMOR_EFFICIENCY)
				+ defense(player, kind, "s04_armor_DEF_")
				+ mmjArmorPieceBonus(player);
		return DamagePipeline.efficiencyWithBonuses(base, layerBonus,
				kindEfficiencyBonus(player, kind));
	}

	public static double shieldEfficiency(ServerPlayer player, DamageKind kind) {
		double base = ArmorMath.efficiency(rules(), DamageLayer.SHIELD, kind, 0.0);
		return DamagePipeline.efficiencyWithBonuses(base,
				GearBonus.value(player, DamagePipeline.CHANNEL_SHIELD_EFFICIENCY)
						+ defense(player, kind, "s05_shield_DEF_"),
				kindEfficiencyBonus(player, kind));
	}

	public static double fleshEfficiency(ServerPlayer player, DamageKind kind) {
		double base = ArmorMath.efficiency(rules(), DamageLayer.FLESH, kind, 0.0);
		double layerBonus = GearBonus.value(player, DamagePipeline.CHANNEL_FLESH_EFFICIENCY)
				+ defense(player, kind, "s03_HP_DEF_");
		if (CombatState.isActive(player.getUUID()) && KitTools.is(player, "ten")) {
			layerBonus += dev.g2xmc.skill.TenKit.fleshEfficiencyBonus(player);
		}
		return DamagePipeline.efficiencyWithBonuses(base, layerBonus,
				kindEfficiencyBonus(player, kind));
	}

	private static double mmjArmorPieceBonus(ServerPlayer player) {
		if (!CombatState.isActive(player.getUUID()) || !KitTools.is(player, "mmj")) {
			return 0.0;
		}
		return WornGear.armorPieceCount(player) * 0.02;
	}

	private static double defense(ServerPlayer player, DamageKind kind, String layer) {
		String suffix = switch (kind) {
			case MELEE -> "melee_gain%";
			case RANGED -> "gun_gain%";
			case MAGIC -> "magic_gain%";
		};
		return TalentModifiers.effect(player, layer + suffix);
	}

	private static double kindEfficiencyBonus(ServerPlayer player, DamageKind kind) {
		int channel = switch (kind) {
			case MELEE -> DamagePipeline.CHANNEL_MELEE_DEFENSE;
			case RANGED -> DamagePipeline.CHANNEL_GUN_DEFENSE;
			case MAGIC -> DamagePipeline.CHANNEL_MAGIC_DEFENSE;
		};
		return GearBonus.value(player, channel);
	}

	public static double environmentalMultiplier(ServerPlayer player) {
		return DamagePipeline.damageTakenMultiplier(
				GearBonus.value(player, DamagePipeline.CHANNEL_ENVIRONMENT_TAKEN));
	}

	/** Fall multiplier including talent s02 and Aya's combat-only 40% reduction. */
	public static double fallDamageMultiplier(ServerPlayer player) {
		double multiplier = Math.max(0.0,
				1.0 + TalentModifiers.effect(player, "s02_fall_DMG_gain%"));
		if (CombatState.isActive(player.getUUID()) && KitTools.is(player, "aya")) {
			multiplier = dev.g2xmc.skill.AyaKit.fallDamage(player, multiplier);
		}
		return multiplier;
	}

	public static double backstabMultiplier(ServerPlayer player) {
		return DamagePipeline.damageTakenMultiplier(
				GearBonus.value(player, DamagePipeline.CHANNEL_BACKSTAB_TAKEN)
						+ TalentModifiers.effect(player, "s14_back_hit_damage_gain%"));
	}

	/** Spends pool units; a worn formal chest piece pays from its persistent remaining value. */
	public static double consume(ServerPlayer player, double units) {
		if (!Double.isFinite(units) || units <= 0) {
			return 0.0;
		}
		if (ArmorPlates.hasWorn(player)) {
			return ArmorPlates.consume(player, units);
		}
		double available = capacity(player);
		double spent = Math.min(available, units);
		CAPACITY.put(player.getUUID(), available - spent);
		return spent;
	}

	/** Keeps the session pool clamped; a worn formal chest piece only clamps its stack state. */
	public static void tick(ServerPlayer player) {
		if (ArmorPlates.hasWorn(player)) {
			ArmorPlates.clamp(player);
			return;
		}
		double max = maxCapacity(player);
		if (max <= 0) {
			CAPACITY.remove(player.getUUID());
			return;
		}
		CAPACITY.computeIfAbsent(player.getUUID(), key -> max);
		if (capacity(player) > max) {
			CAPACITY.put(player.getUUID(), max);
		}
	}

	/**
	 * Fills the legacy session pool when no formal chest piece is worn.
	 * A persisted plate is never refilled by login, respawn or combat re-entry.
	 */
	public static void refill(ServerPlayer player, boolean fresh) {
		if (ArmorPlates.hasWorn(player)) {
			return;
		}
		if (!fresh && CombatSession.withinReentryCooldown(player)) {
			Double kept = REFILL_LOCKED.remove(player.getUUID());
			CAPACITY.put(player.getUUID(), kept == null ? 0.0 : Math.min(kept, maxCapacity(player)));
			return;
		}
		REFILL_LOCKED.remove(player.getUUID());
		CAPACITY.put(player.getUUID(), maxCapacity(player));
	}

	/** Always-full variant for login and respawn paths without formal chest armour. */
	public static void refillFresh(ServerPlayer player) {
		refill(player, true);
	}

	/**
	 * Drops the legacy session pool on exit. A formal chest stack keeps its
	 * component unchanged, so taking the armour off cannot restore it.
	 */
	public static void clearForExit(ServerPlayer player) {
		if (ArmorPlates.hasWorn(player)) {
			CAPACITY.remove(player.getUUID());
			REFILL_LOCKED.remove(player.getUUID());
			return;
		}
		Double before = CAPACITY.remove(player.getUUID());
		if (before != null && CombatSession.withinReentryCooldown(player)) {
			REFILL_LOCKED.put(player.getUUID(), before);
		}
	}

	/** Repairs only the worn formal chest piece. Cost and bench validation stay with the caller. */
	public static boolean repair(ServerPlayer player) {
		return ArmorPlates.repairWorn(player);
	}

	public static int clear(UUID player) {
		REFILL_LOCKED.remove(player);
		return CAPACITY.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = CAPACITY.size();
		CAPACITY.clear();
		REFILL_LOCKED.clear();
		return dropped;
	}
}
