package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.data.WeaponDefinition;
import net.minecraft.server.level.ServerPlayer;

/**
 * Aim-down-sights state and the spread it resolves to (plan v5 §4.4).
 *
 * <p>Each weapon carries two cones — {@code spread_degrees} (hip) and
 * {@code spread_ads_degrees} (aimed) — and the aimed cone is reached over
 * {@link #RAISE_TICKS}. Interpolating in between is what stops ADS from being a
 * binary accuracy switch: the cone tightens as the sights come up.
 *
 * <p>The "fully aimed and still" rule collapses the random spread to zero. It is
 * <em>not</em> a "no spread" weapon: an aimed, moving player still gets the
 * aimed cone, because the requirement is about standing still while aiming.
 *
 * <p>State is per player and per slot: 情有独钟 can carry two identical main
 * weapons, and the plan explicitly leaves shared/independent ADS open
 * (plan v5 §10 question 3), so this implementation keeps them independent.
 */
public final class AimState {
	/** Ticks from pressing aim to a fully raised sight. */
	public static final int RAISE_TICKS = 4;
	/**
	 * Squared horizontal speed treated as "standing still". 0.05 blocks/tick:
	 * crouch-walking is already twice that, so only a genuinely stationary player
	 * gets the zero-spread rule.
	 */
	public static final double STILL_SPEED_SQR = 0.0025;

	private static final class Aim {
		int slot = -1;
		int elapsed;
		boolean aiming;
		boolean still;
	}

	private static final Map<UUID, Aim> AIM = new HashMap<>();

	private AimState() {
	}

	/**
	 * Turns aiming on or off for one slot.
	 *
	 * @return {@code true} when the state changed
	 */
	public static boolean setAiming(ServerPlayer player, int slot, boolean aiming) {
		// A downed player may fire the sidearm but cannot aim (plan v5 §4.4).
		if (aiming && (Downed.isDowned(player) || !CombatState.isActive(player.getUUID())
				|| ShootingPassives.noAds(player))) {
			return false;
		}
		Aim aim = AIM.computeIfAbsent(player.getUUID(), key -> new Aim());
		if (aim.slot != slot) {
			// Switching weapons drops the sights: a swap is not a way to keep them up.
			aim.slot = slot;
			aim.elapsed = 0;
		}
		if (aim.aiming == aiming) {
			return false;
		}
		aim.aiming = aiming;
		dev.g2xmc.character.Characters.applyAimSpeed(player, aiming);
		aim.elapsed = 0;
		return true;
	}

	public static boolean isAiming(ServerPlayer player, int slot) {
		Aim aim = AIM.get(player.getUUID());
		return aim != null && aim.aiming && aim.slot == slot;
	}

	/** 0 when the sights are down, 1 when fully raised. */
	public static double progress(ServerPlayer player, int slot) {
		Aim aim = AIM.get(player.getUUID());
		if (aim == null || !aim.aiming || aim.slot != slot) {
			return 0.0;
		}
		return Math.min(1.0, aim.elapsed
				/ (double) ServerConfig.current().combat().aim().raiseTicks());
	}

	/** Advances the raise timer. Called once per server tick for combat players. */
	public static void tick(ServerPlayer player) {
		Aim aim = AIM.get(player.getUUID());
		if (aim == null) {
			return;
		}
		// A downed player's sights drop immediately rather than freezing mid-raise.
		if (!aim.aiming || Downed.isDowned(player)) {
			clear(player);
			return;
		}
		boolean raising = aim.elapsed < ServerConfig.current().combat().aim().raiseTicks();
		if (raising) aim.elapsed++;
		boolean still = isStill(player);
		if (raising || still != aim.still) {
			aim.still = still;
			dev.g2xmc.net.WeaponHudPayload.sendIfChanged(player, true);
		}
	}

	/**
	 * Cone half-angle in degrees for the next shot.
	 *
	 * @param hip   {@code mc.spreadDegrees()}
	 * @param ads   {@code mc.spreadAdsDegrees()}
	 * @param raise {@link #progress}, 0..1
	 * @param still {@code true} when the player is standing still
	 */
	public static double spread(double hip, double ads, double raise, boolean still) {
		double clampedRaise = Math.max(0.0, Math.min(1.0, raise));
		if (still && clampedRaise >= 1.0) {
			return 0.0;
		}
		double aimed = Math.min(hip, Math.max(0.0, ads));
		return hip + (aimed - hip) * clampedRaise;
	}

	/** Spread for a live player and a specific weapon definition. */
	public static double spread(ServerPlayer player, int slot, WeaponDefinition.Mc mc) {
		return spread(player, slot, mc, 1.0);
	}

	/**
	 * Spread for a live player, with the aimed cone scaled by an optic.
	 *
	 * <p>The multiplier is applied to the <em>aimed</em> cone only, so it cannot
	 * tighten hip fire: at {@code raise == 0} the result is still exactly
	 * {@code mc.spreadDegrees()}, and the "fully aimed and still" rule above still
	 * collapses the result to zero. A multiplier of {@code 1.0} reproduces the
	 * pre-S4 numbers bit for bit (multiplication by 1.0 is exact), which is what
	 * keeps "no attachment means the old behaviour" true.
	 *
	 * @param adsMultiplier factor on {@code mc.spreadAdsDegrees()}, from the
	 *                      mounted optic; {@code 1.0} when there is none
	 */
	public static double spread(ServerPlayer player, int slot, WeaponDefinition.Mc mc, double adsMultiplier) {
		double raise = progress(player, slot);
		double ads = mc.spreadAdsDegrees() * adsMultiplier * ShootingPassives.adsSpreadScale(player);
		boolean still = isStill(player);
		double cone = spread(mc.spreadDegrees(), ads, raise, still);
		// Ten cannot raise sights. Scale the moving hip cone while leaving stationary fire unchanged.
		if (!still && ShootingPassives.noAds(player)) return cone * ShootingPassives.movementSpreadScale(player);
		if (raise < 1.0 || cone == 0.0) return cone;
		// At full aim only movement separates the current cone from the still one.
		double moving = cone * Math.max(0, 1 - dev.g2xmc.talent.TalentModifiers.effect(player,
				"s11_shooting_spread_movement_gain%"));
		return moving;
	}

	/** True when the player's horizontal speed is below {@link #STILL_SPEED_SQR}. */
	public static boolean isStill(ServerPlayer player) {
		return player.getDeltaMovement().horizontalDistanceSqr()
				<= ServerConfig.current().combat().aim().stillSpeedSqr();
	}

	public static boolean isAiming(ServerPlayer player) {
		Aim aim = AIM.get(player.getUUID());
		return aim != null && aim.aiming;
	}

	public static void clear(ServerPlayer player) {
		if (clear(player.getUUID()) != 0) dev.g2xmc.character.Characters.applyAimSpeed(player, false);
	}

	public static int clear(UUID player) {
		return AIM.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = AIM.size();
		AIM.clear();
		return dropped;
	}
}
