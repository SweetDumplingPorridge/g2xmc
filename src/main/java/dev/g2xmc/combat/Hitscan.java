package dev.g2xmc.combat;

import dev.g2xmc.talent.TalentActions;
import java.util.List;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Hitscan resolution.
 *
 * <p>The original game is hitscan (no projectile entity except one boss skill),
 * so bullets travel instantly and only the nearest visible target is hit.
 *
 * <p>Armour piercing follows {@code 内容清单-v0.1.md} §2: AP rounds use a damage
 * type in {@code #minecraft:bypasses_armor}, everything else goes through the
 * vanilla armour formula with a fractional {@code armour_pierce}. The fraction is
 * modelled by splitting the damage: the pierced part is applied as AP (ignores
 * armour), the rest as a normal player attack. Vanilla rounds a hit to a whole
 * number of half-hearts, so very small fractions are folded into the normal
 * part rather than silently lost.
 */
public final class Hitscan {
	/** Damage type for the armour-ignoring part; registered from data/g2xmc/damage_type. */
	public static final ResourceKey<DamageType> AP_DAMAGE_TYPE = ResourceKey.create(
			Registries.DAMAGE_TYPE, G2xmc.id("gunshot_ap"));

	// Match vanilla LivingEntity.hasLineOfSight; a weapon's range only sets its damage curve.
	private static final double SIGHT_LIMIT = 128.0;

	/** Vanilla collider ray with no fluids. Never load terrain for a stray round. */
	private static BlockHitResult trace(Level level, LivingEntity player, Vec3 from, Vec3 to) {
		var ray = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player);
		return BlockGetter.traverseBlocks(from, to, ray, (context, pos) -> {
			var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
			if (chunk == null) {
				Vec3 edge = new AABB(pos).clip(from, to).orElse(from);
				return BlockHitResult.miss(edge, Direction.UP, pos.immutable());
			}
			var state = chunk.getBlockState(pos);
			if (state.isAir()) return null;
			return level.clipWithInteractionOverride(from, to, pos, context.getBlockShape(state, level, pos), state);
		}, context -> BlockHitResult.miss(to, Direction.UP, BlockPos.containing(to)));
	}

	private Hitscan() {
	}

	/** Signed 127ths of the offset. Moving the camera along its own axis leaves this line unchanged. */
	public static Vec3 shoulderOffset(float yaw, boolean downed, int side) {
		double amount = Math.clamp(side, -127, 127) / 127.0;
		return Vec3.directionFromRotation(0, yaw - 90).scale((downed ? 1.88 : .72) * amount)
				.add(0, (downed ? .62 : .12) * Math.abs(amount), 0);
	}

	private record Sight(Vec3 point, boolean hit) {}

	private static Sight sight(LivingEntity player, Vec3 start, Vec3 look) {
		var level = player.level();
		var block = trace(level, player, start, start.add(look.scale(SIGHT_LIMIT)));
		var first = firstHit(level, player, start, block.getLocation(), SIGHT_LIMIT);
		return first.target != null ? new Sight(first.point, true)
				: new Sight(block.getLocation(), block.getType() == HitResult.Type.BLOCK);
	}

	/** Only choose a direction here. The real shot still starts at the eye and must clear cover. */
	public static Vec3 shotDirection(LivingEntity player, int shoulder) {
		Vec3 look = player.getLookAngle();
		if (shoulder == 0) return look;
		return aimPoint(player, shoulder).subtract(player.getEyePosition()).normalize();
	}

	public static Vec3 aimPoint(LivingEntity player, int shoulder) {
		Vec3 look = player.getLookAngle().normalize();
		Vec3 eye = player.getEyePosition();
		Vec3 shift = shoulderOffset(player.getYRot(), player.hasAttached(Downed.WINDOW), shoulder);
		Vec3 start = eye.add(shift).subtract(look.scale(shift.dot(look)));
		Vec3 to = sight(player, start, look).point.subtract(eye);
		// Bound the correction when a wall or an entity intersects the shoulder itself.
		return eye.add(to).add(look.scale(Math.max(0, .5 - to.dot(look))));
	}

	/** HUD preview uses the same unspread shot, including intervening cover and exact hit boxes. */
	public static double sightDistance(LivingEntity player, int shoulder) {
		Vec3 eye = player.getEyePosition();
		var result = sight(player, eye, shotDirection(player, shoulder));
		return result.hit ? eye.distanceTo(result.point) : -1;
	}

	/** Explicitly bounded test/probe ray. Equipped weapons use fireWithFalloff. */
	public static boolean fire(ServerPlayer player, float damage, double range, double noise) {
		return fire(player, damage, range, noise, 0.0, 0.0);
	}

	/**
	 * Fires one round with no muzzle attachment factor.
	 *
	 * @param spreadDegrees cone half-angle in degrees; 0 means a perfectly straight shot
	 * @param armourPierce  fraction of the damage that ignores armour, 0..1
	 */
	public static boolean fire(ServerPlayer player, float damage, double range, double noise, double spreadDegrees,
			double armourPierce) {
		return fire(player, damage, range, noise, NoiseEvent.MAX_MULTIPLIER, spreadDegrees, armourPierce);
	}

	/**
	 * Fires one round, with the muzzle attachment's factor carried into the noise
	 * event instead of being pre-multiplied into the loudness.
	 *
	 * <p>The split matters (S5, D94): the bus stores {@code noise} and
	 * {@code noiseMultiplier} as separate fields of the event, so the model and the
	 * debug readout can tell "this gun is quiet" from "this shot was suppressed".
	 * Damage, range and armour piercing never look at the factor.
	 *
	 * @param noiseMultiplier factor on this shot's loudness from the mounted
	 *                        muzzle, in {@code (0, 1]}; exactly {@code 1.0} when
	 *                        the gun has no muzzle attachment
	 * @param spreadDegrees   cone half-angle in degrees; 0 means a perfectly straight shot
	 * @param armourPierce    fraction of the damage that ignores armour, 0..1
	 */
	public static boolean fire(ServerPlayer player, float damage, double range, double noise, double noiseMultiplier,
			double spreadDegrees, double armourPierce) {
		return fire(player, damage, range, noise, noiseMultiplier, spreadDegrees, armourPierce, AmmoKind.DEF, 0, 0);
	}

	public static boolean fire(ServerPlayer player, float damage, double range, double noise, double noiseMultiplier,
			double spreadDegrees, double armourPierce, AmmoKind ammo, double critBonus, double critDamage) {
		return resolve(player, damage, range, range, null, noise, noiseMultiplier, spreadDegrees, armourPierce,
				ammo, critBonus, critDamage, 0, null);
	}

	public static boolean fireWithFalloff(ServerPlayer player, float damage, double baseRange, double noise,
			double noiseMultiplier, double spreadDegrees, double armourPierce, AmmoKind ammo, double critBonus,
			double critDamage) {
		return fireWithFalloff(player, damage, baseRange, noise, noiseMultiplier, spreadDegrees, armourPierce,
				ammo, critBonus, critDamage, 0);
	}

	static boolean fireWithFalloff(ServerPlayer player, float damage, double baseRange, double noise,
			double noiseMultiplier, double spreadDegrees, double armourPierce, AmmoKind ammo, double critBonus,
			double critDamage, int shoulder) {
		return fireWithFalloff(player, damage, baseRange, noise, noiseMultiplier, spreadDegrees, armourPierce,
				ammo, critBonus, critDamage, shoulder, null);
	}

	static boolean fireWithFalloff(ServerPlayer player, float damage, double baseRange, double noise,
			double noiseMultiplier, double spreadDegrees, double armourPierce, AmmoKind ammo, double critBonus,
			double critDamage, int shoulder, HandheldAim.Muzzle muzzle) {
		return resolve(player, damage, baseRange, SIGHT_LIMIT, GameplayData.rangeModel(), noise,
				noiseMultiplier, spreadDegrees, armourPierce, ammo, critBonus, critDamage, shoulder, muzzle);
	}

	public record Preview(Vec3 point, boolean hit, boolean blocked) {}

	private record Flight(Vec3 start, BlockHitResult block, Contact first, boolean obstructed) {
		Vec3 point() { return first.target == null ? block.getLocation() : first.point; }
	}

	private static Flight segment(LivingEntity player, Vec3 start, Vec3 end, boolean near) {
		var level = player.level();
		var block = trace(level, player, start, end);
		var first = firstHit(level, player, start, block.getLocation(), start.distanceTo(end) + 1e-7);
		boolean clipped = block.getType() == HitResult.Type.BLOCK || block.getLocation().distanceToSqr(end) > 1e-10;
		return new Flight(start, block, first, near && clipped && first.target == null);
	}

	/** Check both short segments before applying dispersion. Never start a ray beyond cover. */
	private static Flight flight(LivingEntity player, HandheldAim.Muzzle m, Vec3 dir, double range) {
		if (m == null) {
			Vec3 eye = player.getEyePosition();
			return segment(player, eye, eye.add(dir.scale(range)), false);
		}
		var grip = segment(player, m.eye(), m.pivot(), true);
		if (grip.obstructed || grip.first.target != null) return grip;
		var barrel = segment(player, m.pivot(), m.tip(), true);
		if (barrel.obstructed || barrel.first.target != null) return barrel;
		// Intersect the displaced muzzle ray with the old eye-centred sight sphere.
		Vec3 delta = m.tip().subtract(m.eye());
		double b = delta.dot(dir);
		double distance = Math.sqrt(Math.max(0, b*b + range*range - delta.lengthSqr())) - b;
		return segment(player, m.tip(), m.tip().add(dir.scale(distance)), false);
	}

	public static Preview preview(LivingEntity player, HandheldAim.Muzzle m) {
		var ray = flight(player, m, m.forward(), SIGHT_LIMIT);
		return new Preview(ray.point(), ray.first.target != null || ray.block.getType() == HitResult.Type.BLOCK,
				ray.obstructed);
	}

	public static boolean clear(LivingEntity player, Vec3 start, Vec3 end) {
		var block = trace(player.level(), player, start, end);
		return block.getType() == HitResult.Type.MISS && block.getLocation().distanceToSqr(end) < 1e-10;
	}

	/** A photo is an area attack. Only solid obstacles stop the lens, never the first face in view. */
	public static boolean clearLens(LivingEntity player, HandheldAim.Muzzle lens) {
		return clear(player, lens.eye(), lens.pivot()) && clear(player, lens.pivot(), lens.tip());
	}

	private static boolean resolve(ServerPlayer player, float damage, double baseRange, double maxRange,
			GameplayData.RangeModel curve, double noise, double noiseMultiplier, double spreadDegrees, double armourPierce,
			AmmoKind ammo, double critBonus, double critDamage, int shoulder, HandheldAim.Muzzle muzzle) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 eye = player.getEyePosition();
		Vec3 axis = muzzle == null ? shotDirection(player, shoulder) : muzzle.forward();
		var ray = flight(player, muzzle, applySpread(player, axis, spreadDegrees), maxRange);
		if (muzzle != null) WeaponAimState.fired(player, ray.point());
		var blockHit = ray.block;
		Vec3 end = blockHit.getLocation();
		var first = ray.first;
		LivingEntity target = first.target;
		Vec3 hit = first.point;
		if (target != null) {
			// Where the round actually landed decides whether it was a weak point.
			boolean weakPoint = WeakPoints.hit(target, ray.start, end, hit);
			boolean guaranteedCrit = ShootingPassives.firstAttackCrit(player);
			boolean crit = weakPoint
					|| guaranteedCrit
					|| player.getRandom().nextDouble() < CriticalHit.critChance(player, false) + critBonus + GunTalents.openSky(player);
			boolean backstab = TalentActions.backstab(player, target, muzzle == null ? player.position() : ray.start);
			double multiplier = CriticalHit.multiplier(crit, backstab, CriticalHit.critDamageBonus(player) + critDamage
					+ dev.g2xmc.talent.TalentModifiers.effect(player, "s12_shooting_Crit_DMG_gain%"));
			double hitDistance = eye.distanceTo(hit);
			double falloff = curve == null ? 1 : curve.falloffScale(hitDistance, baseRange);
			float dealt = dev.g2xmc.skill.NueKit.againstBoss(player, target,
					(float) (damage * multiplier * falloff * GunTalents.closeDamage(player, hitDistance)));
			boolean landed = applyDamage(level, player, target, dealt, armourPierce);
			if (landed) {
				dev.g2xmc.entity.FieldCompanion.alert(player, target);
				dev.g2xmc.net.ShotHitPayload.of(crit, weakPoint, backstab, hit).send(player);
				ShootingPassives.onBulletHit(player);
				GunTalents.landed(player, target, hitDistance, dealt, ammo);
				if (ammo == AmmoKind.FIRE) {
					target.igniteForSeconds((float) (3 * (1 + dev.g2xmc.talent.TalentModifiers.effect(player,
							"S_19_S_bullet_effect_gain%"))));
				}
			}
			G2xmc.LOGGER.debug("hitscan hit {} crit={} (weak={}) backstab={} x{} = {}",
					target.getName().getString(), crit, weakPoint, backstab, multiplier,
					dealt);
		} else if (blockHit.getType() == HitResult.Type.BLOCK) {
			// Use the state before a lethal shot removes a cage. Keep the chips on the exposed face.
			var state = level.getBlockState(blockHit.getBlockPos());
			Vec3 point = end.relative(blockHit.getDirection(), .025);
			var chips = new BlockParticleOption(ParticleTypes.BLOCK, state);
			level.sendParticles(chips, point.x, point.y, point.z, 5, .035, .035, .035, .09);
			if (player.blockPosition().distToCenterSqr(point) >= 32 * 32) {
				level.sendParticles(player, chips, true, false, point.x, point.y, point.z, 5, .035, .035, .035, .09);
			}
			double scale = curve == null ? 1 : curve.falloffScale(eye.distanceTo(end), baseRange);
			dev.g2xmc.block.NecromorphSpawnerBlockEntity.strike(player, blockHit, damage * scale);
		}

		// The single bus entry for a gunshot (S5, D94). The muzzle factor travels in
		// the event, so a suppressed and an unsuppressed shot are the same event with
		// a different field — not two call paths with different arithmetic.
		NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.FIRE, noise, noiseMultiplier));
		G2xmc.LOGGER.debug("hitscan by {} targets={} spread={} ap={}", player.getName().getString(),
				first.candidates, spreadDegrees, armourPierce);
		return true;
	}

	/**
	 * Applies the pierced and unpierced portions separately so the armour formula
	 * sees only the part it should.
	 *
	 * <p>The two portions are also the two <em>categories</em> the damage pipeline
	 * classifies: both are ranged ({@link DamageKind#BULLET} and
	 * {@link #AP_DAMAGE_TYPE} are mapped to {@link DamageKind#RANGED}), while only
	 * the AP half is in {@code #minecraft:bypasses_armor}. Using
	 * {@code playerAttack} for the normal half — as this method used to — made the
	 * pipeline read it as melee, so the shield's ranged efficiency and the plate's
	 * melee efficiency were applied to gunfire.
	 */
	private static boolean applyDamage(ServerLevel level, LivingEntity player, LivingEntity target, float damage,
			double armourPierce) {
		// Vanilla halves existing horizontal velocity even for a tiny knockback.
		// Let the first round move an elite. While the hurt animation is playing,
		// preserve pursuit through subsequent rounds (including both AP portions).
		Vec3 pursuit = target.hurtTime > 0 && target instanceof Mob mob
				&& mob instanceof NecromorphMob && Necromorphs.isElite(mob) ? mob.getDeltaMovement() : null;
		double clamped = Math.max(0.0, Math.min(1.0, armourPierce));
		float pierced = clamped == 1.0 ? damage : (float) Math.floor(damage * clamped);
		float normal = damage - pierced;
		boolean hit = false;
		if (pierced >= 1.0f) {
			DamageSource ap = level.damageSources().source(AP_DAMAGE_TYPE, player);
			hit |= CombatDamage.hurt(level, target, ap, pierced);
		} else {
			normal = damage;
		}
		if (normal > 0.0f) {
			// Not AP: vanilla armour still applies to non-combat targets, because
			// g2_bullet is absent from #minecraft:bypasses_armor.
			DamageSource bullet = level.damageSources().source(DamageKind.BULLET, player, player);
			hit |= CombatDamage.hurt(level, target, bullet, normal);
		}
		if (hit && pursuit != null && target.isAlive()) target.setDeltaMovement(pursuit);
		return hit;
	}

	/**
	 * Rotates the aim direction by up to {@code spreadDegrees} inside a random
	 * cone. Uses the player's own random source so the result is deterministic
	 * per-tick in tests that seed the server random.
	 */
	private static Vec3 applySpread(LivingEntity player, Vec3 look, double spreadDegrees) {
		if (spreadDegrees <= 0.0) {
			return look;
		}
		double radians = Math.toRadians(spreadDegrees);
		double angle = radians * Math.sqrt(player.getRandom().nextDouble());
		double around = player.getRandom().nextDouble() * Math.PI * 2.0;

		// Build a basis perpendicular to `look`.
		Vec3 up = Math.abs(look.y) > 0.99 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
		Vec3 right = look.cross(up).normalize();
		Vec3 realUp = right.cross(look).normalize();

		Vec3 offset = right.scale(Math.cos(around) * Math.sin(angle))
				.add(realUp.scale(Math.sin(around) * Math.sin(angle)));
		return look.scale(Math.cos(angle)).add(offset).normalize();
	}

	private record Contact(LivingEntity target, Vec3 point, double distanceSquared, int candidates) {}

	private static Contact firstHit(Level level, LivingEntity player, Vec3 eye, Vec3 end, double maxRange) {
		// Broad phase only: the inflated box may include entities the ray never
		// crosses, so the hit test below decides. Keeping the inflation means a
		// target whose hitbox straddles the line is still found.
		AABB box = new AABB(eye, end).inflate(1.0);
		List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box,
				e -> e != player && e.isAlive());

		// A shot hits the nearest entity whose hitbox the ray actually crosses,
		// measured along the ray up to the first obstruction. Selecting by
		// distance-to-eye (the old behaviour) let a mob 0.9 blocks off the line
		// absorb a shot aimed down the line.
		LivingEntity target = null;
		Vec3 hit = null;
		double nearest = Double.MAX_VALUE;
		double maxRangeSqr = maxRange * maxRange;
		for (LivingEntity candidate : candidates) {
			Vec3 point = candidate.getBoundingBox().clip(eye, end).orElse(null);
			if (point == null) {
				if (!candidate.getBoundingBox().contains(eye)) {
					continue;
				}
				// The muzzle is already inside the hitbox: point-blank hit.
				point = eye;
			}
			double along = point.distanceToSqr(eye);
			if (along > maxRangeSqr) {
				continue;
			}
			// The physical ray already ends at cover. Eye-to-eye visibility can reject an exposed torso.
			if (along < nearest) {
				nearest = along;
				target = candidate;
				hit = point;
			}
		}
		return new Contact(target, hit, nearest, candidates.size());
	}

	/** Check the intended line before spread and the actual shot afterwards. A blocked shot
	 * must not consume ammunition. A clear shot that misses does consume ammunition. */
	public static boolean clearShot(dev.g2xmc.entity.FieldCompanion unit, LivingEntity target) {
		return companionImpact(unit, target) != null;
	}

	/** First surface hit, or null if terrain, another entity or an unloaded chunk blocks this shot. */
	public static Vec3 companionImpact(dev.g2xmc.entity.FieldCompanion unit, LivingEntity target) {
		if (!(unit.level() instanceof ServerLevel level) || !unit.mayHarm(target)
				|| !level.hasChunksAt(unit.blockPosition(), target.blockPosition())) return null;
		Vec3 from = unit.getEyePosition(), to = target.getBoundingBox().getCenter();
		var first = firstHit(level, unit, from, trace(level, unit, from, to).getLocation(), from.distanceTo(to) + 1);
		return first.target == target ? first.point : null;
	}

	static boolean cover(ServerLevel level, dev.g2xmc.entity.FieldCompanion unit, LivingEntity intended,
			CompanionGun gun) {
		Vec3 eye = unit.getEyePosition();
		Vec3 center = intended.getBoundingBox().getCenter();
		double reach = eye.distanceTo(center) + 1;
		if (!level.hasChunksAt(unit.blockPosition(), intended.blockPosition())) return false;
		Vec3 line = trace(level, unit, eye, center).getLocation();
		if (firstHit(level, unit, eye, line, reach).target != intended) return false;
		var look = applySpread(unit, center.subtract(eye).normalize(), gun.spread(unit));
		Vec3 end = trace(level, unit, eye, eye.add(look.scale(reach))).getLocation();
		var first = firstHit(level, unit, eye, end, reach);
		if (first.target != null && first.target != intended) return false;
		if (!gun.consume()) return false;
		if (first.target != null) {
			boolean critical = unit.skills().firstStrike() || WeakPoints.hit(intended, eye, end, first.point)
					|| unit.getRandom().nextDouble() < gun.critChance();
			boolean rear = CriticalHit.behindMob(intended, unit.position(), TalentActions.rearRanks(unit.leader()));
			double scale = CriticalHit.multiplier(critical, rear, gun.critDamage())
					* GameplayData.rangeModel().falloffScale(Math.sqrt(first.distanceSquared), gun.range());
			var ammo = gun.ammo();
			float damage = (float)(gun.damage() * scale * WeaponActions.ammoDamage(ammo, gun.ammoBonus()));
			if (applyDamage(level, unit, intended, damage, ammo == AmmoKind.AP ? 1 : ammo == AmmoKind.HP ? 0 : gun.pierce())) {
				if (unit.skills().firstStrike()) unit.skills().reveal();
				if (ammo == AmmoKind.FIRE && unit.mayHarm(intended))
					intended.igniteForSeconds((float)(3 * (1 + gun.ammoBonus())));
				if (ammo != AmmoKind.DEF && ammo != AmmoKind.NS)
					unit.strike(intended, .03 * damage * TalentActions.companionRank(unit.leader(), 112));
				if (TalentActions.companionRank(unit.leader(), 97) > 0) {
					for (var other : level.getEntitiesOfClass(Mob.class, intended.getBoundingBox().inflate(1),
							m -> m != intended && m.distanceToSqr(intended) <= 1 && unit.mayHarm(m)))
						unit.strike(other, damage * .05);
				}
			}
		}
		return true;
	}
}
