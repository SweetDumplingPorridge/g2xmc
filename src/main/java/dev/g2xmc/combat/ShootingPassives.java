package dev.g2xmc.combat;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.skill.KitTools;
import dev.g2xmc.skill.NueKit;
import dev.g2xmc.skill.TenKit;
import dev.g2xmc.skill.YukKit;
import net.minecraft.server.level.ServerPlayer;
/**
 * Combat-shooting passives. Character policy stays in the skill kits; this
 * class only applies that policy at the weapon, ammo, recoil, crit and noise
 * boundaries so every path uses the same rule.
 */
public final class ShootingPassives {
	public static final String RES = "res";
	public static final String TEN = "ten";
	public static final String NUE = "nue";
	public static final String YUK = "yuk";

	public static final double RES_SPEED_BONUS = 0.15;
	public static final double RES_ADS_SCALE = 0.85;
	public static final int RES_RELOAD_ULT_REDUCTION_TICKS = 40;

	public static final int TEN_REFILL_BASE_TICKS = 20;
	public static final int TEN_REFILL_ALONE_TICKS = 10;
	public static final double TEN_ALONE_CRIT_BONUS = 0.10;
	public static final double TEN_MOVEMENT_PENALTY_SCALE = 0.5;

	public static final double NUE_CRIT_DAMAGE_BONUS = 0.20;
	public static final double NUE_SCOPE_CRIT_DAMAGE_BONUS = 0.10;

	public static final double YUK_BRACED_RANGE_BONUS = 0.10;
	public static final double YUK_BRACED_RECOIL_REDUCTION = 0.10;
	public static final double YUK_BRACED_RELOAD_BONUS = 0.20;
	public static final double YUK_STILL_BONUS_CAP = 0.30;

	private ShootingPassives() {
	}

	// ---- Ten ----

	public static boolean tenAutoReloadOnly(ServerPlayer player, String weaponId) {
		return "revolve".equals(weaponId) && KitTools.is(player, TEN);
	}

	public static boolean tenUnlimited(ServerPlayer player, String weaponId) {
		return tenAutoReloadOnly(player, weaponId) && TenKit.unlimited(player);
	}

	public static boolean tenAlone(ServerPlayer player) {
		return KitTools.is(player, TEN) && TenKit.alone(player);
	}

	/** Ten's right click becomes a sidearm select instead of ADS. */
	public static boolean selectsSidearmOnAim(ServerPlayer player) {
		return KitTools.is(player, TEN);
	}

	public static boolean noAds(ServerPlayer player) {
		return KitTools.is(player, TEN);
	}

	public static double critChanceBonus(ServerPlayer player, boolean melee) {
		if (melee || !tenAlone(player)) {
			return 0.0;
		}
		return TEN_ALONE_CRIT_BONUS;
	}

	public static double movementSpreadScale(ServerPlayer player) {
		return KitTools.is(player, TEN) ? TEN_MOVEMENT_PENALTY_SCALE : 1.0;
	}

	public static int tenRefillIntervalTicks(boolean alone) {
		return alone ? TEN_REFILL_ALONE_TICKS : TEN_REFILL_BASE_TICKS;
	}

	public static int tenRefillIntervalTicks(ServerPlayer player) {
		return tenRefillIntervalTicks(tenAlone(player));
	}

	public static void onBulletHit(ServerPlayer player) {
		if (KitTools.is(player, NUE)) {
			NueKit.onAttack(player);
		} else if (KitTools.is(player, TEN)) {
			TenKit.onBulletHit(player);
		}
	}

	// ---- Res ----

	public static int magazineCapacity(ServerPlayer player, int capacity) {
		if (!KitTools.is(player, RES)) {
			return capacity;
		}
		return Math.max(1, (int)Math.round(capacity * (1.0 + RES_SPEED_BONUS)));
	}

	public static double swapSpeedBonus(ServerPlayer player) {
		return KitTools.is(player, RES) ? RES_SPEED_BONUS : 0.0;
	}

	public static double adsSpreadScale(ServerPlayer player) {
		return KitTools.is(player, RES) ? RES_ADS_SCALE : 1.0;
	}

	public static double reloadTimeScale(ServerPlayer player) {
		double speedBonus = 0.0;
		if (KitTools.is(player, RES)) {
			speedBonus += RES_SPEED_BONUS;
		}
		if (KitTools.is(player, YUK) && YukKit.braced(player)) {
			speedBonus += YUK_BRACED_RELOAD_BONUS + clampStillBonus(YukKit.stillBonus(player));
		}
		return speedBonus <= 0.0 ? 1.0 : 1.0 / (1.0 + speedBonus);
	}

	public static void onReloadCompleted(ServerPlayer player) {
		if (KitTools.is(player, RES) && KitTools.rank(player) >= 2) {
			KitTools.reduce(player, RES_RELOAD_ULT_REDUCTION_TICKS);
		}
	}

	// ---- Nue ----

	public static double critDamageBonus(ServerPlayer player, WeaponAttachments attachments) {
		if (!KitTools.is(player, NUE)) {
			return 0.0;
		}
		double bonus = NUE_CRIT_DAMAGE_BONUS;
		if (attachments != null && attachments.get(AttachmentSlot.OPTIC).isPresent()) {
			bonus += NUE_SCOPE_CRIT_DAMAGE_BONUS;
		}
		return bonus;
	}

	public static boolean ignoresSuppressorPenalties(ServerPlayer player) {
		return KitTools.is(player, NUE);
	}

	/** First landed attack while NueKit's guarantee is armed; consumed by the kit. */
	public static boolean firstAttackCrit(ServerPlayer player) {
		return KitTools.is(player, NUE) && NueKit.firstStrikeReady(player);
	}

	// ---- Yuk ----

	public static double yukRangeScale(boolean braced) {
		return braced ? 1.0 + YUK_BRACED_RANGE_BONUS : 1.0;
	}

	public static double yukRecoilScale(boolean braced) {
		return braced ? 1.0 - YUK_BRACED_RECOIL_REDUCTION : 1.0;
	}

	public static double yukFireRateScale(boolean braced, double stillBonus) {
		return braced ? 1.0 + clampStillBonus(stillBonus) : 1.0;
	}

	public static double yukReloadTimeScale(boolean braced, double stillBonus) {
		if (!braced) {
			return 1.0;
		}
		return 1.0 / (1.0 + YUK_BRACED_RELOAD_BONUS + clampStillBonus(stillBonus));
	}

	public static double rangeScale(ServerPlayer player) {
		if (!KitTools.is(player, YUK)) {
			return 1.0;
		}
		return yukRangeScale(YukKit.braced(player));
	}

	public static double fireRateScale(ServerPlayer player) {
		if (!KitTools.is(player, YUK)) {
			return 1.0;
		}
		return 1.0 + YukKit.fireRateBonus(player);
	}

	public static double recoilScale(ServerPlayer player, boolean aimed) {
		double scale = 1.0;
		if (aimed && KitTools.is(player, RES)) {
			scale *= RES_ADS_SCALE;
		}
		if (KitTools.is(player, YUK)) {
			scale *= yukRecoilScale(YukKit.braced(player));
		}
		return scale;
	}

	private static double clampStillBonus(double value) {
		if (!Double.isFinite(value) || value <= 0.0) {
			return 0.0;
		}
		return Math.min(YUK_STILL_BONUS_CAP, value);
	}

}
