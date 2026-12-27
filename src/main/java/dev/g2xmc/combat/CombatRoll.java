package dev.g2xmc.combat;

import dev.g2xmc.talent.TalentActions;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearChannelMath;
import dev.g2xmc.net.MotionCuePayload;
import dev.g2xmc.skill.AyaKit;
import dev.g2xmc.skill.KitTools;
import dev.g2xmc.skill.TenKit;
import dev.g2xmc.skill.YukKit;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Combat roll and slide. Character passives hook here: Aya refills the current
 * gun, Mmj receives one free melee, and Ten steps at the adapted stamina cost
 * with self-owned invulnerability.
 *
 * <p>Protection is kept as a world-tick deadline in {@link SlideState}; the
 * vanilla {@code invulnerableTime} counter is never written.
 */
public final class CombatRoll {
	public static final int ROLL_INVULNERABLE_TICKS = 8;
	public static final int SLIDE_INVULNERABLE_TICKS = 6;
	public static final int ROLL_TICKS = 18;
	public static final int SLIDE_TICKS = 37;
	public static final double ROLL_SPEED = 0.39;
	public static final double SLIDE_SPEED = 0.46;
	public static final int COOLDOWN_TICKS = 20;

	/** Ten's original 200 stamina converted to MC 20. */
	public static final double TEN_STEP_STAMINA_COST = 200.0;
	/** Ten's step never exceeds the original 8-tick invulnerability. */
	public static final int TEN_STEP_INVULNERABLE_CAP = 8;
	/** Default grace period for Mmj's free melee after roll or slide. */
	public static final int MMJ_FREE_MELEE_TICKS = 20;

	private static final Map<UUID, Long> READY_AT = new HashMap<>();
	private static final Map<UUID, Long> FREE_MELEE_READY_AT = new HashMap<>();
	private static final Map<UUID, FallTrack> FALL_TRACK = new HashMap<>();

	private static final class FallTrack {
		double peakY;
		boolean airborne;
	}

	private CombatRoll() {
	}

	/** Shared by Ten's blink and ordinary directional rolls. */
	public static Vec3 dodgeDirection(ServerPlayer player) {
		return SlideMotion.direction(player, false);
	}

	/** Performs the plain roll. */
	public static boolean roll(ServerPlayer player) {
		return act(player, false);
	}

	/** Rolls, or slides when {@code slideWanted} and the player is sprinting. */
	public static boolean act(ServerPlayer player, boolean slideWanted) {
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		if (!CombatState.isActive(player.getUUID())) {
			player.sendOverlayMessage(Component.literal("不在战斗模式"));
			return false;
		}
		if (!ActionGate.canActWhileNotStunned(player) || YukKit.restricted(player)
				|| player.isPassenger()) {
			return false;
		}
		long now = level.getGameTime();
		if (remaining(player.getUUID(), now) > 0) {
			return false;
		}
		if (SlideState.busy(player)) {
			return false;
		}

		if (KitTools.is(player, "ten")) {
			if (!TenKit.blink(player)) {
				return false;
			}
			READY_AT.put(player.getUUID(), now + cooldownTicks(player));
			return true;
		}

		boolean slide = slideWanted && player.isSprinting();
		if (!SlideMotion.grounded(player)) {
			return false;
		}
		ServerConfig.Combat.Resources resources = ServerConfig.current().combat().resources();
		double cost = slide ? resources.slideCost() : resources.rollCost();
		if (!CombatResources.spendStamina(player, cost,
				dev.g2xmc.talent.TalentModifiers.effect(player, "s13_rolling_cost_gain%"))) {
			player.sendOverlayMessage(Component.literal("耐力不足 — 无法翻滚"));
			return false;
		}

		return startMotion(player, level, slide ? SlideMotion.direction(player, true) : dodgeDirection(player), slide, now);
	}

