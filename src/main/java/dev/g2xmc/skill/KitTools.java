package dev.g2xmc.skill;

import java.util.List;

import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.combat.CombatSession;
import dev.g2xmc.combat.CriticalHit;
import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.combat.ShootingPassives;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-only unit conversion and target policy shared by all six kits. */
public final class KitTools {
	private KitTools() {}

	public static boolean is(ServerPlayer player, String id) {
		return player != null && id.equals(Profiles.get(player).active);
	}

	public static long now(ServerPlayer player) {
		return player.level().getGameTime();
	}

	public static int stat(ServerPlayer player, String stat) {
		return EffectiveStats.of(player, Profiles.get(player).current()).getOrDefault(stat, 0);
	}

	public static int rank(ServerPlayer player) {
		return SkillProgression.level(player, Profiles.get(player).active + "_ultimate");
	}

	public static double tune(String key, double fallback) {
		return GameplayData.skillSetting(key, fallback);
	}

	public static boolean spend(ServerPlayer player, double raw) {
		return CombatResources.spendStamina(player, raw * tune("staminaScale", 0.1));
	}

	static void noise(ServerPlayer player, double loudness) {
		dev.g2xmc.noise.NoiseBus.emit((net.minecraft.server.level.ServerLevel) player.level(),
				dev.g2xmc.noise.NoiseEvent.ofPlayer(player, dev.g2xmc.noise.NoiseKind.SKILL, loudness));
	}

	public static void heal(ServerPlayer player, double amount) {
		if (player.isAlive() && amount > 0 && Double.isFinite(amount)) {
			player.heal((float) amount);
			CombatSession.acceptHealth(player);
		}
	}

	public static void reduce(ServerPlayer player, int ticks) {
		SkillExecutor.reduce(player, Profiles.get(player).active + "_ultimate", ticks);
	}

	public static float damage(ServerPlayer player, double raw, boolean ultimate) {
		float base = (float) (raw * tune("damageScale", 0.01));
		var channels = SkillChannels.of(player);
		if (ultimate) return channels.ultimateDamage(base);
		float active = channels.damage(base);
		return dev.g2xmc.talent.TalentActions.rank(player, 111) > 0 ? active * .7f : active;
	}

	/** Passive triggers and regular photographs scale with skill stats but have no Q cooldown trade. */
	public static float passiveDamage(ServerPlayer player, double raw) {
		return SkillChannels.of(player).damage((float) (raw * tune("damageScale", 0.01)));
	}

	public static boolean front(ServerPlayer player, LivingEntity target, double minCos) {
		return player.getLookAngle().dot(target.getEyePosition().subtract(player.getEyePosition()).normalize()) >= minCos;
	}

	/** ServerPlayer checks both the PvP rule and the team's friendly-fire flag.
	 * Do not use this for AI target selection or hostile-only automatic attacks. */
	public static boolean canHit(ServerPlayer player, LivingEntity target) {
		return target != player && player.level() == target.level() && target.isAlive() && !target.isSpectator()
				&& (target instanceof Player other ? player.canHarmPlayer(other) : !player.isAlliedTo(target));
	}

	public static List<LivingEntity> enemies(ServerPlayer player, Vec3 center, double radius) {
		return player.level().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
				e -> canHit(player, e) && e.position().distanceToSqr(center) <= radius * radius && player.hasLineOfSight(e));
	}

	public static boolean hit(ServerPlayer player, LivingEntity target, float amount, DamageKind kind) {
		if (!canHit(player, target) || !Float.isFinite(amount) || amount <= 0
				|| !(player.level() instanceof ServerLevel level)) return false;
		var source = switch (kind) {
			case MELEE -> level.damageSources().playerAttack(player);
			case MAGIC -> level.damageSources().indirectMagic(player, player);
			case RANGED -> level.damageSources().source(DamageKind.BULLET, player, player);
		};
		boolean crit = NueKit.firstStrikeReady(player);
		int frames = target.invulnerableTime;
		try {
			target.invulnerableTime = 0;
			if (crit) {
				double bonus = CriticalHit.critDamageBonus(player) + ShootingPassives.critDamageBonus(player, null);
				amount *= (float) CriticalHit.multiplier(true, false, bonus);
			}
			boolean hit = dev.g2xmc.combat.CombatDamage.hurt(level, target, source, NueKit.againstBoss(player, target, amount));
			if (hit && crit) NueKit.onAttack(player);
			return hit;
		} finally {
			target.invulnerableTime = Math.max(frames, target.invulnerableTime);
		}
	}
}
