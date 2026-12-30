package dev.g2xmc.entity;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.hearing.AlertState;
import dev.g2xmc.hearing.HearingController;
import dev.g2xmc.hearing.HearingState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;

/**
 * Shared necromorph logic: tags, variant, elite/boss scaling, the shared attack
 * predicate and the downed-target transition.
 *
 * <p>Each of the six bodies has its own entity type, renderer and host-specific AI.
 * Since S6-2 ({@code DECISIONS D101}) wide-area automatic target acquisition
 * ({@code NearestAttackableTargetGoal}) is removed; the hearing state machine and
 * weak vision confirmation (which now accepts any attackable {@link LivingEntity},
 * not only players) are the only sources of a <em>new</em> target, and both pass
 * through {@link #canAttack}. Vanilla reaction goals stay registered: a body
 * still retaliates when hurt ({@code HurtByTargetGoal}) and an enderman still
 * reacts to being stared at ({@code EnderMan.EndermanLookForPlayerGoal}).
 * An existing non-visual target yields when an alert-upgrading sound arrives
 * ({@link #clearTargetForHearing}, D101 rev3), and while the hearing controller
 * owns navigation ({@code SUSPICIOUS}/{@code SEARCHING}/{@code RETURN}) the
 * body's {@code setTarget} entry refuses a non-visual target ({@link
 * #blocksTargetAcquisition}, D101 rev4), so a retained vanilla target goal
 * cannot re-assert a chase during an investigation. A hit is the one priority
 * above search and return (S6-3, D102): the damage hook moves the state to
 * {@code COMBAT} before calling {@code setTarget}, so the attacker is allowed
 * through {@link #blocksTargetAcquisition}.
 */
public final class Necromorphs {
	public static final String TAG = "g2_necromorph";
	public static final String TAG_ELITE = "g2_elite";
	public static final String TAG_BOSS = "g2_boss";
	public static final String TAG_VARIANT_PREFIX = "g2_variant:";
	public static final String TAG_SOURCE_PREFIX = "g2_source:";

	private Necromorphs() {
	}

	public static void init(Mob mob, Variant variant) {
		mob.addTag(TAG);
		mob.entityTags().removeIf(tag -> tag.startsWith(TAG_VARIANT_PREFIX));
		mob.addTag(TAG_VARIANT_PREFIX + (mob instanceof NecromorphSpider ? Variant.LEAPER : variant).id());
	}

	public static Variant variant(Mob mob) {
		for (String tag : mob.entityTags()) {
			if (tag.startsWith(TAG_VARIANT_PREFIX)) {
				return Variant.byId(tag.substring(TAG_VARIANT_PREFIX.length()));
			}
		}
		return Variant.MELEE;
	}

	public static boolean isElite(Mob mob) {
		return mob.entityTags().contains(TAG_ELITE);
	}

	public static boolean isBoss(Mob mob) {
		return mob.entityTags().contains(TAG_BOSS);
	}

	/**
	 * Shared attack predicate for transformed variants. S6-2 (D101) removed the
	 * wide-area auto-target goal: the hearing state machine and weak vision
	 * confirmation are the only sources of a new target now, and both still pass
	 * through this predicate (via each body's {@code canAttack} override), so a
	 * downed player is never targeted. Sound still gives a body only a position;
	 * it never chooses a player.
	 */
	public static boolean canAttack(Mob mob, LivingEntity target) {
		return canAttack(target) && (!(target instanceof FieldCompanion unit)
				|| HearingController.engaged(mob, unit.leader()));
	}

	public static boolean canAttack(LivingEntity target) {
		return !(target instanceof ServerPlayer player && Downed.isDowned(player))
				&& !(target instanceof FieldCompanion unit && (unit.downed() || unit.isInvisible()));
	}

	/**
	 * Whether a vanilla target-selector goal is one of the wide-area automatic
	 * acquisition goals S6-2 (D101) removes.
	 *
	 * <p>Only {@link NearestAttackableTargetGoal} (and its vanilla subclasses,
	 * such as the spider's darkness-gated {@code SpiderTargetGoal}) is removed.
	 * Everything else in the target selector stays: {@code HurtByTargetGoal}
	 * (retaliation), {@code ResetUniversalAngerTargetGoal}, and the enderman's
	 * {@code EndermanLookForPlayerGoal}. The last one is a private subclass of
	 * {@code NearestAttackableTargetGoal} in 26.2 ({@code EnderMan.java}), so it
	 * is matched by its enclosing class and name and explicitly kept: it is the
	 * "stare to anger" reaction, not a "see and lock" search.
	 */
	public static boolean isWideAreaTargetGoal(Goal goal) {
		if (!(goal instanceof NearestAttackableTargetGoal<?>)) {
			return false;
		}
		Class<?> type = goal.getClass();
		if (type.getEnclosingClass() == EnderMan.class
				&& "EndermanLookForPlayerGoal".equals(type.getSimpleName())) {
			return false;
		}
		return true;
	}

