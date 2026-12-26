package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

/**
 * Weapon recoil: the muzzle kicks the view up and sideways, then the aim is
 * mostly returned over the next few ticks (plan v5 §4.3).
 *
 * <h2>Why a separate recovery pass</h2>
 * The plan asks for a kick that is applied in slices and recovers most of the
 * displacement within 2–3 ticks. Vanilla has no "float the view back" API, so
 * the kick is applied with a relative {@code forceSetRotation} and the recovery
 * applies the opposite fraction per tick until the remainder is negligible. The
 * remainder is tracked per player so a burst of shots stacks instead of each
 * shot cancelling the previous one.
 *
 * <p>The server tick runs in the same tick as the shot, so the shot tick holds
 * the kick before recovery starts; otherwise most of it is refunded before the
 * client renders the raise (#11).
 *
 * <p>Recovery is deliberately relative-only: it never snaps the view to an
 * absolute angle, so a player who pulls down while firing keeps their own aim
 * change and only loses the automatic part.
 *
 * <h2>Numbers</h2>
 * {@code Table_gun_data} has no recoil column, so the per-shot kick is an
 * authored anchor scaled by per-shot damage (see {@code weapons.json
 * #recoil_conversion}). Strength reduces it through the {@code recoil_percent}
 * channel.
 */
public final class Recoil {
	/** Fraction of the pending kick returned by each recovery tick. */
	public static final double RECOVERY_PER_TICK = 0.14;
	/** Below this many degrees the remaining kick is dropped instead of applied. */
	public static final double EPSILON_DEGREES = 0.01;
	/** Smallest permitted strength scaling, so the kick never inverts. */
	private static final double MIN_SCALE = 0.10;

	/** One shot's kick, in degrees; pitch is "view up". */
	public record Kick(double pitch, double yaw) {
	}

	private static final class Pending {
		double pitch;
		double yaw;
		boolean justKicked;
	}

	private static final Map<UUID, Pending> PENDING = new HashMap<>();

	private Recoil() {
	}

	/**
	 * Pure kick computation.
	 *
	 * @param vertical   the weapon's {@code recoil_vertical}
	 * @param horizontal the weapon's {@code recoil_horizontal}
	 * @param scale      strength scaling, {@code 1 + recoil_percent} clamped to >= 0.1
	 * @param upRoll     0..1 random draw for the vertical magnitude
	 * @param sideRoll   -1..1 random draw for the horizontal direction
	 */
	public static Kick kick(double vertical, double horizontal, double scale, double upRoll, double sideRoll) {
		double factor = Math.max(MIN_SCALE, scale);
		// The vertical draw keeps a burst from stacking into a perfect laser line:
		// each shot lands between 85% and 115% of the nominal kick.
		double pitch = vertical * factor * (0.85 + 0.30 * clamp01(upRoll));
		double yaw = horizontal * factor * clampSigned(sideRoll);
		return new Kick(pitch, yaw);
	}

	/** The remaining kick after one recovery tick. */
	public static double recover(double pending) {
		return pending * (1.0
				- ServerConfig.current().combat().recoil().recoveryPerTick());
	}

	/**
	 * Applies one shot's recoil to the player and records the pending recovery.
	 *
	 * <p>Pitch is negated because Minecraft's {@code xRot} grows downward: raising
	 * the view means subtracting.
	 */
	public static Kick apply(ServerPlayer player, WeaponDefinition.Mc mc) {
		if (mc.recoilVertical() <= 0 && mc.recoilHorizontal() <= 0) {
			return new Kick(0.0, 0.0);
		}
		CharacterState state = Profiles.get(player).current();
		double percent = StatMath.channel(EffectiveStats.of(player, state), StatChannel.RECOIL_PERCENT)
				+ dev.g2xmc.talent.TalentModifiers.value(state, StatChannel.RECOIL_PERCENT)
				+ (player.isShiftKeyDown() ? dev.g2xmc.talent.TalentModifiers.effect(state, "s11_shooting_recoil_crouch_gain%") : 0);
		double scale = (1.0 + percent) * ShootingPassives.recoilScale(player, AimState.isAiming(player));
		RandomSource random = player.getRandom();
		Kick kick = kick(mc.recoilVertical(), mc.recoilHorizontal(), scale,
				random.nextDouble(), random.nextDouble() * 2.0 - 1.0);
		if (kick.pitch() <= 0 && kick.yaw() == 0) {
			return kick;
		}
		player.forceSetRotation((float) kick.yaw(), true, (float) -kick.pitch(), true);
		Pending pending = PENDING.computeIfAbsent(player.getUUID(), key -> new Pending());
		pending.pitch += kick.pitch();
		pending.yaw += kick.yaw();
		pending.justKicked = true;
		return kick;
	}

	/**
	 * Returns most of the pending kick. Called once per server tick for players in
	 * combat mode.
	 *
	 * @return the pitch actually returned this tick, for logging/tests
	 */
	public static double tick(ServerPlayer player) {
		Pending pending = PENDING.get(player.getUUID());
		if (pending == null) {
			return 0.0;
		}
		if (Math.abs(pending.pitch) < EPSILON_DEGREES && Math.abs(pending.yaw) < EPSILON_DEGREES) {
			PENDING.remove(player.getUUID());
			return 0.0;
		}
		if (pending.justKicked) {
			pending.justKicked = false;
			return 0.0;
		}
		double recovery = ServerConfig.current().combat().recoil().recoveryPerTick();
		double returnPitch = pending.pitch * recovery;
		double returnYaw = pending.yaw * recovery;
		player.forceSetRotation((float) -returnYaw, true, (float) returnPitch, true);
		pending.pitch = recover(pending.pitch);
		pending.yaw = recover(pending.yaw);
		return returnPitch;
	}

	/** How much kick is still waiting to be returned, for tests and diagnostics. */
	public static double pendingPitch(UUID player) {
		Pending pending = PENDING.get(player);
		return pending == null ? 0.0 : pending.pitch;
	}

	public static int clear(UUID player) {
		return PENDING.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = PENDING.size();
		PENDING.clear();
		return dropped;
	}

	private static double clamp01(double value) {
		return Math.max(0.0, Math.min(1.0, value));
	}

	private static double clampSigned(double value) {
		return Math.max(-1.0, Math.min(1.0, value));
	}
}
