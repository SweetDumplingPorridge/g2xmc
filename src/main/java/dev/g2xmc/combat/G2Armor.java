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

	/**
	 * Pool value carried across a short re-entry, so leaving and re-entering combat
	 * cannot refill a spent plate (security audit SEC-02).
	 */
	private static final Map<UUID, Double> REFILL_LOCKED = new HashMap<>();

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

	/**
	 * Fills the plate to its current maximum.
	 *
	 * <p>Security audit SEC-02: the session exit clears the pool, so a plain refill
	 * on re-entry hands back a full plate. Entering combat therefore refills only
	 * when the player is outside the re-entry cooldown; inside it, the pool stays
	 * at whatever {@link #clearIfExpired} left, which is spent.
	 *
	 * @param fresh {@code true} for login/respawn, {@code false} for entering combat
	 */
	public static void refill(ServerPlayer player, boolean fresh) {
		if (!fresh && dev.g2xmc.combat.CombatSession.withinReentryCooldown(player)) {
			// Keep the spent pool: the exit stored it under REFILL_LOCKED.
			Double kept = REFILL_LOCKED.remove(player.getUUID());
			CAPACITY.put(player.getUUID(), kept == null ? 0.0 : Math.min(kept, maxCapacity(player)));
			return;
		}
		REFILL_LOCKED.remove(player.getUUID());
		CAPACITY.put(player.getUUID(), maxCapacity(player));
	}

	/** Always-full variant for login and respawn paths. */
	public static void refillFresh(ServerPlayer player) {
		refill(player, true);
	}

	/**
	 * Drops the pool but remembers its value when the player may soon re-enter.
	 *
	 * <p>Called from the session exit. Outside the cooldown the value is simply
	 * discarded, so a later entry refills as before.
	 */
	public static void clearForExit(ServerPlayer player) {
		Double before = CAPACITY.remove(player.getUUID());
		if (before != null && dev.g2xmc.combat.CombatSession.withinReentryCooldown(player)) {
			REFILL_LOCKED.put(player.getUUID(), before);
		}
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
