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
		Necromorphs.addTargets(this, this.targetSelector);
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return Necromorphs.canAttack(target) && super.canAttack(target);
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.level().isClientSide()) {
			Necromorphs.dropDownedTarget(this);
		}
	}
}
