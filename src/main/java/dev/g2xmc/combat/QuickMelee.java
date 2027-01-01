package dev.g2xmc.combat;

import dev.g2xmc.talent.TalentActions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.skill.AyaKit;
import dev.g2xmc.skill.KitTools;
import dev.g2xmc.skill.MmjKit;
import dev.g2xmc.skill.NueKit;
import dev.g2xmc.skill.TenKit;
import dev.g2xmc.skill.YukKit;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.spider.Spider;
import dev.g2xmc.net.MotionCuePayload;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Combat-mode quick melee. Character passives are always applied here and tune
 * per-character reach, facing, target count, damage, cooldown and knockback.
 */
public final class QuickMelee {
	/** Generic melee reach in blocks. */
	public static final double REACH = 3.0;
	/** Generic minimum dot(look, toTarget). */
	public static final double MIN_FACING = 0.5;
	/** Generic stamina spent per swing. */
	public static final double STAMINA_COST = 10.0;

	private static final double AYA_KNOCKBACK_BASE = 0.6;
	private record Recovery(long ready, long stowed, String actor, int slot) {
		boolean linked(String current, int held, long now) {
			return now < stowed && current.equals(actor) && held == slot;
		}
	}
	private static final Map<UUID, Recovery> READY_AT = new HashMap<>();
	private record Strike(long impact, String actor, int slot, boolean passive) {}
	private static final Map<UUID, Strike> WINDUPS = new HashMap<>();

	private record Profile(double reach, double minFacing, int maxTargets,
			double damageMultiplier, double cooldownMultiplier, double knockback,
			double gunKnockback) {
	}

	private QuickMelee() {
	}

	private static Profile profile(ServerPlayer player) {
		ServerConfig.Combat.Melee generic = ServerConfig.current().combat().melee();
		if (KitTools.is(player, "aya")) {
			double knockback = clamp(AyaKit.meleeKnockback(player, AYA_KNOCKBACK_BASE), 0.0, 4.0);
			return new Profile(
					clamp(AyaKit.meleeReach(player, generic.reach()), 0.5, 10.0),
					clamp(KitTools.tune("aya.melee_min_facing", 0.25), -1.0, 1.0),
					targets("aya.melee_targets", 4),
					clamp(AyaKit.meleeDamage(player, 1.0), 0.0, 100.0),
					clamp(AyaKit.meleeCooldown(player, 1.0), 0.05, 10.0),
					knockback,
					knockback);
		}
		if (KitTools.is(player, "mmj")) {
			return tuned("mmj", 4.0, 0.20, 4, 1.00, 1.00, 0.00, 0.00);
		}
		if (KitTools.is(player, "nue")) {
			return tuned("nue", 2.75, 0.80, 1, 1.45, 1.45, 0.00, 0.00);
		}
		if (KitTools.is(player, "res")) {
			return tuned("res", 2.75, 0.65, 2, 0.65, 0.65, 0.18, 0.90);
		}
		if (KitTools.is(player, "ten")) {
			double knockback = clamp(TenKit.meleeKnockback(player), 0.0, 4.0);
			return new Profile(
					clamp(generic.reach() * TenKit.meleeReachMultiplier(player), 0.5, 10.0),
					clamp(KitTools.tune("ten.melee_min_facing", 0.65), -1.0, 1.0),
					targets("ten.melee_targets", 2),
					clamp(TenKit.meleeDamageMultiplier(player), 0.0, 100.0),
					clamp(TenKit.meleeCooldownMultiplier(player), 0.05, 10.0),
					knockback,
					knockback);
		}
		if (KitTools.is(player, "yuk")) {
			return tuned("yuk", 3.50, 0.50, 2, 1.00, 1.35, 0.25, 0.25);
		}
		return new Profile(generic.reach(), generic.minFacing(), 1, 1.0, 1.0, 0.0, 0.0);
	}

	private static double modifiedDamage(ServerPlayer player, Profile profile) {
		return damage(player) * profile.damageMultiplier();
	}

	private static double knockbackFor(ServerPlayer player, Profile profile) {
		if (KitTools.is(player, "res") && holdsGun(player)) {
			return profile.gunKnockback();
		}
		return profile.knockback();
	}

	private static int targets(String key, int fallback) {
		return (int) Math.max(1, Math.min(64, Math.round(KitTools.tune(key, fallback))));
	}

