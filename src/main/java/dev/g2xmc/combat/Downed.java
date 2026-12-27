package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.config.ServerConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The downed state: at 0 HP in combat mode the player is not dead yet.
 *
 * <p>G2 rule (plan v5 §1): at 0 HP a combat-mode player becomes invulnerable,
 * cannot aim down sights, may still fire the secondary weapon, moves very
 * slowly, and dies after the configured timeout (default {@link #TIMEOUT_TICKS},
 * 10 s) unless another combat-mode player is nearby, in which case they can be
 * revived. The active timings come from
 * {@code ServerConfig.current().combat().downed()} (D103); the public constants
 * on this class are the shipped defaults.
 *
 * <h2>Why health is set to 1 instead of 0</h2>
 * Vanilla treats {@code health <= 0} as dead and retries the death every tick, so
 * "0 HP but alive" cannot be represented by the health value. The downed flag is
 * the authority; health is pinned to {@link #FLOOR_HEALTH} so vanilla has nothing
 * to kill. Invulnerability then makes the remaining HP cosmetic.
 *
 * <p>Session-scoped like the other combat tables: leaving combat while downed is
 * treated as death, a respawn clears the state, and a disconnect drops it.
 */
public final class Downed {
	public static final Identifier SLOW_ID = G2xmc.id("downed/slow");
	/** Default timeout in ticks (10 s); overridden by {@code combat.downed.timeoutTicks}. */
	public static final int TIMEOUT_TICKS = 200;
	/** Health value used while downed; see the class comment. */
	public static final float FLOOR_HEALTH = 1.0f;
	/** Default revive fraction; overridden by {@code combat.downed.reviveHealthFraction}. */
	public static final double REVIVE_HEALTH_FRACTION = 0.20;
	/** Default ally radius in blocks; overridden by {@code combat.downed.allyRadius}. */
	public static final double ALLY_RADIUS = 8.0;
	/** Movement penalty while downed (additive-multiplied total); overridden by config. */
	public static final double SLOW_AMOUNT = -0.85;

	private static final Map<UUID, Integer> DOWNED = new HashMap<>();

	private Downed() {
	}

	public static boolean isDowned(UUID player) {
		return DOWNED.containsKey(player);
	}

	public static boolean isDowned(ServerPlayer player) {
		return isDowned(player.getUUID());
	}

	/** Puts a player into the downed state. Returns false when already downed. */
	public static boolean enter(ServerPlayer player) {
		if (isDowned(player)) {
			return false;
		}
		DOWNED.put(player.getUUID(), 0);
		dev.g2xmc.talent.TalentActions.onDowned(player);
		dev.g2xmc.skill.KitRuntime.clear(player);
		// S3: going down is an immediate cancel, not a condition the next eating
		// tick will notice. A same-tick down -> revive must not let the old request
		// resume and consume/heal once the player stands up again.
		CombatBackpack.close(player);
		ServerConfig.Combat.Downed downed = ServerConfig.current().combat().downed();
		player.setHealth((float) downed.floorHealth());
		player.setInvulnerable(true);
		// Going down drops the sights immediately (plan v5 §4.4: 倒地禁开镜).
		AimState.clear(player);
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(
					SLOW_ID, downed.slowAmount(),
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		player.sendOverlayMessage(Component.literal("倒地 — 等待救援"));
		return true;
	}

	/**
	 * Advances the downed timer.
	 *
	 * @return {@code true} when the timeout elapsed and the caller must kill the
	 *         player; this class never calls {@code die} on its own so the decision
	 *         stays testable
	 */
	public static boolean tick(ServerPlayer player) {
		return tick(player, hasNearbyAlly(player));
	}

	/**
	 * As {@link #tick(ServerPlayer)} with the ally check passed in, so tests do not
	 * have to reason about every other player on the server.
	 */
	public static boolean tick(ServerPlayer player, boolean allyNearby) {
		Integer ticks = DOWNED.get(player.getUUID());
		if (ticks == null) {
			return false;
		}
		// An ally nearby pauses the countdown: the rule is "10 s with no help".
		if (allyNearby) {
			DOWNED.put(player.getUUID(), 0);
			return false;
		}
		int next = ticks + 1;
		DOWNED.put(player.getUUID(), next);
		int timeoutTicks = ServerConfig.current().combat().downed().timeoutTicks();
		return next >= timeoutTicks;
	}

	/** True when another combat-mode player is close enough to revive. */
	public static boolean hasNearbyAlly(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		double allyRadius = ServerConfig.current().combat().downed().allyRadius();
		double radiusSquared = allyRadius * allyRadius;
		for (ServerPlayer other : level.players()) {
			if (other == player || !other.isAlive() || isDowned(other)) {
				continue;
			}
			if (!CombatState.isActive(other.getUUID())) {
				continue;
			}
			if (other.distanceToSqr(player) <= radiusSquared) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Revives a downed player.
	 *
	 * @return {@code true} when a revive actually happened
	 */
	public static boolean revive(ServerPlayer player, ServerPlayer reviver) {
		if (!isDowned(player)) {
			return false;
		}
		clear(player.getUUID());
		unrestrict(player);
		ServerConfig.Combat.Downed downed = ServerConfig.current().combat().downed();
		float restored = (float) Math.max(downed.floorHealth(),
				player.getMaxHealth() * downed.reviveHealthFraction());
		player.setHealth(Math.min(player.getMaxHealth(), restored));
		// The revive is a deliberate increase: without this the combat session's
		// per-tick regen rollback would force the player straight back to 1 HP.
		CombatSession.acceptHealth(player);
		player.sendOverlayMessage(Component.literal("被 " + reviver.getName().getString() + " 救起"));
		return true;
	}

	/** Ends the downed state and performs a real death (timeout). */
	public static void kill(ServerPlayer player) {
		clear(player.getUUID());
		unrestrict(player);
		if (player.isAlive() && player.level() instanceof ServerLevel level) {
			// ServerPlayer.die() sends the death packet/drops but does not set health
			// itself. Without this the client showed DeathScreen while the server
			// player stayed alive (issue #45: downed -> combat off).
			player.setHealth(0.0F);
			player.die(level.damageSources().generic());
		}
	}

	/** Drops the state without killing, for respawn and disconnect. */
	public static int clear(UUID player) {
		Integer removed = DOWNED.remove(player);
		return removed == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = DOWNED.size();
		DOWNED.clear();
		return dropped;
	}

	/** Removes the movement penalty and invulnerability; safe to call twice. */
	public static void unrestrict(ServerPlayer player) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.removeModifier(SLOW_ID);
		}
		player.setInvulnerable(false);
	}
}
