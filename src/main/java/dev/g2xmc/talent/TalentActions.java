package dev.g2xmc.talent;

import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.CriticalHit;
import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.combat.QuickMelee;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.equipment.ArmorPlates;
import dev.g2xmc.net.RadarSweep;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.KitTools;
import dev.g2xmc.skill.SkillTimers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Conditional nodes use original table ordinals. Timers live with the active character. */
public final class TalentActions {
	private TalentActions() {}
	private static final String[] IDS = new String[124];
	static {
		for (var node : GameplayData.talents().values()) IDS[node.number()] = node.id();
	}

	public static int rank(ServerPlayer player, int number) {
		if (player == null) return 0;
		var state = Profiles.get(player).current();
		return state.talents.isEmpty() ? 0 : Math.clamp(state.talentLevel(IDS[number]), 0, 3);
	}

	public static boolean ally(ServerPlayer player, ServerPlayer other) {
		return player != other && player.level() == other.level() && player.isAlliedTo(other)
				&& other.isAlive() && !other.isSpectator();
	}

	public static int companionRank(ServerPlayer player, int number) {
		var unit = dev.g2xmc.entity.FieldCompanion.active(player);
		if (unit == null || unit.downed()) return 0;
		var state = Profiles.get(player).characters.get(unit.character());
		return state == null ? 0 : Math.clamp(state.talentLevel(IDS[number]), 0, 3);
	}

	public static boolean supported(ServerPlayer player, double distance) {
		var unit = dev.g2xmc.entity.FieldCompanion.active(player);
		if (unit != null && !unit.downed() && unit.distanceToSqr(player) <= distance * distance) return true;
		for (var other : player.level().players()) {
			if (ally(player, other) && !Downed.isDowned(other) && player.distanceToSqr(other) <= distance * distance)
				return true;
		}
		return false;
	}

	public static boolean trigger(ServerPlayer player, String key, int ticks) {
		if (SkillTimers.remaining(player, key) > 0) return false;
		SkillTimers.begin(player, key, ticks);
		return true;
	}

	public static boolean active(ServerPlayer player, int node, String key) {
		return rank(player, node) > 0 && SkillTimers.remaining(player, key) > 0;
	}

	public static boolean desperate(ServerPlayer p) {
		return rank(p, 110) > 0 && p.getHealth() < .5 * p.getMaxHealth();
	}

	public static double vengeance(ServerPlayer p) {
		return active(p, 101, "vengeance") ? .10 * rank(p, 101) : 0;
	}

	public static double plateRatio(ServerPlayer p) {
		double max = ArmorPlates.maximum(p);
		return max > 0 ? ArmorPlates.remaining(p) / max : 0;
	}

	public static double staminaDiscount(ServerPlayer p) {
		return rank(p, 27) > 0 && p.getHealth() >= p.getMaxHealth() ? .125 : 0;
	}

	public static double armorRecharge(ServerPlayer p) {
		int r = rank(p, 33);
		return r > 0 && plateRatio(p) >= (5 - r) / 5.0 ? .3 : 0;
	}

	public static boolean backstab(ServerPlayer p, LivingEntity target) {
		return backstab(p, target, p.position());
	}

	public static boolean backstab(ServerPlayer p, LivingEntity target, net.minecraft.world.phys.Vec3 origin) {
		if (!(target instanceof Mob)) return CriticalHit.isBehind(CriticalHit.angleFromForward(target, origin),
				dev.g2xmc.config.ServerConfig.current().combat().damage().backstabArcDegrees());
		return CriticalHit.behindMob(target, origin, rearRanks(p));
	}

	public static int rearRanks(ServerPlayer p) {
		int count = rank(p, 75) + companionRank(p, 75);
		for (var ally : p.level().players()) if (ally(p, ally) && !Downed.isDowned(ally)) count += rank(ally, 75);
		return count;
	}

