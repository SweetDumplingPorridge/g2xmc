package dev.g2xmc.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.Level;

/** Necromorph converted from an enderman: keeps teleporting. */
public class NecromorphEnderman extends EnderMan implements NecromorphMob.Striker {
	private static final EntityDataAccessor<Long> STRIKE = SynchedEntityData.defineId(NecromorphEnderman.class, EntityDataSerializers.LONG);

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(STRIKE, -1L);
	}

	@Override
	public long strikeStart() {
		return entityData.get(STRIKE);
	}

	@Override
	public void strikeStart(long time) {
		entityData.set(STRIKE, time);
	}

	public NecromorphEnderman(EntityType<? extends EnderMan> type, Level level) {
		super(type, level);
		Necromorphs.init(this, Variant.STALKER);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		this.goalSelector.removeAllGoals(goal -> goal instanceof net.minecraft.world.entity.ai.goal.MeleeAttackGoal
				|| goal instanceof net.minecraft.world.entity.ai.goal.LeapAtTargetGoal);
		this.goalSelector.addGoal(2, new InfectedStrikeGoal(this, Variant.STALKER));
		// S6-2 (D101): remove only the wide-area auto-target goal; the stare-to-anger
		// EndermanLookForPlayerGoal, HurtByTargetGoal and ResetUniversalAngerTargetGoal stay.
		this.targetSelector.removeAllGoals(Necromorphs::isWideAreaTargetGoal);
		this.goalSelector.addGoal(1, new InvestigateNoiseGoal(this));
	}

	@Override
	public float getVoicePitch() {
		float pitch = super.getVoicePitch();
		return Necromorphs.isElite(this) ? Variant.STALKER.elitePitch(pitch) : pitch;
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

	// Keep the stare/anger reaction but don't blink out of a committed strike.
	@Override
	protected boolean teleport() {
		return strikeStart() < 0 && super.teleport();
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.level().isClientSide()) {
			Necromorphs.dropDownedTarget(this);
		}
	}
}
