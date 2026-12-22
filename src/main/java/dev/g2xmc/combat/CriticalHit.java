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

/**
 * Critical hits and backstabs (plan v5 §6).
 *
 * <h2>Crit sources</h2>
 * <ul>
 *   <li>base chance — DEX feeds {@code gun_crit_chance} / {@code melee_crit_chance};</li>
 *   <li>weak point — a hit inside the top of the target's bounding box
 *       ({@link #WEAK_POINT_HEIGHT}) always crits. G2 identifies limbs and sacs
 *       per mob; with no per-mob decoded data the height band is the documented
 *       approximation, and the constant is the only parameter;</li>
 *   <li>skill-guaranteed crits are a future caller responsibility.</li>
 * </ul>
 *
 * <h2>Backstab</h2>
 * Measured against the <em>target's</em> facing, not the attacker's: an attack
 * that arrives within {@link #BASE_BACKSTAB_ARC_DEGREES} of directly behind the
 * target deals {@link #BACKSTAB_MULTIPLIER}. It multiplies with a crit, so the
 * worst case is {@code 1.5 * 2.0}.
 *
 * <p>The angle maths is pure so the boundary cases are unit tested; only the
 * entity lookups need a world.
 */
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
		return angleFromForward >= 180.0 - arc / 2.0;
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