	private static Profile tuned(String id, double reach, double minFacing, int maxTargets,
			double damage, double cooldown, double knockback, double gunKnockback) {
		return new Profile(
				clamp(readTuned(id, "melee_reach", reach), 0.5, 10.0),
				clamp(readTuned(id, "melee_min_facing", minFacing), -1.0, 1.0),
				targets(id + ".melee_targets", maxTargets),
				clamp(readTuned(id, "melee_damage_multiplier", damage), 0.0, 100.0),
				clamp(readTuned(id, "melee_cooldown_multiplier", cooldown), 0.05, 10.0),
				clamp(readTuned(id, "melee_knockback", knockback), 0.0, 4.0),
				clamp(readTuned(id, "melee_gun_knockback", gunKnockback), 0.0, 4.0));
	}

	private static double readTuned(String id, String parameter, double fallback) {
		double value = KitTools.tune(id + "." + parameter, fallback);
		return Double.isFinite(value) ? value : fallback;
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	/** Effective reach for the active character. */
	public static double reach(ServerPlayer player) {
		return profile(player).reach();
	}

	/** Effective facing threshold for the active character. */
	public static double minFacing(ServerPlayer player) {
		return profile(player).minFacing();
	}

	/** Maximum targets hit by one swing. */
	public static int maxTargets(ServerPlayer player) {
		return profile(player).maxTargets();
	}

	/** Base melee damage before character, crit and backstab multipliers. */
	public static double damage(ServerPlayer player) {
		return Math.max(1.0, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
	}

	/** Damage after character passive and Ten's attack attribute bonus. */
	public static double attackDamage(ServerPlayer player) {
		return modifiedDamage(player, profile(player));
	}

	/** Knockback strength for this swing; Resen uses the drawn gun variant. */
	public static double knockback(ServerPlayer player) {
		return knockbackFor(player, profile(player));
	}

	private static boolean holdsGun(ServerPlayer player) {
		int slot = WeaponSwap.activeSlot(player);
		if (slot < 0 || slot == WeaponLoadout.MELEE) {
			return false;
		}
		return !WeaponSlots.loadout(player).get(slot).isEmpty();
	}

	/** Cooldown in ticks, scaled from the adjusted vanilla attack interval. */
	public static int cooldownTicks(ServerPlayer player) {
		double delay = player.getCurrentItemAttackStrengthDelay();
		double multiplier = KitTools.is(player, "res") && holdsGun(player)
				? clamp(KitTools.tune("res.melee_gun_cooldown_multiplier", 1.25), .1, 10)
				: profile(player).cooldownMultiplier();
		return (int) Math.max(1, Math.round(delay * multiplier / (TalentActions.desperate(player) ? 1.15 : 1)));
	}

	/**
	 * Swings at targets in front.
	 *
	 * @return {@code true} when a swing happened (hit or whiff); {@code false}
	 *         when refused
	 */
	public static boolean attack(ServerPlayer player) { return attack(player, false); }

	static boolean attack(ServerPlayer player, boolean repeated) {
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		if (!CombatState.isActive(player.getUUID())) {
			player.sendOverlayMessage(Component.literal("不在战斗模式"));
			return false;
		}
		if (ActionGate.actionsLocked(player)) {
			return false;
		}
		if (Downed.isDowned(player) || CombatResources.isStunned(player)) {
			return false;
		}
		if (MmjKit.charging(player)) return false;
		if (KitTools.is(player, "mmj") && MmjKit.guarding(player)) {
			if (!repeated) player.sendOverlayMessage(Component.literal("铁壁中无法近战"));
			return false;
		}

		long now = level.getGameTime();
		if (remaining(player, now) > 0 || WINDUPS.containsKey(player.getUUID())) {
			return false;
		}

		if (KitTools.is(player, "yuk") && YukKit.vineRoot(player, reach(player)) == null) return false;
		boolean free = KitTools.is(player, "mmj") && CombatRoll.consumeFreeMelee(player, now);
		if (!free && !CombatResources.spendStamina(player,
				ServerConfig.current().combat().melee().staminaCost(),
				dev.g2xmc.talent.TalentModifiers.effect(player, "s13_melee_cost_gain%"))) {
			if (!repeated) player.sendOverlayMessage(Component.literal("耐力不足 — 无法近战"));
			return false;
		}
		String actor = dev.g2xmc.player.Profiles.get(player).active;
		String motion = switch (actor) {
			case "mmj" -> MotionCuePayload.SWORD;
			case "nue" -> MotionCuePayload.TRIDENT;
			case "ten" -> MotionCuePayload.GUN_KATA;
			case "yuk" -> MotionCuePayload.PLANT;
			case "res" -> holdsGun(player) ? MotionCuePayload.ELBOW : MotionCuePayload.JAB;
			default -> MotionCuePayload.MELEE;
		};
		int cooldown = cooldownTicks(player);
		int duration = switch (motion) {
			case MotionCuePayload.GUN_KATA -> Math.clamp(cooldown + 11, 13, 17);
			case MotionCuePayload.JAB -> Math.clamp(cooldown, 3, 6);
			case MotionCuePayload.SWORD, MotionCuePayload.TRIDENT -> Math.clamp(cooldown + 4, 8, 16);
			default -> Math.clamp(cooldown + 2, 6, 13);
		};
		int slot = WeaponSwap.activeSlot(player);
		Recovery last = READY_AT.get(player.getUUID());
		boolean linked = last != null && last.linked(actor, slot, now);
		int windup = Math.max(1, Math.round(duration * .45f));
		int interval = motion.equals(MotionCuePayload.GUN_KATA) ? duration : Math.max(cooldown, windup + 2);
		// Only the draw goes away. Keep the impact, follow-through and cost of every hit.
		if (linked) {
			int saved = Math.min(windup - 1, Math.max(1, Math.round(duration * .25f)));
			windup -= saved;
			duration -= saved;
			interval = Math.max(windup + 2, interval - saved);
		}
		duration = Math.max(duration, interval + 3);
		READY_AT.put(player.getUUID(), new Recovery(now + interval, now + duration, actor, slot));
		WINDUPS.put(player.getUUID(), new Strike(now + windup, actor, slot, free));
		MotionCuePayload.melee(player, motion, duration, windup, linked);
		return true;
	}

	/** Only the impact frame samples the cone, cover and current positions. Never retain a target. */
	public static void tick(ServerPlayer player, long now) {
		var id = player.getUUID();
		Strike strike = WINDUPS.get(id);
		if (strike == null) return;
		if (!CombatState.isActive(id) || !ActionGate.canActWhileNotStunned(player)
				|| !KitTools.is(player, strike.actor()) || WeaponSwap.activeSlot(player) != strike.slot()
				|| ("mmj".equals(strike.actor()) && MmjKit.guarding(player))) {
			WINDUPS.remove(id);
			return;
		}
		if (now < strike.impact()) return;
		WINDUPS.remove(id);
		ServerLevel level = player.level();
		dev.g2xmc.block.NecromorphSpawnerBlockEntity.strike(player,
				player.pick(reach(player), 1, false), attackDamage(player));
		if ("yuk".equals(strike.actor())) {
			Vec3 root = YukKit.vineRoot(player, reach(player));
			if (root != null) {
				YukKit.plant(player, root);
				NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.MOVE, 0.4));
			}
			return;
		}
		if ("ten".equals(strike.actor())) {
			// The close-range discharge is the melee hit, never another bullet or magazine transaction.
			Vec3 muzzle = player.getEyePosition().add(player.getLookAngle().scale(1.17)).add(0, -.23, 0);
			level.sendParticles(ParticleTypes.SMALL_FLAME, muzzle.x, muzzle.y, muzzle.z, 5, .06, .05, .06, .02);
			level.sendParticles(ParticleTypes.CRIT, muzzle.x, muzzle.y, muzzle.z, 9, .09, .07, .09, .13);
			WeaponSounds.shot(player, "revolve");
		}
		impact(player, level, strike.passive());
	}

