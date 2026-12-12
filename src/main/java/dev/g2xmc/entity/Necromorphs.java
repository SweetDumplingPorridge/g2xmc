package dev.g2xmc.entity;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.Downed;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;

/**
 * Shared necromorph logic: tags, variant, elite/boss scaling and the "attack
 * every living thing that is not a necromorph" target set.
 *
 * <p>Each body type (zombie / skeleton / spider / creeper / enderman) is its own
 * entity type so the renderer and vanilla AI of the infected mob are preserved.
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
		mob.addTag(TAG_VARIANT_PREFIX + variant.id());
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
	 * Adds the shared filtered targets alongside the vanilla goals. The inherited
	 * target selectors already run through {@code TargetingConditions.canAttack},
	 * and every variant overrides it, so downed players are skipped without
	 * deleting retaliation/enderman/spider behaviour (issue #45 review).
	 */
	public static void addTargets(Mob mob, net.minecraft.world.entity.ai.goal.GoalSelector targetSelector) {
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(mob, Player.class, true,
				(entity, level) -> !(entity instanceof ServerPlayer player && Downed.isDowned(player))));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(mob, LivingEntity.class, 10, true, false,
				(entity, level) -> entity != null && !(entity instanceof NecromorphMob)
						&& !(entity instanceof ServerPlayer player && Downed.isDowned(player))));
	}

	/** Shared attack predicate for transformed variants. */
	public static boolean canAttack(LivingEntity target) {
		return !(target instanceof ServerPlayer player && Downed.isDowned(player));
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
		if (mob.getTargetUnchecked() instanceof ServerPlayer player && Downed.isDowned(player)) {
			mob.setTarget(null);
			if (mob instanceof NecromorphCreeper creeper && !creeper.isIgnited()) {
				if (creeper.getSwellDir() > 0) {
					creeper.setSwellDir(-1);
				}
				creeper.stopSwellGoal();
			}
		}
	}

	public static void makeElite(Mob mob) {
		mob.addTag(TAG_ELITE);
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
