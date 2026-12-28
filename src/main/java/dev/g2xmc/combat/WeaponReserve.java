package dev.g2xmc.combat;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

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
 *       floored with a minimum of one material.</li>
 * </ul>
 *
 * <p>The count lives in {@link GunState#reserve()}, so two identical guns keep
 * two independent reserves (dual wield) and a reserve travels with the gun
 * through the armory and the save.
 */
public final class WeaponReserve {
	private WeaponReserve() {
	}

	public static AmmoReserve state(GunState gun) {
		if (gun == null || gun.isEmpty()) return AmmoReserve.EMPTY;
		AmmoReserve stored = gun.reserve();
		return stored != null ? stored : AmmoReserve.EMPTY;
	}

	private static void write(GunState gun, AmmoReserve reserve) {
		if (gun == null || gun.isEmpty()) return;
		gun.setReserve(reserve);
	}

	public static AmmoKind active(GunState gun) {
		return state(gun).active();
	}

	public static boolean select(GunState gun, AmmoKind kind) {
		if (gun == null || gun.isEmpty() || kind == null) return false;
		if (active(gun) == kind) return true;
		if (gun.loadedForModel(false) != 0) return false;
		WeaponDefinition def = gun.definition();
		if (def == null) return false;
		if (kind != AmmoKind.DEF && dev.g2xmc.data.AmmoPressRules.cost(def.id(), kind, 1, 0) == 0)
			return false;
		write(gun, state(gun).withActive(kind));
		return true;
	}

	public static int of(GunState gun) {
		var reserve = state(gun);
		return reserve.count(reserve.active());
	}

	public static void set(GunState gun, int rounds) {
		var reserve = state(gun);
		write(gun, reserve.withCount(reserve.active(), rounds));
	}

	public static boolean unlimited(WeaponDefinition def, int slot, GunState gun) {
		return active(gun) == AmmoKind.DEF && unlimited(def, slot);
	}

	public static int capacity(WeaponDefinition def, GunState gun) {
		return baseCapacity(def, gun);
	}

	public static int capacity(Player player, WeaponDefinition def, GunState gun) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return baseCapacity(def, gun);
		}
		int held = active(gun) == AmmoKind.DEF ? dev.g2xmc.player.Profiles.get(serverPlayer).loadout.committed(def.id()) : 0;
		return Math.max(0, AttachmentEffects.reserveCapacity(serverPlayer, baseCapacity(def, gun), def.id()) - held);
	}

	public static int capacity(Player player, WeaponDefinition def) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return capacity(def);
		}
		return Math.max(0, AttachmentEffects.reserveCapacity(serverPlayer, capacity(def), def.id())
				- dev.g2xmc.player.Profiles.get(serverPlayer).loadout.committed(def.id()));
	}

	private static int baseCapacity(WeaponDefinition def, GunState gun) {
		int base = capacity(def);
		return active(gun) == AmmoKind.NS ? base + def.mc().magazine() : base;
	}

	/**
	 * Reserve capacity for a weapon definition.
	 *
	 * <p>Computed from the definition's <b>base</b> magazine, never from the
	 * gun's current magazine: the owner's ruling is that swapping in a larger or
	 * shorter magazine attachment must not change the reserve, and the definition
	 * is the only value that cannot be moved by attachments.
	 */
	public static int capacity(WeaponDefinition def) {
		return GameplayData.economyRules().reserveCapacity(def.mc().magazine());
	}

	/**
	 * Whether this slot's reserve never depletes.
	 *
	 * @param slot the combat weapon slot, or a negative value for direct calls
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
	 * <p>Used by the manual unload at the press. Stowing a gun into the armory
	 * returns rounds to the player's reserve without this loss. The reserve is
	 * zeroed, so a second unload is a no-op rather than a second payout.
	 */
	public static Unloaded unload(ServerPlayer player, GunState gun) {
		var reserve = state(gun);
		int rounds = 0;
		int returned = 0;
		for (var entry : reserve.counts().entrySet()) {
			rounds = Math.addExact(rounds, entry.getValue());
			returned += dev.g2xmc.data.AmmoPressRules.refund(entry.getKey(), entry.getValue());
		}
		if (rounds <= 0) {
			return new Unloaded(0, 0);
		}
		if (returned > 0 && Profiles.get(player).scrap > Long.MAX_VALUE - returned) {
			player.sendOverlayMessage(Component.literal("弹药原料余额已满，备弹保留在枪内"));
			return new Unloaded(0, 0);
		}
		write(gun, AmmoReserve.EMPTY.withActive(reserve.active()));
		if (returned > 0) {
			Economy.add(Profiles.get(player), EconomyRules.Currency.SCRAP, returned);
		}
		player.sendOverlayMessage(Component.literal("退弹 " + rounds + " 发 → 弹药原料 +" + returned
				+ "（损耗 " + (rounds - returned) + "）"));
		return new Unloaded(rounds, returned);
	}

	/**
	 * Adds rounds to the gun's reserve, capped at capacity.
	 *
	 * <p>Capping happens here rather than at the caller so no path (press, unload,
	 * command, test) can push a reserve past the cap and make the value meaningless.
	 *
	 * @return how many rounds were actually stored
	 */
	public static int add(GunState gun, WeaponDefinition def, int rounds) {
		if (rounds <= 0 || gun == null || gun.isEmpty()) {
			return 0;
		}
		return add(gun, rounds, capacity(def, gun));
	}

	public static int add(Player player, GunState gun, WeaponDefinition def, int rounds) {
		if (rounds <= 0 || gun == null || gun.isEmpty()) {
			return 0;
		}
		return add(gun, rounds, capacity(player, def, gun));
	}

	private static int add(GunState gun, int rounds, int cap) {
		int current = of(gun);
		int stored = Math.min(rounds, Math.max(0, cap - current - gun.loadedForModel(true)));
		if (stored > 0) {
			set(gun, current + stored);
		}
		return stored;
	}

	/** Rounds the reload can draw; {@code unlimited} reserves never decrease. */
	public static int withdrawable(WeaponDefinition def, GunState gun, int slot) {
		return unlimited(def, slot, gun) ? def.mc().magazine() : of(gun);
	}

	/**
	 * Takes {@code rounds} out of the reserve.
	 *
	 * @return {@code false} (and no change) when the reserve cannot cover it
	 */
	public static boolean withdraw(WeaponDefinition def, GunState gun, int slot, int rounds) {
		if (rounds <= 0) {
			return true;
		}
		if (unlimited(def, slot, gun)) {
			return true;
		}
		int current = of(gun);
		if (current < rounds) {
			return false;
		}
		set(gun, current - rounds);
		return true;
	}

	/** One-line diagnostic, e.g. {@code 备弹 18/108}. */
	public static String describe(WeaponDefinition def, GunState gun, int slot) {
		if (unlimited(def, slot, gun)) {
			return "备弹 无限";
		}
		return active(gun).id() + " 备弹 " + of(gun) + "/" + capacity(def, gun);
	}

	public static String describe(Player player, WeaponDefinition def, GunState gun, int slot) {
		if (unlimited(def, slot, gun)) {
			return "备弹 无限";
		}
		return active(gun).id() + " 备弹 " + of(gun) + "/" + capacity(player, def, gun);
	}

	/** Convenience for callers that only have the rules object (tests). */
	public static int capacity(EconomyRules rules, WeaponDefinition def) {
		return rules.reserveCapacity(def.mc().magazine());
	}
}
