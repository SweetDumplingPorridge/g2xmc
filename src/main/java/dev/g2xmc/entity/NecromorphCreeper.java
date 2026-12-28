package dev.g2xmc.entity;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;

/** Necromorph converted from a creeper: keeps the fuse, detonates on death. */
public class NecromorphCreeper extends Creeper implements NecromorphMob {
	/**
	 * Whether this creeper has already claimed the one noise its fuse may emit
	 * (S5-2, D96).
	 *
	 * <p>The emission itself lives in {@code dev.g2xmc.mixin.server.CreeperMixin},
	 * because {@code Creeper#explodeCreeper} is private and 26.2 has no explosion
	 * callback; the flag lives here, on our own class, because "one explosion, one
	 * event" must be provable by a test rather than argued from the vanilla control
	 * flow. It is deliberately not persisted: a loaded creeper has not detonated.
	 */
	private boolean fuseNoiseEmitted;

	public NecromorphCreeper(EntityType<? extends Creeper> type, Level level) {
		super(type, level);
		Necromorphs.init(this, Variant.BOMBER);
	}

	/**
	 * Claims the single fuse-explosion noise this creeper may emit.
	 *
	 * <p>The counterpart of {@code NecromorphEntity}'s {@code exploded} flag: the
	 * fuse path reaches the injection point once today, but an entity can be ticked
	 * from more than one place (a test ticks it by hand), and a duplicate EXPLOSION
	 * would be a second 20-block retarget from one blast.
	 *
	 * @return {@code true} the first time only
	 */
	public boolean claimFuseNoise() {
		if (fuseNoiseEmitted) {
			return false;
		}
		fuseNoiseEmitted = true;
		return true;
	}

	/** Whether the fuse-explosion noise has already been emitted (S5-2, D96). */
	public boolean fuseNoiseEmitted() {
		return fuseNoiseEmitted;
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		// S6-2 (D101): remove only the wide-area auto-target goal; retaliation
		// (HurtByTargetGoal) and every other vanilla target goal stay.
		this.targetSelector.removeAllGoals(Necromorphs::isWideAreaTargetGoal);
		this.goalSelector.addGoal(1, new InvestigateNoiseGoal(this));
	}

	@Override
	public float getVoicePitch() {
		float pitch = super.getVoicePitch();
		return Necromorphs.isElite(this) ? Variant.BOMBER.elitePitch(pitch) : pitch;
	}

	// Vanilla uses a fixed pitch for this action instead of the voice hook.
	@Override
	public void playSound(SoundEvent event, float volume, float pitch) {
		super.playSound(event, volume, event == SoundEvents.CREEPER_PRIMED && Necromorphs.isElite(this) ? .94f : pitch);
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return Necromorphs.canAttack(this, target) && super.canAttack(target);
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
