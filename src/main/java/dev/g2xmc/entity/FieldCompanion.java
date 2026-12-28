package dev.g2xmc.entity;

import dev.g2xmc.G2xmc;
import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.CombatState;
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
import net.minecraft.world.entity.PathfinderMob;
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
	public static final int CONTACT_TICKS = 40;
	private ServerPlayer owner;
	private String character;
	private boolean hold;
	private int downTicks, rescueTicks, nextPath, lastUse = -10;
	private boolean interrupted;
	private CompanionGun weapon;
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
		interrupted = false;
		threat = null;
		if (weapon != null) weapon.interruptReload();
		nextPath = 0;
		goal = null;
		label();
	}

	public boolean readyToRevive() { return rescueTicks >= CONTACT_TICKS && !downed() && canReachOwner(); }
	public boolean holding() { return hold; }
	public boolean rescuing() { return rescueTicks > 0 && !interrupted && !downed() && Downed.isDowned(owner) && canReachOwner(); }
	public ServerPlayer leader() { return valid() ? owner : null; }

	public static boolean deploy(ServerPlayer p, String id, int magazines) {
		if (!MemberStationMenu.validSession(p) || !Characters.exists(id) || id.equals(Profiles.get(p).active)
				|| p.hasAttached(ACTIVE) || !(p.level() instanceof ServerLevel level)
				|| (magazines != 0 && magazines != 1 && magazines != 3)) return false;
		var unit = G2Entities.FIELD_COMPANION.create(level, EntitySpawnReason.EVENT);
		if (unit == null) return false;
		unit.owner = p;
		unit.character = id;
		if (!unit.placeNear(level) || !level.addFreshEntity(unit)) {
			p.sendOverlayMessage(Component.literal("队员附近没有安全落脚点"));
			return false;
		}
		unit.weapon = CompanionGun.issue(Profiles.get(p), id, magazines);
		p.setAttached(ACTIVE, unit);
		unit.lastAttack = p.getLastHurtByMobTimestamp();
		unit.label();
		p.sendOverlayMessage(Component.literal(Characters.of(id).display() + " 已随行 · "
				+ (unit.weapon != null ? "拨出 " + unit.weapon.remaining() + " 发标准弹"
						: magazines == 0 ? "徒手" : "没有可用主武器或标准弹，徒手随行")));
		return true;
	}

	private boolean placeNear(ServerLevel level) {
		BlockPos origin = owner.blockPosition();
		for (int radius = 1; radius <= 3; radius++) {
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
		entityData.set(MODEL, downed() ? "down" : weapon == null || rescueTicks > 0 ? "" : weapon.model());
		String status = downed() ? "倒地 · " + (downTicks+19)/20 + "s"
				: rescueTicks > 0 ? "救援 " + rescueTicks*100/CONTACT_TICKS + "%"
				: (hold ? "待命" : "随行") + " · " + (int)Math.ceil(getHealth()) + " HP";
		if (weapon != null && rescueTicks == 0 && !downed()) status += " · " + weapon.remaining() + " 发";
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
		if (!valid() || downed() || source.getEntity() instanceof Player || source.getEntity() instanceof FieldCompanion)
			return false;
		boolean hit = super.hurtServer(level, source, damage);
		if (hit && !downed()) {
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
		downTicks = ServerConfig.current().combat().downed().timeoutTicks();
		dev.g2xmc.talent.TalentActions.onCompanionDowned(owner, position());
		if (weapon != null) weapon.interruptReload();
		interrupted |= rescueTicks > 0;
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
		alertUntil = tickCount + 100;
		if (canCover(enemy)) threat = enemy;
	}

	public boolean canCover(LivingEntity enemy) {
		return weapon != null && enemy != null && enemy.level() == level() && enemy.isAlive()
				&& enemy.isAttackable() && !enemy.isSpectator() && QuickMelee.hostile(enemy)
				&& !owner.isAlliedTo(enemy) && !isAlliedTo(enemy)
				&& distanceToSqr(enemy) <= weapon.reach() * weapon.reach();
	}

	private void cover(ServerLevel level) {
		if (weapon == null || weapon.remaining() <= 0) return;
		if (owner.getLastHurtByMobTimestamp() != lastAttack) {
			lastAttack = owner.getLastHurtByMobTimestamp();
			if (owner.getLastHurtByMob() != null) warn(owner.getLastHurtByMob());
		}
		if (tickCount >= alertUntil) { threat = null; return; }
		if (tickCount >= nextScan) {
			nextScan = tickCount + 10;
			if (!canCover(threat) || !hasLineOfSight(threat)) {
				scans++;
				threat = null;
				double best = Double.MAX_VALUE;
				for (var enemy : level.getEntitiesOfClass(LivingEntity.class,
						getBoundingBox().inflate(weapon.reach()), this::canCover)) {
					double d = enemy.distanceToSqr(owner);
					if (d < best && hasLineOfSight(enemy)) { best = d; threat = enemy; }
				}
			}
		}
		if (canCover(threat)) {
			getLookControl().setLookAt(threat);
			if (weapon.fire(level, this, threat)) label();
		}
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
		double d = distanceToSqr(owner);
		boolean fallen = Downed.isDowned(owner);
		if (!fallen) {
			interrupted = false;
			if (d <= 48*48) cover(level);
		} else threat = null;
		double radius = ServerConfig.current().combat().downed().allyRadius();
		boolean helping = fallen && d <= radius*radius;
		if (helping && canReachOwner()) {
			getNavigation().stop();
			getLookControl().setLookAt(owner);
			if (rescueTicks == 0) owner.setAttached(Downed.RESCUE_START, level.getGameTime());
			if (++rescueTicks >= CONTACT_TICKS) {
				Downed.reviveByCompanion(owner, this);
				rescueTicks = 0;
			}
			if (rescueTicks % 5 == 0) label();
			return;
		}
		if (rescueTicks > 0) {
			owner.removeAttached(Downed.RESCUE_START);
			interrupted = fallen;
			rescueTicks = 0;
			label();
		}
		if (d > 48*48) {
			if (hold || fallen || CombatState.isActive(owner.getUUID()) || !placeNear(level)) {
				recall(owner);
				return;
			}
			getNavigation().stop();
			resetFallDistance();
			return;
		}
		if (helping || (!hold && !fallen && d > 3*3)) {
			if (tickCount >= nextPath && (getNavigation().isDone() || goal == null
					|| goal.distanceToSqr(owner.position()) >= 1)) {
				goal = owner.position();
				paths++;
				boolean moved = getNavigation().moveTo(owner, helping ? 1.22 : 1.04);
				nextPath = tickCount + (moved ? 10 : 30);
			}
		} else if (d < 4 || hold || fallen) getNavigation().stop();
	}
}
