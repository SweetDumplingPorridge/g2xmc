package dev.g2xmc.combat;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Weak points and guaranteed/random criticals share one multiplier. A rear strike
 * multiplies it once. The configured height band is a fallback for unknown bodies. */
public final class CriticalHit {
	/** Crit multiplier before any {@code crit_damage} channel is added. */
	public static final double BASE_CRIT_MULTIPLIER = 1.5;
	/** Minimum height fraction inside the hitbox that counts as a weak point. */
	public static final double WEAK_POINT_HEIGHT = 0.75;
	/** Rear arc that counts as a backstab, centred on the target's back. */
	public static final double BASE_BACKSTAB_ARC_DEGREES = 60.0;
	/** Damage multiplier for a backstab. */
	public static final double BACKSTAB_MULTIPLIER = 1.5;

	private CriticalHit() {
	}

	/** Where on the target's hitbox the shot landed, as a 0..1 height fraction. */
	public static double heightFraction(AABB box, Vec3 hit) {
		double height = box.maxY - box.minY;
		if (height <= 0) {
			return 0.0;
		}
		return Math.max(0.0, Math.min(1.0, (hit.y - box.minY) / height));
	}

	/** True when the hit landed in the top band of the hitbox. */
	public static boolean isWeakPoint(LivingEntity target, Vec3 hit) {
		return isWeakPoint(target.getBoundingBox(), hit);
	}

	/** Entity-free form of {@link #isWeakPoint(LivingEntity, Vec3)}, so it is unit testable. */
	public static boolean isWeakPoint(AABB box, Vec3 hit) {
		return heightFraction(box, hit)
				>= ServerConfig.current().combat().damage().weakPointHeight();
	}

	/**
	 * Angle between the target's forward vector and the direction to the attacker,
	 * in degrees. 0 = attacker is straight ahead, 180 = straight behind.
	 *
	 * <p>Horizontal only: a shot from above the target's head is not a backstab.
	 */
	public static double angleFromForward(LivingEntity target, Vec3 attackerPosition) {
		Vec3 toAttacker = attackerPosition.subtract(target.position());
		Vec3 horizontal = new Vec3(toAttacker.x, 0.0, toAttacker.z);
		Vec3 look = target.getLookAngle();
		Vec3 forward = new Vec3(look.x, 0.0, look.z);
		if (horizontal.lengthSqr() < 1e-9 || forward.lengthSqr() < 1e-9) {
			return 0.0;
		}
		double cosine = Math.max(-1.0, Math.min(1.0,
				horizontal.normalize().dot(forward.normalize())));
		return Math.toDegrees(Math.acos(cosine));
	}

	/** True when an attack arriving {@code angleFromForward} degrees off the nose is behind the target. */
	public static boolean isBehind(double angleFromForward, double arcDegrees) {
		double arc = Math.max(0.0, Math.min(360.0, arcDegrees));
		return arc > 0 && angleFromForward >= 180.0 - arc / 2.0;
	}

	/** Talent 75 expands monsters' rear arc. Keep the player's incoming defense separate. */
	public static double mobRearArc(int bearers) {
		double base = ServerConfig.current().combat().damage().mobRearArcDegrees();
		if (base == 0 || bearers <= 0) return base;
		return Math.max(base, Math.min(210, base + 60 * Math.min(2, bearers)));
	}

	public static boolean behindMob(LivingEntity target, Vec3 source, int bearers) {
		double x = source.x - target.getX(), z = source.z - target.getZ();
		double length = Math.hypot(x, z);
		if (length < 1e-8) return false;
		double yaw = Math.toRadians(target.yBodyRot);
		double forward = (z * Math.cos(yaw) - x * Math.sin(yaw)) / length;
		double arc = mobRearArc(bearers);
		return arc > 0 && forward <= -Math.cos(Math.toRadians(arc / 2)) + 1e-9;
	}

	/** Backstab multiplier for a given angle; 1.0 outside the rear arc. */
	public static double backstabMultiplier(double angleFromForward) {
		ServerConfig.Combat.Damage damage = ServerConfig.current().combat().damage();
		return isBehind(angleFromForward, damage.backstabArcDegrees())
				? damage.backstabMultiplier() : 1.0;
	}

	public static double backstabMultiplier(LivingEntity target, Vec3 attackerPosition) {
		return backstabMultiplier(angleFromForward(target, attackerPosition));
	}

	/** Combined crit x backstab multiplier; both are checked once per hit. */
	public static double multiplier(boolean crit, boolean backstab, double critDamageBonus) {
		ServerConfig.Combat.Damage damage = ServerConfig.current().combat().damage();
		double critPart = crit ? damage.critMultiplier() + Math.max(0.0, critDamageBonus) : 1.0;
		double backPart = backstab ? damage.backstabMultiplier() : 1.0;
		return critPart * backPart;
	}

	/** Crit chance for a player's current stats, clamped by {@code stats.json} caps. */
	public static double critChance(ServerPlayer player, boolean melee) {
		var state = Profiles.get(player).current();
		var stats = EffectiveStats.of(player, state);
		StatChannel channel = melee
				? StatChannel.MELEE_CRIT_CHANCE_PERCENT
				: StatChannel.GUN_CRIT_CHANCE_PERCENT;
		double raw = StatMath.channel(stats, channel)
				+ dev.g2xmc.talent.TalentModifiers.value(state, channel);
		raw += dev.g2xmc.equipment.EquipmentSetBonuses.critChance(player, melee);
		raw += ShootingPassives.critChanceBonus(player, melee);
		return Math.max(0.0, Math.min(GameplayData.statCaps().critChance(), raw));
	}

	/** Extra crit damage from stats (the {@code 1.5 + bonus} term). */
	public static double critDamageBonus(ServerPlayer player) {
		var stats = EffectiveStats.of(player, Profiles.get(player).current());
		return Math.max(0.0, StatMath.channel(stats, StatChannel.CRIT_DAMAGE_PERCENT));
	}
}
