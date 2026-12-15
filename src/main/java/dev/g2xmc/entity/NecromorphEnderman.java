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
		// S6-2 (D101): remove only the wide-area auto-target goal; the stare-to-anger
		// EndermanLookForPlayerGoal, HurtByTargetGoal and ResetUniversalAngerTargetGoal stay.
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
