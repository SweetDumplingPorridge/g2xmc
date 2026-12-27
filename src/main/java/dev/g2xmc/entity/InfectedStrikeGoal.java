package dev.g2xmc.entity;

import dev.g2xmc.G2xmc;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.phys.Vec3;

/**
 * Keep vanilla pursuit and damage, but commit to the original target and line
 * before impact. A miss, shield block or dodge consumes the entire swing.
 */
final class InfectedStrikeGoal extends MeleeAttackGoal {
	private static final AttributeModifier BRACE = new AttributeModifier(
			G2xmc.id("elite/charge"), 1, AttributeModifier.Operation.ADD_VALUE);
	private final NecromorphMob.Striker striker;
	private final Variant role;
	private LivingEntity marked;
	private Vec3 direction = Vec3.ZERO;
	private Vec3 arrival = Vec3.ZERO;
	private boolean spent;

	<T extends PathfinderMob & NecromorphMob.Striker> InfectedStrikeGoal(T body, Variant role) {
		super(body, 1, false);
		this.striker = body;
		this.role = role;
	}

	private boolean valid(LivingEntity target) {
		return target != null && target.isAlive() && target.level() == mob.level()
				&& !(target instanceof NecromorphMob) && !mob.isAlliedTo(target) && mob.canAttack(target);
	}

	@Override
	public boolean canUse() {
		return valid(mob.getTarget()) && super.canUse();
	}

	@Override
	public boolean canContinueToUse() {
		return valid(mob.getTarget()) && (marked == null ? super.canContinueToUse() : marked == mob.getTarget());
	}

	@Override
	public void stop() {
		reset();
		super.stop();
	}

	private void unbrace() {
		if (role == Variant.BRUTE) mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).removeModifier(BRACE);
	}

	private void reset() {
		unbrace();
		striker.strikeStart(-1);
		marked = null;
		spent = false;
	}

	@Override
	protected void checkAndPerformAttack(LivingEntity target) {
		if (!valid(target) || !mob.onGround()) return;
		double reach = switch (role) {
			case STALKER -> 9;
			case BRUTE -> 7;
			case LEAPER -> 4.7;
			default -> 2;
		};
		Vec3 delta = target.position().subtract(mob.position());
		if (delta.horizontalDistanceSqr() > reach * reach || Math.abs(delta.y) > 1.6 || !mob.hasLineOfSight(target)) return;
		marked = target;
		direction = new Vec3(delta.x, 0, delta.z).normalize();
		arrival = target.position().subtract(direction.scale(1.25));
		striker.strikeStart(mob.level().getGameTime());
		if (Necromorphs.isElite(mob)) {
			// A single positional tell, at commitment, never per tick or per hit.
			switch (role) {
				case BRUTE -> {
					mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).addOrUpdateTransientModifier(BRACE);
					mob.playSound(SoundEvents.RAVAGER_ATTACK, .84f, .63f);
					mob.playSound(SoundEvents.IRON_GOLEM_ATTACK, .46f, .72f);
				}
				case LEAPER -> mob.playSound(SoundEvents.PHANTOM_SWOOP, .54f, 1.57f);
				case STALKER -> mob.playSound(SoundEvents.WARDEN_TENDRIL_CLICKS, .65f, .71f);
				case MELEE -> mob.playSound(SoundEvents.VEX_CHARGE, .46f, .62f);
				default -> { } // Ranged and bomber have vanilla action cues.
			}
		}
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		if (marked == null) {
			super.tick();
			return;
		}
		if (marked != mob.getTarget() || !valid(marked)) {
			reset();
			return;
		}
		long elapsed = mob.level().getGameTime() - striker.strikeStart();
		mob.getNavigation().stop();
		mob.getLookControl().setLookAt(mob.getX() + direction.x * 4, mob.getEyeY(), mob.getZ() + direction.z * 4);
		if (elapsed >= role.duration()) {
			reset();
			return;
		}
		int frame = (int) elapsed - role.windup;
		if (frame < 0 || frame >= role.action || spent) return;
		switch (role) {
			case MELEE -> impact();
			case LEAPER -> {
				if (frame == 0) {
					double speed = Math.min(.57, mob.distanceTo(marked) * .13);
					mob.setDeltaMovement(direction.scale(speed).add(0, .37, 0));
				} else if ((frame >= 4 && mob.onGround()) || frame == role.action - 1) {
					if (mob.onGround()) impact();
				}
			}
			case BRUTE -> {
				Vec3 step = direction.scale(.67);
				if ((frame > 0 && mob.horizontalCollision) || !mob.level().noCollision(mob, mob.getBoundingBox().move(step))) {
					spent = true;
				} else if (mob.isWithinMeleeAttackRange(marked)) {
					impact();
				}
				mob.setDeltaMovement(0, mob.getDeltaMovement().y, 0);
				if (!spent) mob.setDeltaMovement(mob.getDeltaMovement().add(step));
				if (spent || frame == role.action - 1) unbrace();
			}
			case STALKER -> {
				// Blink to the near side of the saved position, never chase a dodge.
				if (frame == 0 && arrival.subtract(mob.position()).dot(direction) > .7 && mob.hasLineOfSight(marked)
						&& mob.level().noCollision(mob, mob.getBoundingBox().move(arrival.subtract(mob.position())))
						&& mob.level().getBlockState(net.minecraft.core.BlockPos.containing(arrival).below()).isSolid()) {
					mob.randomTeleport(arrival.x, arrival.y, arrival.z, true);
				}
				if (frame == role.action - 1) impact();
			}
			default -> throw new IllegalStateException("Not a close combat body: " + role);
		}
	}

	private void impact() {
		spent = true;
		mob.swing(InteractionHand.MAIN_HAND);
		Vec3 delta = marked.position().subtract(mob.position());
		double dot = delta.dot(direction);
		if ((delta.horizontalDistanceSqr() < .32 || dot > .76 * delta.horizontalDistance())
				&& mob.isWithinMeleeAttackRange(marked) && mob.hasLineOfSight(marked)) {
			mob.doHurtTarget(getServerLevel(mob), marked);
		}
	}
}