	public static void pointBlank(ServerPlayer p, LivingEntity target, double distance) {
		int r = rank(p, 77);
		if (r > 0 && distance <= 3 && (target instanceof Mob || target instanceof ServerPlayer)
				&& KitTools.canHit(p, target) && trigger(p, "point_blank", 20))
			KitTools.hit(p, target, (float) (150 * r * KitTools.tune("damageScale", .01)), DamageKind.MELEE);
	}

	public static void afterRoll(ServerPlayer p) {
		int r = rank(p, 90);
		if (r > 0) SkillTimers.begin(p, "valkyrie", 22 + 6 * r);
	}

	public static void ate(ServerPlayer p) {
		if (rank(p, 68) > 0) SkillTimers.begin(p, "field_meal",
				(int) Math.min(Integer.MAX_VALUE, SkillTimers.remaining(p, "field_meal") + 240));
	}

	public static void onDowned(ServerPlayer casualty) {
		for (var p : casualty.level().players()) {
			if (!ally(p, casualty) || Downed.isDowned(p)) continue;
			onCompanionDowned(p, casualty.position(), false);
		}
	}

	public static void onCompanionDowned(ServerPlayer p, Vec3 location) {
		onCompanionDowned(p, location, true);
	}

	private static void onCompanionDowned(ServerPlayer p, Vec3 location, boolean ai) {
		if (Downed.isDowned(p)) return;
		if (rank(p, 101) > 0 && trigger(p, "revenge_cd", 1200)) SkillTimers.begin(p, "vengeance", 200);
		if (rank(p, 39) > 0 && trigger(p, "mine_cd", 2400))
			p.setAttached(MINE, new Mine(location, p.level().dimension(), Profiles.get(p).active, KitTools.now(p) + 12, ai));
	}

	private record Mine(Vec3 position, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world,
			String actor, long fire, boolean ai) {}
	private static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Mine> MINE =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.create(dev.g2xmc.G2xmc.id("bait_mine"));
	public static void init() { TalentInventory.init(); }

	public static void tickMine(ServerPlayer p) {
		var mine = p.getAttached(MINE);
		if (mine == null || KitTools.now(p) < mine.fire) return;
		p.removeAttached(MINE);
		if (mine.world.equals(p.level().dimension()) && mine.actor.equals(Profiles.get(p).active) && rank(p, 39) > 0)
			blast(p, mine.position, 4, KitTools.passiveDamage(p, 3000), null, mine.ai);
	}

	public static void blast(ServerPlayer p, Vec3 center, double radius, double damage, LivingEntity except) {
		blast(p, center, radius, damage, except, false);
	}

	private static void blast(ServerPlayer p, Vec3 center, double radius, double damage, LivingEntity except, boolean ai) {
		if (damage <= 0) return;
		for (var mob : p.level().getEntitiesOfClass(Mob.class,
				new net.minecraft.world.phys.AABB(center, center).inflate(radius),
				m -> m != except && m.isAlive() && !p.isAlliedTo(m) && QuickMelee.hostile(m)
						&& m.position().distanceToSqr(center) <= radius * radius && p.hasLineOfSight(m))) {
			if (!ai || (mob instanceof dev.g2xmc.entity.NecromorphMob
					? dev.g2xmc.hearing.HearingController.engaged(mob, p) : mob.getTargetUnchecked() == p))
				KitTools.hit(p, mob, (float) damage, DamageKind.MAGIC);
		}
	}

	static void chargeFloatingShield(ServerPlayer player, int level) {
		if (level == 1) SkillTimers.begin(player, "floating_cd", 3000);
		else SkillTimers.reduce(player, "floating_cd", 600);
	}

