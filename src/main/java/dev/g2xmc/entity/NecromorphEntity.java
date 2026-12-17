package dev.g2xmc.entity;

import java.util.List;

import dev.g2xmc.G2xmc;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import dev.g2xmc.combat.Downed;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Necromorph: one entity type, several behavioural variants.
 *
 * <p>Variant and elite flag are stored as entity tags so they persist in NBT
 * without custom serialisation, and a converted skeleton can keep shooting.
 */
public class NecromorphEntity extends Zombie implements RangedAttackMob, NecromorphMob {
	public static final String TAG_ELITE = "g2_elite";
	public static final String TAG_BOSS = "g2_boss";
	public static final String TAG_VARIANT_PREFIX = "g2_variant:";
	public static final String TAG_SOURCE_PREFIX = "g2_source:";

	public NecromorphEntity(EntityType<? extends NecromorphEntity> type, Level level) {
		super(type, level);
		this.xpReward = 8;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Zombie.createAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.MOVEMENT_SPEED, 0.24)
				.add(Attributes.FOLLOW_RANGE, 36.0)
				.add(Attributes.ARMOR, 2.0);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		// S6-2 (D101): the hearing state machine drives investigation movement and only
		// weak vision confirmation (or an existing combat target) writes setTarget.
		// No wide-area NearestAttackableTargetGoal is registered; HurtByTargetGoal stays
		// so a hit body still retaliates (Zombie.java registers it the same way).
		this.goalSelector.addGoal(1, new InvestigateNoiseGoal(this));
		this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
		this.goalSelector.addGoal(3, new RangedAttackGoal(this, 1.0, 40, 15.0f));
		this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0));
		this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0f));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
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
	public void performRangedAttack(LivingEntity target, float power) {
		if (variant() != Variant.RANGED) {
			return;
		}
		Arrow arrow = new Arrow(this.level(), this, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
		double dx = target.getX() - this.getX();
		double dy = target.getY(0.33) - arrow.getY();
		double dz = target.getZ() - this.getZ();
		double horizontal = Math.sqrt(dx * dx + dz * dz);
		arrow.shoot(dx, dy + horizontal * 0.2, dz, 1.6f, 8.0f);
		this.level().addFreshEntity(arrow);
		this.playSound(SoundEvents.SKELETON_SHOOT, 1.0f, 1.0f / (this.getRandom().nextFloat() * 0.4f + 0.8f));
	}

	// ---- variant / elite stored as tags ----

	public Variant variant() {
		for (String tag : this.entityTags()) {
			if (tag.startsWith(TAG_VARIANT_PREFIX)) {
				return Variant.byId(tag.substring(TAG_VARIANT_PREFIX.length()));
			}
		}
		return Variant.MELEE;
	}

	public void setVariant(Variant variant) {
		this.entityTags().removeIf(tag -> tag.startsWith(TAG_VARIANT_PREFIX));
		this.addTag(TAG_VARIANT_PREFIX + variant.id());
	}

	public boolean isElite() {
		return this.entityTags().contains(TAG_ELITE);
	}

	/** True for the marker-summoned boss, which uses the richer loot tier. */
	public boolean isBoss() {
		return this.entityTags().contains(TAG_BOSS);
	}

	public void setElite(boolean elite) {
		if (elite) {
			this.addTag(TAG_ELITE);
			this.getAttribute(Attributes.MAX_HEALTH).addOrReplacePermanentModifier(
					new net.minecraft.world.entity.ai.attributes.AttributeModifier(
							G2xmc.id("elite/health"), 120.0,
							net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
			this.getAttribute(Attributes.ATTACK_DAMAGE).addOrReplacePermanentModifier(
					new net.minecraft.world.entity.ai.attributes.AttributeModifier(
							G2xmc.id("elite/damage"), 5.0,
							net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
			this.getAttribute(Attributes.SCALE).setBaseValue(1.25);
			this.setHealth(this.getMaxHealth());
			this.xpReward = 30;
		}
	}

	public String sourceMob() {
		for (String tag : this.entityTags()) {
			if (tag.startsWith(TAG_SOURCE_PREFIX)) {
				return tag.substring(TAG_SOURCE_PREFIX.length());
			}
		}
		return "unknown";
	}

	public void setSourceMob(String id) {
		this.entityTags().removeIf(tag -> tag.startsWith(TAG_SOURCE_PREFIX));
		this.addTag(TAG_SOURCE_PREFIX + id);
	}

	/** Converts this entity into a boss-tier variant: bigger, tougher, boss tag. */
	public void makeBoss() {
		this.setElite(true);
		this.addTag(TAG_BOSS);
		this.getAttribute(Attributes.MAX_HEALTH).addOrReplacePermanentModifier(
				new net.minecraft.world.entity.ai.attributes.AttributeModifier(
						G2xmc.id("boss/health"), 300.0,
						net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
		this.getAttribute(Attributes.SCALE).setBaseValue(1.8);
		this.setHealth(this.getMaxHealth());
		this.xpReward = 120;
	}

	/** True when the entity currently has no target and should look for food. */
	public boolean isIdle() {
		return this.getTarget() == null;
	}

	/** Convenience for conversion: copies armour and held items from the source. */
	public void copyEquipmentFrom(LivingEntity source) {
		List<net.minecraft.world.entity.EquipmentSlot> slots = List.of(
				net.minecraft.world.entity.EquipmentSlot.MAINHAND,
				net.minecraft.world.entity.EquipmentSlot.OFFHAND,
				net.minecraft.world.entity.EquipmentSlot.HEAD,
				net.minecraft.world.entity.EquipmentSlot.CHEST,
				net.minecraft.world.entity.EquipmentSlot.LEGS,
				net.minecraft.world.entity.EquipmentSlot.FEET);
		for (net.minecraft.world.entity.EquipmentSlot slot : slots) {
			ItemStack stack = source.getItemBySlot(slot);
			if (!stack.isEmpty()) {
				this.setItemSlot(slot, stack.copy());
			}
		}
	}

	private boolean exploded;
	/** Ticks until the next elite slam telegraph; 0 means ready. */
	private int slamCooldown;

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			return;
		}
		// An existing target that just went down is dropped; target selection also
		// excludes downed players, but this covers the transition tick.
		Necromorphs.dropDownedTarget(this);

		// Stalker variant blinks behind its target.
		if (variant() == Variant.STALKER && this.tickCount % 70 == 0) {
			LivingEntity target = this.getTarget();
			if (target != null && this.distanceToSqr(target) > 9.0) {
				Vec3 behind = target.position().subtract(target.getLookAngle().scale(2.0));
				this.randomTeleport(behind.x, behind.y, behind.z, true);
			}
		}

		// Elite slam telegraph: announce a danger zone under the target, then hit it
		// when the telegraph elapses (handled centrally by DangerZones#tick).
		if (slamCooldown > 0) {
			slamCooldown--;
		}
		if (isElite() && slamCooldown == 0 && this.level() instanceof net.minecraft.server.level.ServerLevel server) {
			LivingEntity target = this.getTarget();
			if (target instanceof Player && this.distanceToSqr(target) < 64.0 && this.hasLineOfSight(target)) {
				dev.g2xmc.combat.DangerZones.announce(server, this, target.position(),
						dev.g2xmc.config.ServerConfig.current().combat()
								.dangerZone().defaultRadius());
				slamCooldown = 140;
			}
		}

		// Boss health bar.
		if (this.entityTags().contains(TAG_BOSS) && this.tickCount % 10 == 0) {
			dev.g2xmc.combat.BossBars.update(this);
		}
	}

	@Override
	public void die(DamageSource source) {
		// Bomber variant detonates on death, without breaking blocks.
		if (!this.level().isClientSide() && !exploded && variant() == Variant.BOMBER) {
			exploded = true;
			this.level().explode(this, this.getX(), this.getY(), this.getZ(), 2.5f,
					Level.ExplosionInteraction.NONE);
			// S5 (D94): a real detonation goes through the same bus as a shot, so the
			// explosion is an event with a kind, a position and this entity as its
			// source instead of a silent hole in the noise framework.
			if (this.level() instanceof net.minecraft.server.level.ServerLevel server) {
				dev.g2xmc.noise.NoiseBus.emit(server, dev.g2xmc.noise.NoiseEvent.of(server,
						dev.g2xmc.noise.NoiseKind.EXPLOSION, this.position(),
						java.util.Optional.of(this.getUUID()),
						dev.g2xmc.noise.NoiseEvent.EXPLOSION_BASE_LOUDNESS,
						dev.g2xmc.noise.NoiseEvent.MAX_MULTIPLIER));
			}
		}
		super.die(source);
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!this.level().isClientSide()) {
			dev.g2xmc.combat.BossBars.remove(this.getUUID());
		}
		super.remove(reason);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
	}
}
