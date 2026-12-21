package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearChannelMath;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Combat roll and slide (plan v5 §4.9).
 *
 * <p>Sprint + roll key turns the move into a slide; the roll key alone rolls.
 * Both spend stamina, both grant a short invulnerability window, and both only
 * exist in combat mode. The dispatch itself is
 * {@link #act(ServerPlayer, boolean)}; {@link #roll(ServerPlayer)} is the plain
 * roll kept for commands and tests.
 *
 * <p>Implemented on the server by setting the player's delta movement, not by a
 * Mixin into {@code LivingEntity#travel}. Fabric has no player-movement event,
 * and `AGENTS.md` §4 asks for a Mixin only after proving no API exists; the
 * velocity approach uses only vanilla public API. Vanilla friction and collision
 * still apply, so neither move can tunnel through walls — the slide's extra
 * speed is a starting impulse that friction eats, which is what "前冲减速" means.
 *
 * <p>Not implemented: the lowered body profile of a slide. That is a camera/pose
 * change with no vanilla public API and no `src/main` equivalent; it needs client
 * work and is recorded as a gap instead of faking it with a swimming pose.
 *
 * <p><b>Configuration.</b> The speeds, invulnerability windows and base cooldown
 * read {@code ServerConfig.current().combat().roll()} (D104); the public
 * constants on this class are the shipped defaults.
 */
public final class CombatRoll {
	/** Default invulnerability granted by a roll, in ticks; overridden by {@code combat.roll.invulnerableTicks}. */
	public static final int ROLL_INVULNERABLE_TICKS = 8;
	/** Default invulnerability granted by a slide; overridden by {@code combat.roll.slideInvulnerableTicks}. */
	public static final int SLIDE_INVULNERABLE_TICKS = 6;
	/** Default horizontal speed in blocks/tick for a roll; overridden by {@code combat.roll.speed}. */
	public static final double ROLL_SPEED = 1.2;
	/** Default horizontal speed in blocks/tick for a slide; overridden by {@code combat.roll.slideSpeed}. */
	public static final double SLIDE_SPEED = 1.55;
	/** Default base cooldown before the {@code roll_cooldown_percent} channel applies; overridden by {@code combat.roll.cooldownTicks}. */
	public static final int COOLDOWN_TICKS = 20;

	private static final Map<UUID, Long> READY_AT = new HashMap<>();

	private CombatRoll() {
	}

	/**
	 * Performs the plain roll.
	 *
	 * @return {@code true} when a roll actually happened
	 */
	public static boolean roll(ServerPlayer player) {
		return act(player, false);
	}

	/**
	 * Rolls, or slides when {@code slideWanted} and the player is sprinting.
	 *
	 * @return {@code true} when the move happened
	 */
	public static boolean act(ServerPlayer player, boolean slideWanted) {
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		if (!CombatState.isActive(player.getUUID())) {
			player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("不在战斗模式"));
			return false;
		}
		// The downed check used to live only here; it is shared now so skill casting
		// and the combat actions cannot disagree (issue #25). Stun is included
		// because a roll is exactly the move a stagger should forbid.
		if (!ActionGate.canActWhileNotStunned(player)) {
			return false;
		}
		long now = level.getGameTime();
		if (remaining(player.getUUID(), now) > 0) {
			return false;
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
		horizontal = horizontal.normalize().scale(speed);

		// A roll adds a small hop so it reads as an evasive move; a slide stays on
		// the ground and keeps its forward momentum low.
		double vy = slide ? Math.min(0.0, player.getDeltaMovement().y)
				: Math.max(player.getDeltaMovement().y, 0.12);
		player.setDeltaMovement(horizontal.x, vy, horizontal.z);
		player.hurtMarked = true;
		int baseIFrames = slide ? config.slideInvulnerableTicks() : config.invulnerableTicks();
		int iFrames = slide ? baseIFrames
				: GearChannelMath.rollInvulnerableTicks(baseIFrames,
						GearBonus.value(player, GearChannelMath.ROLL_INVULNERABILITY));
		player.invulnerableTime = Math.max(player.invulnerableTime, iFrames);

		level.sendParticles(slide ? ParticleTypes.POOF : ParticleTypes.CLOUD,
				player.getX(), player.getY() + 0.2, player.getZ(),
				slide ? 24 : 18, 0.3, 0.1, 0.3, 0.05);
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS,
				slide ? 0.5f : 0.6f, slide ? 1.2f : 1.6f);
		return true;
	}

	/**
	 * Cooldown after {@code roll_cooldown_percent} (DEX): the channel is a
	 * reduction, so a negative value shortens the wait.
	 */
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

	public static int clear(UUID player) {
		return READY_AT.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = READY_AT.size();
		READY_AT.clear();
		return dropped;
	}
}
