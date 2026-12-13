package dev.g2xmc.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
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
		// Creeper.tick advances the fuse before returning. Drop a target that went
		// down in this tick before that advance, or it can explode exactly on the
		// transition tick; the running SwellGoal cache is stopped in the hook.
		if (!this.level().isClientSide()) {
			Necromorphs.dropDownedTarget(this);
		}
		super.tick();
	}

	/** Stops a cached SwellGoal so it cannot re-primed the fuse after the target drop. */
	void stopSwellGoal() {
		for (WrappedGoal goal : this.goalSelector.getAvailableGoals()) {
			if (goal.isRunning() && goal.getGoal() instanceof SwellGoal) {
				goal.stop();
			}
		}
	}
}
