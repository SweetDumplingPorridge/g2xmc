package dev.g2xmc.entity;

import dev.g2xmc.G2xmc;
import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.combat.CompanionGun;
import dev.g2xmc.combat.QuickMelee;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.world.camp.MemberStationMenu;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import dev.g2xmc.hearing.HearingController;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A deployment lasts at most one player session. The attachment and live entity must
 * agree by identity. Stowed inventories never leave the owner's persistent profile. */
public final class FieldCompanion extends PathfinderMob {
	private static final AttachmentType<FieldCompanion> ACTIVE = AttachmentRegistry.create(G2xmc.id("field_companion"));
	private static final EntityDataAccessor<String> MODEL =
			SynchedEntityData.defineId(FieldCompanion.class, EntityDataSerializers.STRING);
	public static final int CONTACT_TICKS = 20;
	private ServerPlayer owner;
	private String character;
	private boolean hold;
	private int downTicks, rescueTicks, nextPath, lastUse = -10;
	private boolean rescue;
	private CompanionGun weapon;
	private dev.g2xmc.skill.CompanionSkills skills;
	private java.util.List<Mob> contacts = java.util.List.of();

	public dev.g2xmc.skill.CompanionSkills skills() { return skills; }
	private LivingEntity threat;
	private int alertUntil, nextScan, lastAttack = -1;
	private Vec3 goal;
	private int paths, scans;

