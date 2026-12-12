package dev.g2xmc.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;

/** Necromorph converted from a creeper: keeps the fuse, detonates on death. */
public class NecromorphCreeper extends Creeper implements NecromorphMob {
	public NecromorphCreeper(EntityType<? extends Creeper> type, Level level) {
		super(type, level);
		Necromorphs.init(this, Variant.BOMBER);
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