	/** The roll already has an entry animation. Its one automatic hit supersedes a pending attack. */
	static void rollStrike(ServerPlayer player) {
		if (!KitTools.is(player, "mmj") || !CombatState.isActive(player.getUUID())
				|| !ActionGate.canActWhileNotStunned(player) || MmjKit.guarding(player)) return;
		WINDUPS.remove(player.getUUID());
		swordFinish(player, 7, 4);
		MotionCuePayload.melee(player, MotionCuePayload.SWORD, 7, 0, true);
		impact(player, player.level(), true);
	}

	private static void impact(ServerPlayer player, ServerLevel level, boolean passive) {
		Profile profile = profile(player);
		List<LivingEntity> targets = findTargets(player, level, profile, passive);
		if (targets.isEmpty()) {
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
					SoundSource.PLAYERS, 0.6f, 1.0f);
			return;
		}

		for (LivingEntity target : targets) {
			hit(player, level, target, profile);
		}
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG,
				SoundSource.PLAYERS, 0.8f, 1.2f);
		NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.MOVE, 0.4));
	}

	private static void hit(ServerPlayer player, ServerLevel level, LivingEntity target,
			Profile profile) {
		// Sweeps have no aimed impact point. Eye height alone cannot confer a headshot.
		Vec3 hit = target.getBoundingBox().getCenter();
		boolean confident = NueKit.firstStrikeReady(player);
		boolean crit = confident
				|| player.getRandom().nextDouble() < CriticalHit.critChance(player, true) + GunTalents.openSky(player);
		boolean backstab = TalentActions.backstab(player, target);
		double multiplier = CriticalHit.multiplier(crit, backstab,
				CriticalHit.critDamageBonus(player));
		float finalDamage = (float) (modifiedDamage(player, profile) * multiplier
				* (1 + TalentActions.vengeance(player) + (TalentActions.desperate(player) ? .15 : 0)));

		boolean wasAlive = target.isAlive();
		Vec3 beforeHit = target.getDeltaMovement();
		boolean hurt = CombatDamage.hurt(level, target, player.damageSources().playerAttack(player),
				dev.g2xmc.skill.NueKit.againstBoss(player, target, finalDamage));
		if (hurt) {
			if (confident) NueKit.onAttack(player);
			// hurtServer already applies vanilla knockback. Replace that impulse,
			// preserving motion the target had before this swing.
			target.setDeltaMovement(beforeHit);
			applyKnockback(player, target, profile);
			if (wasAlive && !target.isAlive() && KitTools.is(player, "mmj")) {
				MmjKit.onMeleeKill(player);
			}
		}

		level.sendParticles(crit ? ParticleTypes.CRIT : ParticleTypes.SWEEP_ATTACK,
				hit.x, hit.y, hit.z, crit ? 6 : 3, 0.15, 0.15, 0.15, 0.02);
		G2xmc.LOGGER.debug("quick melee hit {} crit={} confident={} backstab={} x{} = {}",
				target.getName().getString(), crit, confident, backstab, multiplier,
				finalDamage);
	}

	private static void applyKnockback(ServerPlayer player, LivingEntity target, Profile profile) {
		double strength = knockbackFor(player, profile);
		if (strength <= 0.0) {
			return;
		}
		Vec3 away = target.position().subtract(player.position());
		away = new Vec3(away.x, 0.0, away.z);
		if (away.lengthSqr() < 1.0E-6) {
			Vec3 look = player.getLookAngle();
			away = new Vec3(look.x, 0.0, look.z);
		}
		if (away.lengthSqr() < 1.0E-6) {
			return;
		}
		away = away.normalize();
		double lift = Math.min(0.35, 0.08 + strength * 0.12);
		target.push(away.x * strength, lift, away.z * strength);
		target.hurtMarked = true;
	}

	// Some neutral species implement Enemy but not NeutralMob (piglins and spiders).
	// Converted monsters belong to the hostile faction regardless of their base class.
	public static boolean hostile(LivingEntity target) {
		return target instanceof dev.g2xmc.entity.NecromorphMob
				|| (target instanceof Enemy && !(target instanceof NeutralMob)
				&& !(target instanceof Piglin) && !(target instanceof Spider));
	}

	private static List<LivingEntity> findTargets(ServerPlayer player, ServerLevel level,
			Profile profile, boolean passive) {
		Vec3 look = player.getLookAngle();
		Vec3 forward = new Vec3(look.x, 0.0, look.z);
		if (forward.lengthSqr() < 1.0E-6) {
			return List.of();
		}
		forward = forward.normalize();

		double reach = profile.reach();
		AABB box = player.getBoundingBox().inflate(reach);
		List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box,
				e -> e.isAttackable() && (!passive || hostile(e)) && KitTools.canHit(player, e)
						&& player.hasLineOfSight(e)
						&& e.distanceToSqr(player) <= reach * reach);
		candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));

		List<LivingEntity> targets = new ArrayList<>(profile.maxTargets());
		for (LivingEntity candidate : candidates) {
			Vec3 to = candidate.position().subtract(player.position());
			Vec3 horizontal = new Vec3(to.x, 0.0, to.z);
			if (horizontal.lengthSqr() < 1.0E-6) {
				continue;
			}
			if (horizontal.normalize().dot(forward) >= profile.minFacing()) {
				targets.add(candidate);
				if (targets.size() >= profile.maxTargets()) {
					break;
				}
			}
		}
		return targets;
	}

	public static long remaining(ServerPlayer player, long gameTime) {
		Recovery recovery = READY_AT.get(player.getUUID());
		return recovery == null ? 0 : Math.max(0, recovery.ready() - gameTime);
	}

	/** The end of the strike opens a short continuation window before the blade is sheathed. */
	public static void swordFinish(ServerPlayer player, int duration, int locked) {
		long now = player.level().getGameTime();
		READY_AT.put(player.getUUID(), new Recovery(now + Math.max(locked, remaining(player, now)),
				now + duration, "mmj", WeaponSwap.activeSlot(player)));
	}

	public static void interrupt(ServerPlayer player) {
		var id = player.getUUID();
		WINDUPS.remove(id);
		READY_AT.computeIfPresent(id, (key, r) -> new Recovery(r.ready(), 0, "", -1));
	}

	public static int clear(UUID player) {
		WINDUPS.remove(player);
		return READY_AT.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = READY_AT.size();
		READY_AT.clear();
		WINDUPS.clear();
		return dropped;
	}
}
