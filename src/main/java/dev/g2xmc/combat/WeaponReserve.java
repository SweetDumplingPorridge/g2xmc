package dev.g2xmc.combat;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * A weapon's reserve: the rounds a reload feeds the magazine from, and the
 * two conversions between reserve rounds and the point economy.
 *
 * <p>PLAN.md section 8.5 plus the owner's ruling of 2026-12-06:
 *
 * <ul>
 *   <li>reserves are <b>per weapon</b> and filled at the ammo press;</li>
 *   <li>the sidearm never runs out and the heavy pistol falls back to an
 *       unlimited reserve once its special rounds are spent;</li>
 *   <li>the reserve holds <b>9 magazines</b> by default, and a magazine
 *       attachment must not move that cap (only ammo types or talents may);</li>
 *   <li>reserve rounds can be <b>unloaded</b> back into ammo material, losing 1%
 *       floored with a minimum of one material, and changing a weapon unloads
 *       automatically.</li>
 * </ul>
 *
 * <p>The count lives in {@link G2Components#RESERVE} on the gun stack, so two
 * identical guns have two independent reserves (dual wield) and a reserve
 * travels with the gun through the inventory and the save.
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

	/**
	 * Reserve capacity for a weapon definition.
	 *
	 * <p>Computed from the definition's <b>base</b> magazine, never from the
	 * stack's current magazine: the owner's ruling is that swapping in a larger or
	 * shorter magazine attachment must not change the reserve, and the definition
	 * is the only value that cannot be moved by attachments.
	 */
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
	 * Material a non-empty unload loses: 1% floored, but never less than one.
	 *
	 * <p>Measured in <b>material</b>, not in rounds, because that is the unit the
	 * press charges in. Measuring it in rounds and then paying one material per
	 * round let a 3-for-6 press be undone at a profit.
	 */
	public static int unloadLoss(int materialValue) {
		EconomyRules.Unload rule = GameplayData.economyRules().unload();
		return unloadLoss(materialValue, rule.lossPercent(), rule.minimumLoss());
	}

	/** Pure form of {@link #unloadLoss(int)} so the rounding rule is unit-testable. */
	public static int unloadLoss(int materialValue, double lossPercent, int minimumLoss) {
		if (materialValue <= 0) {
			return 0;
		}
		int floored = (int) Math.floor(materialValue * lossPercent / 100.0);
		return Math.max(minimumLoss, floored);
	}

	/**
	 * Material returned when {@code rounds} reserve rounds are unloaded.
	 *
	 * <p>Converted at the press's own ratio first, so pressing and unloading is
	 * never profitable: 6 rounds at a 3-for-6 press are worth 3 material, minus
	 * the loss makes 2.
	 */
	public static int unloadReturn(int rounds) {
		return unloadReturn(rounds, GameplayData.economyRules().press(),
				GameplayData.economyRules().unload().lossPercent(),
				GameplayData.economyRules().unload().minimumLoss());
	}

	/** Pure form of {@link #unloadReturn(int)}. */
	public static int unloadReturn(int rounds, EconomyRules.Press press, double lossPercent, int minimumLoss) {
		if (rounds <= 0) {
			return 0;
		}
		int worth = (int) Math.floor(press.materialFor(rounds));
		return Math.max(0, worth - unloadLoss(worth, lossPercent, minimumLoss));
	}

	/**
	 * What one unload produced.
	 *
	 * <p>Rounds removed and material returned are reported separately: a single
	 * round is worth less than one material at the press ratio, so an unload can
	 * legitimately clear the reserve and pay nothing. Callers decide success from
	 * {@link #roundsRemoved()}, not from the payout.
	 *
	 * @param roundsRemoved reserve rounds taken out of the gun
	 * @param material      material points granted
	 */
	public record Unloaded(int roundsRemoved, int material) {
		/** True when something was actually unloaded, even if it paid nothing. */
		public boolean changed() {
			return roundsRemoved > 0;
		}
	}

	/**
	 * Unloads a gun's reserve into ammo material (scrap points).
	 *
	 * <p>Used by two paths that must agree: the automatic unload when a weapon
	 * leaves its slot (owner's ruling: 更换枪械时自动退弹) and the manual unload at
	 * the press. The reserve is zeroed, so a second unload is a no-op rather than a
	 * second payout.
	 */
	public static Unloaded unload(ServerPlayer player, ItemStack gun) {
		int rounds = of(gun);
		if (rounds <= 0) {
			return new Unloaded(0, 0);
		}
		int returned = unloadReturn(rounds);
		set(gun, 0);
		if (returned > 0) {
			Economy.add(Profiles.get(player), EconomyRules.Currency.SCRAP, returned);
		}
		player.sendOverlayMessage(Component.literal("退弹 " + rounds + " 发 → 弹药原料 +" + returned
				+ "（损耗 " + (rounds - returned) + "）"));
		return new Unloaded(rounds, returned);
	}

	/**
	 * Adds rounds to the stack's reserve, capped at capacity.
	 *
	 * <p>Capping happens here rather than at the caller so no path (press, unload,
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

	/** Rounds the reload can draw; {@code unlimited} reserves never decrease. */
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

	/** One-line diagnostic, e.g. {@code 备弹 18/108}. */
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