	/**
	 * Whether {@code setTarget} must refuse {@code target} for this body
	 * (S6-2 D101 rev4).
	 *
	 * <p>While the hearing controller owns navigation ({@code SUSPICIOUS},
	 * {@code SEARCHING} or {@code RETURN}), an external non-visual target would
	 * hide the real AI state: {@code InvestigateNoiseGoal} yields as soon as
	 * {@code getTargetUnchecked() != null} (26.2 {@code InvestigateNoiseGoal}),
	 * so the mob would walk away from its investigation while the state still
	 * says it is searching. 26.2 {@code EnderMan.EndermanLookForPlayerGoal} has
	 * no timestamp guard ({@code EnderMan.java:496-499}, {@code :545-548}) and
	 * re-enters {@code NearestAttackableTargetGoal#start()} →
	 * {@code Mob#setTarget} about every 5 ticks, and {@code HurtByTargetGoal}
	 * also writes through {@code Mob#setTarget} ({@code :61}); both are caught
	 * here without Mixin/reflection.
	 *
	 * <p>{@code CALM} is deliberately allowed (no sound: vanilla retaliation
	 * and the enderman's stare-to-anger goal behave as before). {@code COMBAT}
	 * is allowed because weak vision confirms the state to {@code COMBAT}
	 * before calling {@code setTarget}, and a hit moves the state to
	 * {@code COMBAT} before setting the attacker (S6-3, D102). A {@code null}
	 * target is always allowed so clearing/dropping a target still works.
	 */
	public static boolean blocksTargetAcquisition(Mob mob, LivingEntity target) {
		if (target == null) {
			return false;
		}
		if (target instanceof FieldCompanion && !canAttack(mob, target)) return true;
		HearingState state = HearingController.state(mob);
		if (state == null) {
			return false;
		}
		AlertState alert = state.state();
		return alert == AlertState.SUSPICIOUS
				|| alert == AlertState.SEARCHING
				|| alert == AlertState.RETURN;
	}

	/**
	 * Clears an existing charge target because an alert-upgrading sound took
	 * priority (S6-2 D101 rev3). Clearing {@code Mob#setTarget(null)} alone is not
	 * enough when a vanilla target goal is still running: 26.2
	 * {@code TargetGoal#canContinueToUse} re-asserts its cached {@code targetMob}
	 * on the next target-selector cleanup tick, which would keep
	 * {@code InvestigateNoiseGoal} blocked. Stopping the running target goals
	 * makes the cleared target stick while the body walks to the sound source.
	 */
	public static void clearTargetForHearing(Mob mob) {
		mob.setTarget(null);
		if (mob instanceof NecromorphMob body) {
			body.releaseTargetGoals();
		}
	}

	/** Stops every running goal in a target selector (called by body classes). */
	static void stopRunningTargetGoals(GoalSelector selector) {
		for (WrappedGoal goal : selector.getAvailableGoals()) {
			if (goal.isRunning()) {
				goal.stop();
			}
		}
	}

	/**
	 * Drops an already-locked target that just went down. A creeper's SwellGoal
	 * caches its target, so clearing the target alone does not defuse an
	 * already-started fuse; stop the running goal and reset the swell direction.
	 * An actively ignited creeper (flint and steel) keeps its original fuse.
	 */
	public static void dropDownedTarget(Mob mob) {
		// Use the raw field: getTarget() revalidates against canAttack, which already
		// returns null for a downed player and would leave the cached target behind.
		if (mob.getTargetUnchecked() != null && !canAttack(mob, mob.getTargetUnchecked())) {
			mob.setTarget(null);
			if (mob instanceof NecromorphCreeper creeper && !creeper.isIgnited()) {
				if (creeper.getSwellDir() > 0) {
					creeper.setSwellDir(-1);
				}
				creeper.stopSwellGoal();
			}
		}
	}

	static void markElite(Mob mob) {
		mob.addTag(TAG_ELITE);
		addModifier(mob, Attributes.KNOCKBACK_RESISTANCE, "elite/poise", 0.8);
	}

	public static void makeElite(Mob mob) {
		markElite(mob);
		addModifier(mob, Attributes.MAX_HEALTH, "elite/health", 20.0);
		addModifier(mob, Attributes.ATTACK_DAMAGE, "elite/damage", 4.0);
		addModifier(mob, Attributes.SCALE, "elite/scale", 0.25);
		mob.setHealth(mob.getMaxHealth());
	}

	public static void makeBoss(Mob mob) {
		makeElite(mob);
		mob.addTag(TAG_BOSS);
		addModifier(mob, Attributes.MAX_HEALTH, "boss/health", 80.0);
		addModifier(mob, Attributes.SCALE, "boss/scale", 0.55);
		mob.setHealth(mob.getMaxHealth());
		dev.g2xmc.combat.BossBars.track(mob);
	}

	private static void addModifier(Mob mob, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
			String path, double amount) {
		AttributeInstance instance = mob.getAttribute(attribute);
		if (instance != null) {
			instance.addOrReplacePermanentModifier(new AttributeModifier(
					G2xmc.id(path), amount, AttributeModifier.Operation.ADD_VALUE));
		}
	}

	public static String sourceMob(Mob mob) {
		for (String tag : mob.entityTags()) {
			if (tag.startsWith(TAG_SOURCE_PREFIX)) {
				return tag.substring(TAG_SOURCE_PREFIX.length());
			}
		}
		return "unknown";
	}

	public static void setSourceMob(Mob mob, String id) {
		mob.entityTags().removeIf(tag -> tag.startsWith(TAG_SOURCE_PREFIX));
		mob.addTag(TAG_SOURCE_PREFIX + id);
	}
}