	/** Projectiles intercepted here must not consume shield, plate or pain capacity. */
	public static boolean intercept(ServerPlayer p, DamageKind kind) {
		int reactive = rank(p, 55);
		if (reactive > 0 && (SkillTimers.remaining(p, "reactive") > 0
				|| kind == DamageKind.RANGED && trigger(p, "reactive_cd", 2400))) {
			if (SkillTimers.remaining(p, "reactive") == 0) SkillTimers.begin(p, "reactive", reactive * 10);
			return true;
		}
		int floating = rank(p, 105);
		if (floating == 0 || SkillTimers.remaining(p, "floating_cd") > 0) return false;
		SkillTimers.begin(p, "floating_cd", 3600 - floating * 600);
		p.sendOverlayMessage(Component.literal("浮游盾 · 已拦截"));
		return true;
	}

	public static void retaliate(ServerPlayer p, LivingEntity attacker, boolean broke, boolean contact, double cap) {
		if (contact && rank(p, 104) > 0 && attacker instanceof Mob && QuickMelee.hostile(attacker)
				&& !p.isAlliedTo(attacker)) {
			KitTools.hit(p, attacker, KitTools.passiveDamage(p, 150 * rank(p, 104)), DamageKind.MAGIC);
		}
		int r = rank(p, 115);
		if (broke && r > 0 && trigger(p, "plasma", (4 - r) * 2400))
			blast(p, p.position(), 5, cap, null);
	}

	public static void checkHealth(ServerPlayer p) {
		if (rank(p, 50) > 0 && p.getHealth() < .7 * p.getMaxHealth() && p.isAlive()
				&& trigger(p, "adrenaline_cd", 1200)) {
			SkillTimers.begin(p, "adrenaline", 100);
			CombatResources.restoreStamina(p, CombatResources.staminaMax(p));
		}
	}

	public static void second(ServerPlayer p, int tick) {
		if (!p.isAlive() || p.isSpectator() || Downed.isDowned(p) || Profiles.get(p).current().talents.isEmpty()) return;
		if (active(p, 68, "field_meal")) KitTools.heal(p, p.getMaxHealth() * .003 * rank(p, 68));
		if (tick % 600 == 0 && rank(p, 51) > 0) KitTools.heal(p, p.getMaxHealth() * .02);
		if (CombatState.isActive(p.getUUID())) checkHealth(p);
		int repair = rank(p, 96);
		if (repair > 0 && ArmorPlates.hasWorn(p) && plateRatio(p) <= .5 && supported(p, Double.MAX_VALUE)
				&& trigger(p, "field_repair", (4 - repair) * 24000)) ArmorPlates.fieldRepair(p);
		boolean radar = tick % 600 == 0 && rank(p, 37) > 0;
		boolean rear = rank(p, 13) > 0;
		if (!rear && !radar) return;
		int directions = 0;
		var cells = radar ? new java.util.BitSet() : null;
		boolean warning = false;
		for (var mob : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(radar ? 30 : 20),
				m -> m.isAlive() && QuickMelee.hostile(m) && !p.isAlliedTo(m))) {
			if (mob.distanceToSqr(p) > (radar ? 900 : 400)) continue;
			Vec3 delta = mob.position().subtract(p.position());
			if (rear && mob.distanceToSqr(p) <= 400 && CriticalHit.isBehind(CriticalHit.angleFromForward(p, mob.position()), 180))
				warning = true;
			if (radar) {
				directions |= 1 << ((int) Math.round(Math.atan2(delta.x, -delta.z) * 4 / Math.PI) & 7);
				int x = RadarSweep.WIDTH / 2 + (int) Math.round(delta.x / 2);
				int z = RadarSweep.WIDTH / 2 + (int) Math.round(delta.z / 2);
				cells.set(z * RadarSweep.WIDTH + x);
			}
		}
		if (radar) RadarSweep.send(p, cells);
		if (directions != 0) {
			var text = new StringBuilder("危机直觉");
			String[] labels = {"北","东北","东","东南","南","西南","西","西北"};
			for (int i = 0; i < 8; i++) if ((directions & (1 << i)) != 0) text.append(' ').append(labels[i]);
			p.sendSystemMessage(Component.literal(text.toString()));
		}
		if (warning) p.sendOverlayMessage(Component.literal("⚠ 注意身后"));
	}
}
