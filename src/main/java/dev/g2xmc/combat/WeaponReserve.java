package dev.g2xmc.combat;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.registry.G2Components;
import net.minecraft.world.item.ItemStack;

/**
 * A weapon's reserve: the rounds a reload feeds the magazine from.
 *
 * <p>PLAN.md section 8.5: reserves are <b>per weapon</b> and are filled at the
 * ammo press; the secondary never runs out; the heavy pistol falls back to an
 * unlimited reserve once its special rounds are spent. All three fall out of the
 * model here:
 *
 * <ul>
 *   <li>the count lives in {@link G2Components#RESERVE} on the gun stack, so two
 *       identical guns have two independent reserves (dual wield);</li>
 *   <li>{@link #unlimited} covers the sidearm slot and the guns listed in
 *       {@code economy.json}, and an unlimited reserve simply never decreases;</li>
 *   <li>capacity is {@code magazine x economy.reserve.magazines}; the original
 *       {@code ammo_pack} column is not decoded, which the JSON states.</li>
 * </ul>
 *
 * <p>The rounding rule for a returned magazine is the only part that comes from
 * the plan rather than from authored data: "1% (rounded up) less", so a refund
 * of {@code n > 0} rounds always loses at least one round.
 */
public final class WeaponReserve {
	private WeaponReserve() {
	}

	/** Rounds in the stack's reserve ({@code 0} when the component is absent). */
	public static int of(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return 0;
		}
		int rounds = stack.getOrDefault(G2Components.RESERVE, 0);
		return Math.max(0, rounds);
	}

	public static void set(ItemStack stack, int rounds) {
		stack.set(G2Components.RESERVE, Math.max(0, rounds));
	}

	/** Reserve capacity for a weapon definition. */
	public static int capacity(WeaponDefinition def) {
		return GameplayData.economyRules().reserveCapacity(def.mc().magazine());
	}

	/**
	 * Whether this slot's reserve never depletes.
	 *
	 * @param slot the combat weapon slot, or a negative value for the held-item path
	 */
	public static boolean unlimited(WeaponDefinition def, int slot) {
		if (slot == WeaponLoadout.SIDEARM) {
			return true;
		}
		return GameplayData.economyRules().reserve().infiniteWeapons().contains(def.id());
	}

	/**
	 * Rounds that actually make it back into the reserve.
	 *
	 * <p>{@code rounds - ceil(rounds * lossPercent / 100)}, i.e. the plan's "1%
	 * (rounded up) less". A non-empty refund therefore always loses at least one
	 * round, which is what stops "top up after every shot" from being free.
	 */
	public static int refund(int rounds) {
		return refund(rounds, GameplayData.economyRules().refund().lossPercent());
	}

	/** Pure form of {@link #refund(int)} so the rounding rule is unit-testable. */
	public static int refund(int rounds, double lossPercent) {
		if (rounds <= 0) {
			return 0;
		}
		int lost = (int) Math.ceil(rounds * lossPercent / 100.0);
		return Math.max(0, rounds - lost);
	}

	/**
	 * Adds rounds to the stack's reserve, capped at capacity.
	 *
	 * <p>Capping happens here rather than at the caller so no path (press, refund,
	 * command, test) can push a reserve past the cap and make the value meaningless.
	 *
	 * @return how many rounds were actually stored
	 */
	public static int add(ItemStack stack, WeaponDefinition def, int rounds) {
		if (rounds <= 0 || stack == null || stack.isEmpty()) {
			return 0;
		}
		int cap = capacity(def);
		int current = of(stack);
		int stored = Math.min(rounds, Math.max(0, cap - current));
		if (stored > 0) {
			set(stack, current + stored);
		}
		return stored;
	}

	/** Rounds the reload would consume; {@code unlimited} reserves never decrease. */
	public static int withdrawable(WeaponDefinition def, ItemStack stack, int slot) {
		return unlimited(def, slot) ? def.mc().magazine() : of(stack);
	}

	/**
	 * Takes {@code rounds} out of the reserve.
	 *
	 * @return {@code false} (and no change) when the reserve cannot cover it
	 */
	public static boolean withdraw(WeaponDefinition def, ItemStack stack, int slot, int rounds) {
		if (rounds <= 0) {
			return true;
		}
		if (unlimited(def, slot)) {
			return true;
		}
		int current = of(stack);
		if (current < rounds) {
			return false;
		}
		set(stack, current - rounds);
		return true;
	}

	/** One-line diagnostic, e.g. {@code 备弹 18/48}. */
	public static String describe(WeaponDefinition def, ItemStack stack, int slot) {
		if (unlimited(def, slot)) {
			return "备弹 无限";
		}
		return "备弹 " + of(stack) + "/" + capacity(def);
	}

	/** Convenience for callers that only have the rules object (tests). */
	public static int capacity(EconomyRules rules, WeaponDefinition def) {
		return rules.reserveCapacity(def.mc().magazine());
	}
}
