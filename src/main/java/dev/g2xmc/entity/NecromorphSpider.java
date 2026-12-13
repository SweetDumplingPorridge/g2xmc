package dev.g2xmc.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.Level;

/** Necromorph converted from a spider: keeps climbing and the leap. */
public class NecromorphSpider extends Spider implements NecromorphMob {
	public NecromorphSpider(EntityType<? extends Spider> type, Level level) {
		super(type, level);
		Necromorphs.init(this, Variant.MELEE);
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