	private static boolean startMotion(ServerPlayer player, ServerLevel level, Vec3 direction, boolean slide, long now) {
		ServerConfig.Combat.Roll config = ServerConfig.current().combat().roll();
		READY_AT.put(player.getUUID(), now + cooldownTicks(player));

		double speed = slide ? config.slideSpeed() : config.speed();
		double vy = Math.min(0.0, player.getDeltaMovement().y);
		player.setDeltaMovement(direction.x * speed, vy, direction.z * speed);
		player.hurtMarked = true;

		int baseIFrames = slide ? config.slideInvulnerableTicks() : config.invulnerableTicks();
		int iFrames = slide ? baseIFrames
				: GearChannelMath.rollInvulnerableTicks(baseIFrames,
						GearBonus.value(player, GearChannelMath.ROLL_INVULNERABILITY));
		if (!slide) iFrames += TalentActions.rank(player, 56);
		TalentActions.afterRoll(player);
		SlideState.begin(player, slide, direction, speed, now, iFrames);
		MotionCuePayload.send(player, slide ? MotionCuePayload.SLIDE : MotionCuePayload.ROLL,
				SlideMotion.actionTicks(player, slide));

		if (KitTools.is(player, "aya")) {
			AyaKit.onRoll(player);
		}
		if (!slide && KitTools.is(player, "mmj")) {
			int ticks = mmjFreeMeleeTicks();
			if (ticks > 0) {
				FREE_MELEE_READY_AT.put(player.getUUID(), now + ticks);
			} else {
				FREE_MELEE_READY_AT.remove(player.getUUID());
			}
		}

		level.sendParticles(slide ? ParticleTypes.POOF : ParticleTypes.CLOUD,
				player.getX(), player.getY() + 0.2, player.getZ(),
				slide ? 6 : 4, 0.2, 0.06, 0.2, 0.025);
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS,
				slide ? 0.5f : 0.6f, slide ? 1.2f : 1.6f);
		return true;
	}

	/**
	 * Free landing roll. Non-forced calls require a tracked fall inside the
	 * configured mid-air band; {@code forceForward} is the explicit air-action
	 * landing and always rolls along the view direction.
	 */
	public static boolean land(ServerPlayer player, boolean forceForward) {
		if (player == null || !(player.level() instanceof ServerLevel level)) {
			return false;
		}
		if (!CombatState.isActive(player.getUUID()) || !player.isAlive() || player.isSpectator()) {
			return false;
		}
		if (!ActionGate.canActWhileNotStunned(player) || YukKit.restricted(player)
				|| player.isPassenger()) {
			return false;
		}
		if (!SlideMotion.grounded(player) || SlideState.busy(player)) {
			return false;
		}
		long now = level.getGameTime();
		if (!forceForward) {
			double drop = trackedFallDistance(player);
			if (drop < landMinDistance() || drop > landMaxDistance()) {
				return false;
			}
			if (remaining(player.getUUID(), now) > 0) {
				return false;
			}
		}
		Vec3 direction = forceForward ? forwardDirection(player) : SlideMotion.direction(player, false);
		return startMotion(player, level, direction, false, now);
	}

	/**
	 * Called by the combat tick for every active player. Advances slide posture,
	 * wall/landing stops and low-ceiling prone recovery.
	 */
	public static void tick(ServerPlayer player) {
		if (player != null) {
			trackFall(player);
			if (rolling(player) && consumeFreeMelee(player, player.level().getGameTime())) {
				QuickMelee.rollStrike(player);
			}
			SlideState.tick(player);
		}
	}

	/** The landing camera follows the entire roll, including the unprotected recovery. */
	public static boolean rolling(ServerPlayer player) {
		return SlideState.busy(player) && !SlideState.holdsLowPose(player);
	}

	/** Ticks left in the damage protection window, independent of movement duration. */
	public static long protectionRemaining(ServerPlayer player) {
		return SlideState.protectionRemaining(player.getUUID(), player.level().getGameTime());
	}

	public static boolean isProtected(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		return SlideState.protectedAt(player.getUUID(), player.level().getGameTime());
	}

	private static int mmjFreeMeleeTicks() {
		double raw = KitTools.tune("mmj.roll_free_melee_ticks", MMJ_FREE_MELEE_TICKS);
		if (!Double.isFinite(raw)) {
			raw = MMJ_FREE_MELEE_TICKS;
		}
		return (int) Math.max(0.0, Math.min(200.0, Math.round(raw)));
	}

	private static void trackFall(ServerPlayer player) {
		UUID id = player.getUUID();
		if (!CombatState.isActive(id) || !player.isAlive() || player.isSpectator()) {
			FALL_TRACK.remove(id);
			return;
		}
		double y = player.getY();
		FallTrack track = FALL_TRACK.get(id);
		if (track == null) {
			track = new FallTrack();
			track.peakY = y;
			FALL_TRACK.put(id, track);
		}
		if (player.onGround() || player.isPassenger()) {
			track.airborne = false;
			track.peakY = y;
			return;
		}
		track.peakY = Math.max(track.peakY, y);
		track.airborne = true;
	}

	private static double trackedFallDistance(ServerPlayer player) {
		FallTrack track = FALL_TRACK.get(player.getUUID());
		if (track == null || !track.airborne) {
			return -1.0;
		}
		return Math.max(0.0, track.peakY - player.getY());
	}

	private static Vec3 forwardDirection(ServerPlayer player) {
		Vec3 look = player.getLookAngle();
		Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
		if (horizontal.lengthSqr() > 1.0E-6) {
			return horizontal.normalize();
		}
		Vec3 direction = Vec3.directionFromRotation(0.0f, player.getYRot());
		Vec3 yaw = new Vec3(direction.x, 0.0, direction.z);
		if (yaw.lengthSqr() > 1.0E-8) {
			return yaw.normalize();
		}
		return new Vec3(0.0, 0.0, 1.0);
	}

	private static double landMinDistance() {
		double raw = KitTools.tune("roll.land_min_distance", 4.0);
		return Double.isFinite(raw) ? Math.max(0.0, raw) : 4.0;
	}

	private static double landMaxDistance() {
		double min = landMinDistance();
		double raw = KitTools.tune("roll.land_max_distance", 8.0);
		if (!Double.isFinite(raw)) {
			raw = 8.0;
		}
		return Math.max(min, raw);
	}

	/** Fall-damage multiplier applied when the landing roll started this hit. */
	public static double landingDamageMultiplier() {
		double raw = KitTools.tune("roll.land_damage_multiplier", 0.5);
		if (!Double.isFinite(raw)) {
			raw = 0.5;
		}
		return Math.max(0.0, Math.min(1.0, raw));
	}

	/** Consumes Mmj's pending free melee, if it is still inside the grace window. */
	static boolean consumeFreeMelee(ServerPlayer player, long gameTime) {
		Long readyAt = FREE_MELEE_READY_AT.remove(player.getUUID());
		return readyAt != null && readyAt > gameTime;
	}

	public static int cooldownTicks(ServerPlayer player) {
		var state = dev.g2xmc.player.Profiles.get(player).current();
		double percent = dev.g2xmc.stats.StatMath.channel(
				dev.g2xmc.player.EffectiveStats.of(player, state),
				dev.g2xmc.stats.StatChannel.ROLL_COOLDOWN_PERCENT);
		int base = ServerConfig.current().combat().roll().cooldownTicks();
		return (int) Math.max(1, Math.round(base * (1.0 + percent)));
	}

	public static long remaining(UUID player, long gameTime) {
		return Math.max(0L, READY_AT.getOrDefault(player, 0L) - gameTime);
	}

	/** Called on combat exit/character switch: drops the pending action and free melee. */
	public static void clearFreeStrike(UUID player) {
		FREE_MELEE_READY_AT.remove(player);
		SlideState.clear(player);
		FALL_TRACK.remove(player);
	}

	public static int clear(UUID player) {
		FREE_MELEE_READY_AT.remove(player);
		SlideState.clear(player);
		FALL_TRACK.remove(player);
		return READY_AT.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = READY_AT.size();
		READY_AT.clear();
		FREE_MELEE_READY_AT.clear();
		FALL_TRACK.clear();
		SlideState.clearAll();
		return dropped;
	}
}
