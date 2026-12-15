package dev.g2xmc.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.level.Level;

/** Necromorph converted from a skeleton: keeps the bow and shoots from range. */
public class NecromorphSkeleton extends Skeleton implements NecromorphMob {
	public NecromorphSkeleton(EntityType<? extends Skeleton> type, Level level) {
		super(type, level);
		Necromorphs.init(this, Variant.RANGED);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		// S6-2 (D101): remove only the wide-area auto-target goals; HurtByTargetGoal stays.
		this.targetSelector.removeAllGoals(Necromorphs::isWideAreaTargetGoal);
		this.goalSelector.addGoal(1, new InvestigateNoiseGoal(this));
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return Necromorphs.canAttack(target) && super.canAttack(target);
	}

	@Override
	public void setTarget(LivingEntity target) {
		if (Necromorphs.blocksTargetAcquisition(this, target)) {
			return;
		}
		super.setTarget(target);
	}

	@Override
	public void releaseTargetGoals() {
		Necromorphs.stopRunningTargetGoals(this.targetSelector);
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.level().isClientSide()) {
			Necromorphs.dropDownedTarget(this);
		}
	}
}