	public FieldCompanion(EntityType<? extends FieldCompanion> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		getNavigation().setCanOpenDoors(true);
		setPathfindingMalus(PathType.FIRE, -1);
		setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, -1);
		setPathfindingMalus(PathType.DAMAGING_IN_NEIGHBOR, -1);
	}

	public static void init() { /* initialize the transient attachment at mod startup */ }

	@Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(MODEL, "");
	}

	public void updateLabel() { label(); }

	public String heldModel() { return entityData.get(MODEL); }

	@Override protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new OpenDoorGoal(this, true));
	}

	public static FieldCompanion active(ServerPlayer player) {
		var unit = player.getAttached(ACTIVE);
		return unit != null && unit.valid() ? unit : null;
	}

	private boolean valid() {
		return owner != null && owner.getAttached(ACTIVE) == this && !isRemoved() && !owner.isRemoved()
				&& owner.isAlive() && !owner.isSpectator() && owner.level() == level()
				&& !character.equals(Profiles.get(owner).active);
	}

	public static void check(ServerPlayer p) {
		var unit = p.getAttached(ACTIVE);
		if (unit != null && !unit.valid()) recall(p);
	}

	public static boolean recall(ServerPlayer p) {
		var unit = p.getAttached(ACTIVE);
		if (unit == null) return false;
		if (unit.skills != null) unit.skills.interrupt();
		p.removeAttached(ACTIVE);
		p.removeAttached(Downed.RESCUE_START);
		if (unit.weapon != null) unit.weapon.release();
		if (!unit.isRemoved()) unit.discard();
		return true;
	}

	public String character() { return character; }
	public boolean downed() { return downTicks > 0; }
	/** Rescue progress belongs to one downing, including two downs within the same server tick. */
	public void onOwnerDowned() {
		rescueTicks = 0;
		if (downed() || !valid()) return;
		skills.interrupt();
		contacts = java.util.List.of();
		rescue = true;
		getNavigation().stop();
		bringToOwner((ServerLevel)level());
		if (rescue) owner.setAttached(Downed.RESCUE_START, level().getGameTime());
		threat = null;
		alertUntil = 0;
		if (weapon != null) weapon.interruptReload();
		nextPath = 0;
		goal = null;
		label();
	}

	// A downed player can occupy a one-block passage. Use the same synchronized
	// vanilla low pose there, never a standing mob embedded in the ceiling.
	@Override protected EntityDimensions getDefaultDimensions(Pose pose) {
		return pose == Pose.SWIMMING ? EntityDimensions.scalable(.6f, .6f).withEyeHeight(.4f)
				: super.getDefaultDimensions(pose);
	}

	private void bringToOwner(ServerLevel level) {
		if (!placeNear(level, 1) || !canReachOwner()) {
			Vec3 feet = owner.position();
			Pose pose = level.noBlockCollision(this, getDimensions(Pose.STANDING).makeBoundingBox(feet))
					? Pose.STANDING : Pose.SWIMMING;
			if (!level.noBlockCollision(this, getDimensions(pose).makeBoundingBox(feet))) {
				// Even the player is inside solid blocks. Never stall the death timer.
				rescue = false;
				owner.removeAttached(Downed.RESCUE_START);
				return;
			}
			if (pose == Pose.SWIMMING) setPose(pose);
			snapTo(feet.x, feet.y, feet.z, owner.getYRot(), 0);
		}
		resetFallDistance();
		setDeltaMovement(Vec3.ZERO);
	}

	public boolean readyToRevive() { return rescueTicks >= CONTACT_TICKS && rescuing() && canReachOwner(); }
	public boolean holding() { return hold; }
	public boolean rescuing() { return rescue && valid() && !downed() && Downed.isDowned(owner); }
	public ServerPlayer leader() { return valid() ? owner : null; }

	public static boolean deploy(ServerPlayer p, String id, int action) {
		if (!MemberStationMenu.validSession(p) || !Characters.exists(id) || id.equals(Profiles.get(p).active)
				|| p.hasAttached(ACTIVE) || !(p.level() instanceof ServerLevel level)
				|| (action != 0 && action != 1)) return false;
		var unit = G2Entities.FIELD_COMPANION.create(level, EntitySpawnReason.EVENT);
		if (unit == null) return false;
		unit.owner = p;
		unit.character = id;
		if (!unit.placeNear(level, 3) || !level.addFreshEntity(unit)) {
			p.sendOverlayMessage(Component.literal("队员附近没有安全落脚点"));
			return false;
		}
		if (action == 1) {
			unit.weapon = CompanionGun.issue(Profiles.get(p), id);
			if (unit.weapon == null) {
				unit.discard();
				return false;
			}
		}
		p.setAttached(ACTIVE, unit);
		unit.skills = new dev.g2xmc.skill.CompanionSkills(unit, p, id);
		unit.lastAttack = p.getLastHurtByMobTimestamp();
		unit.label();
		p.sendOverlayMessage(Component.literal(Characters.of(id).display() + " 已随行 · "
				+ (unit.weapon != null ? "携枪随行 · 免费备弹" : "徒手")));
		return true;
	}

	private boolean placeNear(ServerLevel level, int limit) {
		BlockPos origin = owner.blockPosition();
		for (int radius = 1; radius <= limit; radius++) {
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
					for (int offset : HEIGHTS) {
						BlockPos pos = origin.offset(dx, offset, dz), ground = pos.below();
						if (!level.hasChunksAt(pos.offset(-1, -1, -1), pos.offset(1, 2, 1))
								|| !level.getWorldBorder().isWithinBounds(pos)
								|| !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)
								|| WalkNodeEvaluator.getPathTypeStatic(this, pos) != PathType.WALKABLE) continue;
						var bounds = AABB.ofSize(new Vec3(pos.getX()+.5, pos.getY()+.91, pos.getZ()+.5), .61, 1.82, .61);
						if (!level.noCollision(this, bounds) || level.containsAnyLiquid(bounds)
								|| !level.getEntitiesOfClass(LivingEntity.class, bounds, e -> e != this).isEmpty()) continue;
						snapTo(pos.getX()+.5, pos.getY(), pos.getZ()+.5, owner.getYRot(), 0);
						if (hasLineOfSight(owner)) return true;
					}
				}
			}
		}
		return false;
	}
	private static final int[] HEIGHTS = {0, 1, -1};

	private void label() {
		String prop = skills == null ? "" : skills.prop();
		entityData.set(MODEL, downed() ? "down" : rescue ? "" : !prop.isEmpty() ? prop : weapon == null ? "" : weapon.model());
		String status = downed() ? "倒地 · " + (downTicks+19)/20 + "s"
				: rescue ? "救援 " + rescueTicks*100/CONTACT_TICKS + "%"
				: (hold ? "待命" : "随行") + " · " + (int)Math.ceil(getHealth()) + " HP";
		if (weapon != null && !rescue && !downed()) status += weapon.reloading() ? " · 换弹" : " · " + weapon.magazine() + " / ∞";
		setCustomName(Component.literal(Characters.of(character).display() + "  " + status));
		setCustomNameVisible(true);
	}

	@Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (level().isClientSide()) return InteractionResult.SUCCESS;
		return command(player, hand);
	}

	public InteractionResult command(Player p, InteractionHand hand) {
		if (p != owner || !valid() || hand != InteractionHand.MAIN_HAND || Downed.isDowned(owner)
				|| owner.distanceToSqr(this) > 9 || !owner.hasLineOfSight(this)
				|| dev.g2xmc.skill.YukKit.restricted(owner)) return InteractionResult.FAIL;
		if (tickCount - lastUse < 5) return InteractionResult.SUCCESS;
		lastUse = tickCount;
		if (downed()) {
			downTicks = 0;
			setHealth(Math.min(getMaxHealth(), Math.max(1, (float)(getMaxHealth() *
					ServerConfig.current().combat().downed().reviveHealthFraction()))));
			clearFire();
		} else {
			hold = !hold;
			getNavigation().stop();
			nextPath = 0;
		}
		label();
		owner.sendOverlayMessage(getName());
		return InteractionResult.SUCCESS;
	}

	@Override public boolean canUsePortal(boolean ignorePassenger) { return false; }
	@Override public boolean canBeLeashed() { return false; }
	@Override protected boolean canRide(Entity vehicle) { return false; }
	@Override public boolean isPushable() { return false; }
	@Override protected void doPush(Entity entity) {}
	@Override public boolean canBeSeenAsEnemy() { return !downed() && super.canBeSeenAsEnemy(); }

	@Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		// Friendly fire is asymmetric. Player damage uses the normal guard, pain and downing path.
		if (!valid() || downed() || source.getEntity() instanceof FieldCompanion)
			return false;
		if (skills != null && skills.block(source, damage)) return false;
		float before = getHealth();
		boolean hit = super.hurtServer(level, source, damage);
		if (hit && !downed()) {
			skills.tookDamage(before - getHealth());
			if (source.getEntity() instanceof LivingEntity enemy) warn(enemy);
			label();
		}
		return hit;
	}

	@Override public void die(DamageSource source) {
		if (level().isClientSide()) return;
		if (!valid()) { discard(); return; }
		if (downed()) return;
		setHealth(1);
		clearFire();
		skills.interrupt();
		contacts = java.util.List.of();
		downTicks = ServerConfig.current().combat().downed().timeoutTicks();
		dev.g2xmc.talent.TalentActions.onCompanionDowned(owner, position());
		if (weapon != null) weapon.interruptReload();
		rescue = false;
		owner.removeAttached(Downed.RESCUE_START);
		threat = null;
		getNavigation().stop();
		setTarget(null);
		rescueTicks = 0;
		label();
	}

	public CompanionGun weapon() { return weapon; }
	public int pathCount() { return paths; }
	public int scanCount() { return scans; }

	public static void alert(ServerPlayer owner, LivingEntity target) {
		var unit = active(owner);
		if (unit != null && !unit.downed()) unit.warn(target);
	}

	private void warn(LivingEntity enemy) {
		if (!(enemy instanceof Mob mob) || !QuickMelee.hostile(enemy)
				|| enemy instanceof NecromorphMob && !HearingController.engaged(mob, owner)) return;
		alertUntil = tickCount + 100;
		if (threat == null || !mayHarm(threat) || enemy.distanceToSqr(this) < threat.distanceToSqr(this)) threat = enemy;
	}

	public boolean mayHarm(LivingEntity enemy) {
		if (!(enemy instanceof Mob mob) || !valid() || downed() || Downed.isDowned(owner)
				|| enemy.level() != level() || !enemy.isAlive() || !enemy.isAttackable() || enemy.isSpectator()
				|| !QuickMelee.hostile(enemy) || owner.isAlliedTo(enemy) || isAlliedTo(enemy)
				|| owner.isInvisible() || dev.g2xmc.skill.NueKit.hidden(owner)) return false;
		if (mob instanceof NecromorphMob) return HearingController.engaged(mob, owner);
		return mob.getTargetUnchecked() == owner || mob.getTargetUnchecked() == this
				|| threat == mob && tickCount < alertUntil;
	}

	/** Scripted hits keep this entity as the attacker, including all kill credit. */
	public boolean strike(LivingEntity target, double amount) {
		return strike(target, amount, DamageKind.MAGIC);
	}

	public boolean strike(LivingEntity target, double amount, DamageKind kind) {
		return applyStrike(target, amount, switch (kind) {
			case MELEE -> damageSources().mobAttack(this);
			case RANGED -> damageSources().source(DamageKind.BULLET, this, this);
			case MAGIC -> damageSources().indirectMagic(this, this);
		});
	}

	public boolean piercingStrike(LivingEntity target, double amount) {
		return applyStrike(target, amount, damageSources().source(DamageKind.BALLISTIC, this, this));
	}

	private boolean applyStrike(LivingEntity target, double amount, DamageSource source) {
		if (!(amount > 0) || !Double.isFinite(amount) || !mayHarm(target) || !hasLineOfSight(target)) return false;
		int frames = target.invulnerableTime;
		try {
			target.invulnerableTime = 0;
			return target.hurtServer((ServerLevel)level(),source,(float)amount);
		} finally {
			target.invulnerableTime = Math.max(frames, target.invulnerableTime);
		}
	}

	public boolean canCover(LivingEntity enemy) {
		return weapon != null && mayHarm(enemy) && distanceToSqr(enemy) <= weapon.reach() * weapon.reach();
	}

	private boolean cover(ServerLevel level) {
		if (owner.getLastHurtByMobTimestamp() != lastAttack) {
			lastAttack = owner.getLastHurtByMobTimestamp();
			warn(owner.getLastHurtByMob());
		}
		if (tickCount >= alertUntil && !skills.busy()) {
			threat = null;
			contacts = java.util.List.of();
		} else if (tickCount >= nextScan) {
			nextScan = tickCount + 10;
			scans++;
			double radius = Math.clamp(dev.g2xmc.skill.KitTools.tune("ai.engage_range", 24), 4, 48);
			contacts = level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(radius),
					m -> distanceToSqr(m) <= radius * radius && mayHarm(m) && hasLineOfSight(m));
			double best = Double.MAX_VALUE;
			threat = null;
			for (var m : contacts) {
				double d = Math.min(m.distanceToSqr(owner), m.distanceToSqr(this));
				if (d < best) { best = d; threat = m; }
			}
		}
		if (!mayHarm(threat) || !hasLineOfSight(threat)) threat = null;
		if (threat != null) getLookControl().setLookAt(threat);
		if (skills.tick(threat, contacts)) return true;
		if (canCover(threat) && weapon.fire(level, this, threat)) label();
		return false;
	}

	private boolean canReachOwner() {
		return distanceToSqr(owner) <= 4 && hasLineOfSight(owner);
	}

	@Override protected void customServerAiStep(ServerLevel level) {
		if (!valid()) { discard(); return; }
		if (downed()) {
			getNavigation().stop();
			if (--downTicks <= 0) {
				owner.sendOverlayMessage(Component.literal("队员未能获救，已撤回营地"));
				recall(owner);
			} else if (downTicks % 20 == 0) label();
			return;
		}
		if (!Downed.isDowned(owner) && getPose() == Pose.SWIMMING) {
			if (level.noBlockCollision(this, getDimensions(Pose.STANDING).makeBoundingBox(position()))
					|| tickCount % 10 == 0 && placeNear(level, 2)) setPose(Pose.STANDING);
		}
		double d = distanceToSqr(owner);
		if (Downed.isDowned(owner)) {
			getNavigation().stop();
			if (!rescue) return;
			if (!canReachOwner()) bringToOwner(level);
			if (!rescue) return;
			getLookControl().setLookAt(owner);
			if (++rescueTicks >= CONTACT_TICKS) {
				if (!Downed.reviveByCompanion(owner, this)) return;
				rescueTicks = 0;
				rescue = false;
			}
			if (rescueTicks % 5 == 0) label();
			return;
		}
		if (rescue) {
			rescue = false;
			rescueTicks = 0;
			label();
		}
		if (d <= 48*48 && cover(level)) {
			getNavigation().stop();
			return;
		}
		if (d > 48*48) {
			if (hold || CombatState.isActive(owner.getUUID()) || !placeNear(level, 3)) {
				recall(owner);
				return;
			}
			getNavigation().stop();
			resetFallDistance();
			return;
		}
		if (!hold && d > 3*3) {
			if (tickCount >= nextPath && (getNavigation().isDone() || goal == null
					|| goal.distanceToSqr(owner.position()) >= 1)) {
				goal = owner.position();
				paths++;
				boolean moved = getNavigation().moveTo(owner, 1.04);
				nextPath = tickCount + (moved ? 10 : 30);
			}
		} else if (d < 4 || hold) getNavigation().stop();
	}
}
