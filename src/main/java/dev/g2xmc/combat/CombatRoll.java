package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearChannelMath;
import dev.g2xmc.skill.AyaKit;
import dev.g2xmc.skill.KitTools;
import dev.g2xmc.skill.TenKit;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Combat roll and slide. Character passives hook here: Aya refills the current
 * gun, Mmj receives one free melee, and Ten steps at the adapted stamina cost
 * with invulnerability capped to the original 8-tick limit.
 */
public final class CombatRoll {
	public static final int ROLL_INVULNERABLE_TICKS = 8;
	public static final int SLIDE_INVULNERABLE_TICKS = 6;
	public static final double ROLL_SPEED = 1.2;
	public static final double SLIDE_SPEED = 1.55;
	public static final int COOLDOWN_TICKS = 20;

	/** Ten's original 200 stamina converted to MC 20. */
	public static final double TEN_STEP_STAMINA_COST = 200.0;
	/** Ten's step never exceeds the original 8-tick invulnerability. */
	public static final int TEN_STEP_INVULNERABLE_CAP = 8;
	/** Default grace period for Mmj's free melee after roll or slide. */
	public static final int MMJ_FREE_MELEE_TICKS = 20;

	private static final Map<UUID, Long> READY_AT = new HashMap<>();
	private static final Map<UUID, Long> FREE_MELEE_READY_AT = new HashMap<>();

	private CombatRoll() {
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
			player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("不在战斗模式"));
			return false;
		}
		if (!ActionGate.canActWhileNotStunned(player) || dev.g2xmc.skill.YukKit.restricted(player)) {
			return false;
		}
		long now = level.getGameTime();
		if (remaining(player.getUUID(), now) > 0) {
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
		ServerConfig.Combat.Resources resources = ServerConfig.current().combat().resources();
		double cost = slide ? resources.slideCost() : resources.rollCost();
		if (!CombatResources.spendStamina(player, cost,
				dev.g2xmc.talent.TalentModifiers.effect(player, "s13_rolling_cost_gain%"))) {
			player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("耐力不足 — 无法翻滚"));
			return false;
		}

		ServerConfig.Combat.Roll config = ServerConfig.current().combat().roll();
		READY_AT.put(player.getUUID(), now + cooldownTicks(player));

		Vec3 look = player.getLookAngle();
		Vec3 horizontal = new Vec3(look.x, 0, look.z);
		if (horizontal.lengthSqr() < 1.0E-4) {
			horizontal = Vec3.directionFromRotation(0, player.getYRot());
			horizontal = new Vec3(horizontal.x, 0, horizontal.z);
		}
		double speed = slide ? config.slideSpeed() : config.speed();
		horizontal = horizontal.normalize().scale(AyaKit.rollSpeed(player, speed));

		double vy = slide ? Math.min(0.0, player.getDeltaMovement().y)
				: Math.max(player.getDeltaMovement().y, 0.12);
		player.setDeltaMovement(horizontal.x, vy, horizontal.z);
		player.hurtMarked = true;

		int baseIFrames = slide ? config.slideInvulnerableTicks() : config.invulnerableTicks();
		int iFrames = slide ? baseIFrames
				: GearChannelMath.rollInvulnerableTicks(baseIFrames,
						GearBonus.value(player, GearChannelMath.ROLL_INVULNERABILITY));
		player.invulnerableTime = Math.max(player.invulnerableTime, iFrames);

		if (KitTools.is(player, "aya")) {
			AyaKit.onRoll(player);
		}
		if (KitTools.is(player, "mmj")) {
			int ticks = mmjFreeMeleeTicks();
			if (ticks > 0) {
				FREE_MELEE_READY_AT.put(player.getUUID(), now + ticks);
			} else {
				FREE_MELEE_READY_AT.remove(player.getUUID());
			}
		}

		level.sendParticles(slide ? ParticleTypes.POOF : ParticleTypes.CLOUD,
				player.getX(), player.getY() + 0.2, player.getZ(),
				slide ? 24 : 18, 0.3, 0.1, 0.3, 0.05);
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS,
				slide ? 0.5f : 0.6f, slide ? 1.2f : 1.6f);
		return true;
	}

	private static int mmjFreeMeleeTicks() {
		double raw = KitTools.tune("mmj.roll_free_melee_ticks", MMJ_FREE_MELEE_TICKS);
		if (!Double.isFinite(raw)) {
			raw = MMJ_FREE_MELEE_TICKS;
		}
		return (int) Math.max(0.0, Math.min(200.0, Math.round(raw)));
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

	/** Do not let toggling combat erase the roll cooldown. */
	public static void clearFreeStrike(UUID player) {
		FREE_MELEE_READY_AT.remove(player);
	}

	public static int clear(UUID player) {
		FREE_MELEE_READY_AT.remove(player);
		return READY_AT.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = READY_AT.size();
		READY_AT.clear();
		FREE_MELEE_READY_AT.clear();
		return dropped;
	}
}
