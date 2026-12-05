package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.data.ArmorRules;
import dev.g2xmc.data.GameplayData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The G2 armour plate: an independent capacity pool on top of vanilla armour.
 *
 * <p>Vanilla armour is a percentage reduction with no wear of its own. G2 armour
 * is a pool: hits spend it, an empty pool stops protecting, and the pool is
 * repaired at a bench instead of the item breaking ({@code 详细设计-属性与装备}
 * §3.3). The pool size comes from the same armour points that produce the
 * coverage ratio, so investing in VIT raises both — one currency, two roles.
 *
 * <p>Session-scoped on purpose, like the other combat pools: persisting plate
 * durability belongs with the equipment container (P4), and a half-spent pool
 * surviving a relog without a repair channel would be a trap.
 */
public final class G2Armor {
	/** Vanilla armour points above this are ignored; 20 is a full netherite set. */
	private static final Map<UUID, Double> CAPACITY = new HashMap<>();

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

	/** Coverage ratio handed to the damage pipeline. */
	public static double coverage(ServerPlayer player) {
		return ArmorMath.coverage(rules(), armorPoints(player));
	}

	public static double maxCapacity(ServerPlayer player) {
		ArmorRules rules = rules();
		return Math.max(rules.capacityMinimum(), armorPoints(player) * rules.capacityPerArmorPoint());
	}

	/** Remaining plate capacity; a player who never took a hit starts full. */
	public static double capacity(ServerPlayer player) {
		return CAPACITY.computeIfAbsent(player.getUUID(), key -> maxCapacity(player));
	}

	public static double efficiency(ServerPlayer player, DamageKind kind) {
		return ArmorMath.efficiency(rules(), DamageLayer.ARMOR, kind, toughness(player));
	}

	/**
	 * Spends pool units.
	 *
	 * @return the units actually spent, which is less than asked when the plate is
	 *         nearly gone
	 */
	public static double consume(ServerPlayer player, double units) {
		if (units <= 0) {
			return 0.0;
		}
		double available = capacity(player);
		double spent = Math.min(available, units);
		CAPACITY.put(player.getUUID(), available - spent);
		return spent;
	}

	/**
	 * Keeps the pool inside its current maximum after a stat change.
	 *
	 * <p>Only clamps down: putting on better armour raises the maximum but does not
	 * refill the pool, otherwise swapping plates would be a free repair. Refilling is
	 * the bench's job (P4), and entering combat refills as a session start.
	 */
	public static void tick(ServerPlayer player) {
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

	public static void refill(ServerPlayer player) {
		CAPACITY.put(player.getUUID(), maxCapacity(player));
	}

	public static int clear(UUID player) {
		return CAPACITY.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = CAPACITY.size();
		CAPACITY.clear();
		return dropped;
	}
}
