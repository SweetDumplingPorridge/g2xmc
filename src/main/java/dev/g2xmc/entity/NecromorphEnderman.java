package dev.g2xmc.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.Level;

/** Necromorph converted from an enderman: keeps teleporting. */
public class NecromorphEnderman extends EnderMan implements NecromorphMob {
	public NecromorphEnderman(EntityType<? extends EnderMan> type, Level level) {
		super(type, level);
		Necromorphs.init(this, Variant.STALKER);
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
