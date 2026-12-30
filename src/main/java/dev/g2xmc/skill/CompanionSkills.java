package dev.g2xmc.skill;

import java.util.List;
import java.util.Map;

import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.combat.Hitscan;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.combat.WeaponSounds;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.entity.FieldCompanion;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.equipment.WornGear;
import dev.g2xmc.hearing.HearingController;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import dev.g2xmc.talent.TalentActions;
import dev.g2xmc.talent.TalentModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import dev.g2xmc.G2xmc;
import net.minecraft.world.phys.Vec3;

import static dev.g2xmc.skill.KitTools.tune;

/** One deployment. The only state shared with playable characters is their own build and cooldowns. */
public final class CompanionSkills {
	private final FieldCompanion unit;
	private final ServerLevel level;
	private final ServerPlayer owner;
	private final String actor, q, g;
	private final CharacterState state;
	private final Map<String, Integer> stats;
	private final SkillChannels.Modifiers mods;
	private final double staminaCap, regen, painCap;
	private double stamina, pain, absorbed;
	private int painDelay, aftermath, decisionAt, recovery, smoke;
	private int age, duration, rank;
	private String action = "";
	private Vec3 direction = Vec3.ZERO;
	private LivingEntity target;
	private Vec3 origin;
	private boolean airborne, hidden;
	private int windup, extension;
	private final java.util.Set<java.util.UUID> victims = new java.util.HashSet<>();
	private final java.util.Set<Mob> slowed = new java.util.HashSet<>();
	private final net.minecraft.resources.Identifier slowId;
	private List<Mob> contacts = List.of();

	public CompanionSkills(FieldCompanion unit, ServerPlayer owner, String actor) {
		this.unit = unit;
		this.owner = owner;
		slowId = G2xmc.id("ai/abyss/" + unit.getUUID());
		level = (ServerLevel)unit.level();
		this.actor = actor;
		q = actor + "_active";
		g = actor + "_ultimate";
		state = Profiles.get(owner).of(actor);
		var gear = WornGear.reserve(state.storedInventory().map(i -> i.gear()).orElseGet(
				() -> dev.g2xmc.equipment.GearSlots.empty()));
		stats = EffectiveStats.reserve(state, gear);
		mods = SkillChannels.resolve(state, stats, Map.of(), 0);
		var resources = ServerConfig.current().combat().resources();
		staminaCap = Math.max(0, (resources.baseStamina() + channel(StatChannel.STAMINA_MAX_FLAT))
				* (1 + gear.raw().getOrDefault(36, 0d) + channel(StatChannel.STAMINA_MAX_PERCENT)));
		stamina = staminaCap;
		regen = Math.max(0, resources.staminaRegenPerSecond() / 20
				* (1 + gear.raw().getOrDefault(38, 0d) + channel(StatChannel.STAMINA_REGEN_PERCENT)));
		painCap = Math.max(0, (unit.getMaxHealth() * resources.painCapFraction()
				+ channel(StatChannel.PAIN_MAX_FLAT) + gear.raw().getOrDefault(40, 0d))
				* (1 + gear.raw().getOrDefault(41, 0d) + channel(StatChannel.PAIN_MAX_PERCENT) - .1 * perk(51)));
	}

	private int perk(int number) { return TalentActions.companionRank(owner, number); }
	private double channel(StatChannel c) { return StatMath.channel(stats, c) + TalentModifiers.value(state, c); }
	private int sum(String a, String b) { return stats.getOrDefault(a, 0) + stats.getOrDefault(b, 0); }
	private static int ticks(String key, double fallback) { return Math.clamp(Math.round(tune(key, fallback)), 1, 72000); }
	private long left(String id) { return SkillTimers.remaining(owner, actor, id); }
	private void reduce(int ticks) { SkillTimers.reduce(owner, actor, g, ticks); }
	private boolean valid(LivingEntity m) { return unit.mayHarm(m) && unit.hasLineOfSight(m); }
	private boolean within(LivingEntity m, double radius) { return unit.distanceToSqr(m) <= radius * radius; }
	private Vec3 aim(LivingEntity m) { return m.getBoundingBox().getCenter().subtract(unit.getEyePosition()).normalize(); }
	private Vec3 flat(LivingEntity m) { return m.position().subtract(unit.position()).multiply(1,0,1).normalize(); }
	private void particles(SimpleParticleType type, Vec3 at, int count) {
		level.sendParticles(type, at.x, at.y, at.z, count, .3, .3, .3, .02);
	}
	private double cost() {
		return tune("staminaScale", .1) * switch (actor) {
			case "res" -> tune("res.q.stamina", 200);
			case "aya" -> tune("aya.q.stamina", 300);
			case "yuk" -> tune("yuk.laser.stamina", 50);
			default -> 0;
		};
	}

	private float damage(double raw) {
		float base = (float)(raw * tune("damageScale", .01));
		return action.equals(g) ? mods.ultimateDamage(base) : mods.damage(base) * (perk(111) > 0 ? .7f : 1);
	}

	public String action() { return action; }
	public boolean busy() { return !action.isEmpty(); }
	public double pain() { return pain; }
	public String prop() {
		return switch (action) {
			case "ten_active", "ten_ultimate" -> "revolve";
			case "yuk_ultimate" -> "exosuit";
			case "aya_ultimate" -> "camera";
			case "mmj_active" -> "guard";
			case "mmj_ultimate" -> "sword";
			case "res_ultimate" -> "rf";
			default -> "";
		};
	}

	public void tookDamage(double amount) {
		int r = perk(48);
		if (r <= 0 || left(g) <= 0) { absorbed = 0; return; }
		double threshold = SkillChannels.painCooldownDamageThreshold(r) * tune("damageScale", .01);
		if (threshold <= 0 || amount <= 0) return;
		absorbed += amount;
		while (absorbed >= threshold && left(g) > 0) {
			absorbed -= threshold;
			reduce(SkillChannels.painCooldownReductionTicks(left(g)));
		}
	}

	public boolean block(DamageSource source, float amount) {
		if (amount <= 0) return false;
		if (action.equals("mmj_active")) {
			pain += MmjKit.guardPain(amount, sum("str","vit"));
			painDelay = ticks("mmj.guard.painDelayTicks",20);
			particles(ParticleTypes.CRIT, unit.getEyePosition(), 5);
			if (pain >= painCap) guardBurst();
			return true;
		}
		if (action.equals("mmj_ultimate") || action.equals("aya_active") || action.equals("ten_active")
				|| action.equals("ten_ultimate") && age < TenKit.introTicks()) return true;
		if (actor.equals("res") && source.getEntity() instanceof Mob m && valid(m) && left("res_smoke") == 0) {
			SkillTimers.begin(owner, actor, "res_smoke", ticks("res.smoke.cooldownTicks",2400));
			smoke = ticks("res.smoke.durationTicks",100);
			smokeCenter = unit.position();
			clearAggro(m);
			return true;
		}
		return false;
	}

	private Vec3 smokeCenter;
	private void clearAggro(Mob m) {
		if (m.getTargetUnchecked() == unit && !Necromorphs.isBoss(m)) HearingController.disengage(m);
	}

	private void sustain() {
		if (painDelay > 0) painDelay--;
		else if (pain > 0) pain = Math.max(0, pain - ServerConfig.current().combat().resources().painDecayPerSecond()/20);
		if (!busy()) stamina = Math.min(staminaCap, stamina + regen);
		if (aftermath > 0 && --aftermath % 20 == 0) {
			if (aftermath == 0) speed("after",0);
			double f = SkillChannels.aftermathRecoveryFractionPerSecond(perk(103));
			unit.heal((float)(unit.getMaxHealth() * f));
			stamina = Math.min(staminaCap, stamina + staminaCap * f);
		}
		if (smoke > 0 && --smoke % 10 == 0) {
			particles(ParticleTypes.SMOKE, smokeCenter.add(0,1,0), 12);
			double r = tune("res.smoke.radius",4);
			for (var m : contacts) if (valid(m) && m.position().distanceToSqr(smokeCenter) <= r*r
					&& unit.getRandom().nextDouble() < tune("res.smoke.aggroChance",.5)) clearAggro(m);
		}
	}

	public void interrupt() {
		end();
		contacts = List.of();
		if (aftermath > 0) speed("after",0);
		smoke = aftermath = recovery = 0;
	}

	private void end() {
		if (action.equals("ten_ultimate")) speed("ten",0);
		if (hidden) unit.setInvisible(false);
		hidden = false;
		victims.clear();
		slowed.forEach(this::release);
		slowed.clear();
		action = "";
		target = null;
		unit.updateLabel();
	}

	/** True suppresses walking and ordinary gunfire for this tick. */
	public boolean tick(LivingEntity focus, List<Mob> visible) {
		contacts = visible;
		sustain();
		if (busy()) {
			age++;
			switch (action) {
				case "ten_active" -> {
					if (age % ticks("ten.q.interval_ticks",4) == 0) pulse();
				}
				case "ten_ultimate" -> revolvers(focus);
				case "yuk_active" -> laser();
				case "yuk_ultimate" -> cannon(focus);
				case "aya_active" -> wind();
				case "aya_ultimate" -> photograph(focus);
				case "nue_active" -> {
					if (age >= duration) end();
					else if (age >= ticks("nue.q.reveal_delay_ticks",10)) return false;
				}
				case "nue_ultimate" -> abyss();
				case "mmj_active" -> {
					if (age >= duration || focus == null || age >= 10 && within(focus,tune("mmj.guard.burstRadius",2)))
						guardBurst();
				}
				case "mmj_ultimate" -> { if (age >= duration) slash(); }
				case "res_active" -> { if (age >= duration) end(); }
				case "res_ultimate" -> {
					if (age == duration / 2 && ResKit.rocketCount(rank) == 2) rocket();
					if (age >= duration) end();
				}
			}
			return true;
		}
		if (recovery > 0) { recovery--; return true; }
		if (focus == null || unit.tickCount < decisionAt) return false;
		decisionAt = unit.tickCount + ticks("ai.period",26);
		return decide(focus, visible, unit.getRandom().nextDouble(), unit.getRandom().nextDouble());
	}

	boolean decide(LivingEntity focus, List<Mob> visible, double qRoll, double gRoll) {
		if (busy() || recovery > 0 || !Profiles.get(owner).campVisited || !valid(focus)) return false;
		int danger = 0;
		boolean targeted = false;
		for (var m : visible) {
			if (!valid(m)) continue;
			danger += Necromorphs.isBoss(m) ? ticks("ai.boss",99)
					: Necromorphs.isElite(m) ? ticks("ai.elite",3) : ticks("ai.ordinary",1);
			targeted |= m.getTargetUnchecked() == unit;
		}
		if (danger == 0) return false;
		boolean close = within(focus, 4);
		boolean pressed = close || targeted || owner.getHealth() < owner.getMaxHealth() * .5;
		int tier = Math.clamp(state.skillLevel(g), 0, 3);
		boolean qReady = state.skillLevel(q) > 0 && left(q) == 0 && stamina >= cost() && switch (actor) {
			case "aya" -> !unit.holding() && within(focus,tune("aya.q.distance",12))
					&& dashClear(focus);
			case "nue" -> targeted && unit.weapon() != null && Hitscan.clearShot(unit,focus);
			case "ten" -> within(focus,tune("ten.q.radius",6));
			case "yuk" -> within(focus,tune("yuk.laser.range",40)) && Hitscan.clearShot(unit,focus);
			case "mmj" -> pressed && pain < painCap;
			case "res" -> (pressed || visible.size() >= 2) && within(focus,tune("res.q.radius",10))
					&& !unit.holding() && safe(flat(focus).scale(-tune("res.q.rollDistance",4)));
			default -> false;
		};
		boolean gReady = tier > 0 && left(g) == 0 && switch (actor) {
			case "aya" -> within(focus,AyaKit.cameraRange(true));
			case "nue" -> within(focus,tune("nue.g.radius",10)) && danger >= 2;
			case "ten" -> within(focus,GameplayData.weapon("revolve").mc().range()) && Hitscan.clearShot(unit,focus);
			case "yuk" -> within(focus,tune("yuk.ultimate.range",100)) && Hitscan.clearShot(unit,focus);
			case "mmj" -> within(focus,tune("mmj.ult.frontRange",15));
			case "res" -> within(focus,ResKit.rocketRange(tier)) && (!close || tier >= 2) && Hitscan.clearShot(unit,focus);
			default -> false;
		};
		if (!(qReady || gReady)) return false;
		double hp = owner.getHealth()/owner.getMaxHealth(), ally = unit.getHealth()/unit.getMaxHealth();
		double qw = qReady ? CompanionDecision.weight(danger, tune("ai."+actor+".q",8), hp, ally, false) : 0;
		double gw = gReady ? CompanionDecision.weight(danger, tune("ai."+actor+".g",12), hp, ally, true) : 0;
		int choice = CompanionDecision.choose(pressed && (actor.equals("mmj") || actor.equals("res")), qw, gw, qRoll, gRoll);
		if (choice == 0) return false;
		contacts = visible;
		action = choice == 2 ? g : q;
		age = 0;
		target = focus;
		rank = tier;
		direction = aim(focus);
		if (unit.weapon() != null) unit.weapon().interruptReload();
		if (choice == 1) stamina -= cost();
		int base = Skills.of(action).cooldownTicks();
		int cd = choice == 2 ? mods.ultimateCooldownTicks(base) :
				mods.cooldownTicks(perk(111) > 0 ? (int)Math.round(base*.6) : base);
		if (action.equals("res_active")) cd = ResKit.activeCooldown(cd,sum("int","dex"));
		SkillTimers.begin(owner, actor, action, cd);
		if (choice == 2) {
			absorbed = 0;
			if (!actor.equals("aya")) WeaponSounds.Skill.ULTRA.play(unit);
			if (perk(103) > 0 && left(SkillChannels.AFTERMATH_COOLDOWN_ID) == 0) {
				aftermath = SkillChannels.AFTERMATH_DURATION_TICKS;
				speed("after",SkillChannels.aftermathMovementSpeedBonus(perk(103)));
				SkillTimers.begin(owner, actor, SkillChannels.AFTERMATH_COOLDOWN_ID, SkillChannels.AFTERMATH_MINIMUM_COOLDOWN_TICKS);
			}
		}
		switch (action) {
			case "aya_active" -> {
				direction = flat(focus);
				airborne = !unit.onGround();
				windup = airborne ? 0 : ticks("aya.q.windup_ticks",16);
				duration = windup + ticks("aya.q.segments",6);
				unit.resetFallDistance();
			}
			case "aya_ultimate" -> {
				windup = ticks("aya.g.charge",30);
				duration = windup + AyaKit.ultimateDurationTicks(rank);
				WeaponSounds.Skill.SPELL_CHARGE.play(unit);
			}
			case "nue_active" -> {
				duration = Math.max(1,(int)Math.round(20 * (tune("nue.q.hidden_base_seconds",10)
						+ tune("nue.q.hidden_seconds_per_stat",.1) * sum("pow","agi"))));
				hidden = true;
				unit.setInvisible(true);
				for (var m : visible) if (valid(m)) clearAggro(m);
			}
			case "nue_ultimate" -> {
				duration = 20 * ticks("nue.g.duration_seconds",12);
				extension = 0;
				origin = unit.position();
			}
			case "ten_active" -> {
				duration = (ticks("ten.q.segments",12)-1)*ticks("ten.q.interval_ticks",4);
				pulse();
			}
			case "ten_ultimate" -> empower();
			case "yuk_active" -> {
				windup = ticks("yuk.laser.windup_ticks",10);
				WeaponSounds.Skill.CHARGE.play(unit);
			}
			case "yuk_ultimate" -> {
				duration = ticks("yuk.ultimate.duration_ticks",200) + (tier >= 3 ? ticks("yuk.ultimate.rank3_extra_ticks",100) : 0);
				origin = unit.position();
			}
			case "mmj_active" -> duration = ticks("ai.guard_ticks",60);
			case "mmj_ultimate" -> {
				duration = MmjKit.chargeTicks(rank);
				particles(ParticleTypes.CRIT,unit.getEyePosition(),18);
			}
			case "res_active" -> escape();
			case "res_ultimate" -> { duration = ResKit.castDuration(true); rocket(); }
		}
		unit.updateLabel();
		return true;
	}

	/** Check the complete swept path, including support and loaded chunks. */
	private boolean safe(Vec3 delta) {
		return safe(delta, true);
	}

	private boolean safe(Vec3 delta, boolean requireFloor) {
		if (delta.lengthSqr() < .01 || delta.lengthSqr() > 24*24) return false;
		int steps = (int)Math.ceil(delta.length()*4);
		for (int i=1; i<=steps; i++) {
			Vec3 shift = delta.scale((double)i/steps);
			var bounds = unit.getBoundingBox().move(shift);
			var pos = BlockPos.containing(unit.position().add(shift));
			if (!level.hasChunksAt(pos.offset(-1,-1,-1),pos.offset(1,2,1))
					|| !level.getWorldBorder().isWithinBounds(pos) || !level.noBlockCollision(unit,bounds)
					|| level.containsAnyLiquid(bounds) || requireFloor && level.noBlockCollision(unit,bounds.move(0,-.35,0))) return false;
		}
		return true;
	}

	private void guardBurst() {
		for (var m : contacts) if (within(m,tune("mmj.guard.burstRadius",2))
				&& unit.strike(m, damage(tune("mmj.guard.burstDamage",1500)), DamageKind.MELEE)) MmjKit.stagger(m);
		particles(ParticleTypes.SWEEP_ATTACK,unit.getEyePosition(),6);
		recovery = ticks("mmj.guard.releaseTicks",16);
		end();
	}

	private void slash() {
		int hits = 0;
		for (var m : contacts) {
			if (!within(m,tune("mmj.ult.nearRadius",3)) && !(within(m,tune("mmj.ult.frontRange",15))
					&& aim(m).dot(direction) >= tune("mmj.ult.frontCos",.5))) continue;
			if (unit.strike(m, damage(tune("mmj.ult.damage",6000)), DamageKind.MELEE)) {
				hits++;
				MmjKit.stagger(m);
				if (rank >= 3) unit.strike(m,damage(tune("mmj.ult.magicBase",1500)
						+ tune("mmj.ult.magicPerStat",50) * sum("str","vit")));
			}
		}
		if (rank >= 2) reduce(hits * ticks("mmj.ult.hitCooldownReductionTicks",100));
		particles(ParticleTypes.SWEEP_ATTACK,unit.getEyePosition().add(direction),12);
		end();
	}

	private void escape() {
		duration = ResKit.castDuration(false);
		for (var m : contacts) {
			if (!valid(m) || Necromorphs.isBoss(m) || !within(m,tune("res.q.radius",10))) continue;
			int ticks = ticks("res.q.stunTicks",40);
			if (m.getTargetUnchecked() == unit) ticks += ticks("res.q.aggroStunTicks",20);
			ResKit.applyStun(m,ticks);
			clearAggro(m);
		}
		particles(ParticleTypes.END_ROD,unit.getEyePosition(),18);
		unit.setDeltaMovement(flat(target).scale(-Math.min(1.2,tune("res.q.rollDistance",4)*.25)).add(0,.18,0));
	}

	private void rocket() {
		if (!valid(target) || !within(target, ResKit.rocketRange(rank))) return;
		Vec3 center = Hitscan.companionImpact(unit, target);
		if (center == null) return;
		double r = tune("res.g.radius",3);
		float amount = damage(tune("res.g.baseDamage",2800) + (rank >= 3 ? 10 * sum("int","dex") : 0));
		for (var m : contacts) {
			Vec3 away = m.getBoundingBox().getCenter().subtract(center);
			if (away.lengthSqr() <= r*r && unit.strike(m,amount) && valid(m))
				m.push(away.x*.2, .3, away.z*.2);
		}
		// Rank III fires twice, but the caster pays the point-blank penalty only once.
		if (age == 0 && unit.distanceToSqr(center) <= r*r) ResKit.rocketRecoil(level, unit, rank, amount);
		particles(ParticleTypes.EXPLOSION,center,3);
	}

	private boolean dashClear(LivingEntity m) {
		Vec3 forward = flat(m);
		double retreat = unit.onGround() ? tune("aya.q.retreat",2) : 0;
		double distance = tune("aya.q.distance",12);
		return (retreat == 0 || safe(forward.scale(-retreat)))
				&& safe(forward.scale(distance-retreat), unit.onGround())
				&& !level.noBlockCollision(unit,unit.getBoundingBox().move(forward.scale(distance-retreat)).move(0,-1,0));
	}

	private void wind() {
		boolean preparing = age <= windup;
		double step = preparing ? -tune("aya.q.retreat",2)/windup : tune("aya.q.distance",12)/(duration-windup);
		Vec3 shift = direction.scale(step);
		boolean blocked = unit.holding() || !safe(shift,!airborne);
		if (!blocked) {
			if (!preparing) AyaKit.windTrail(level,unit.position(),shift,direction,duration-age);
			unit.setPos(unit.position().add(shift));
			unit.resetFallDistance();
			if (!preparing) for (var m : contacts) {
				if (within(m,tune("aya.q.radius",2.5)) && unit.strike(m,damage(AyaKit.windOriginalDamage(sum("dex","agi"))))) {
					double k = tune("aya.q.knockback",.9);
					m.push(direction.x*k,tune("aya.q.knockback_up",.45),direction.z*k);
				}
			}
		}
		if (blocked || age >= duration) {
			recovery = ticks("aya.q.recovery_ticks",6);
			end();
		}
	}

	private void photograph(LivingEntity focus) {
		if (age >= duration) { end(); return; }
		if (age == windup) WeaponSounds.Skill.ULTRA.play(unit);
		if (age < windup || (age-windup)%ticks("aya.camera.interval",3) != 0
				|| !valid(focus) || !within(focus,AyaKit.cameraRange(true))) return;
		Vec3 facing = aim(focus);
		float amount = damage(AyaKit.cameraOriginalDamage(sum("dex","agi"),rank));
		for (var m : contacts) if (within(m,AyaKit.cameraRange(true)) && aim(m).dot(facing) >= AyaKit.cameraMinCos())
			unit.strike(m,amount);
		WeaponSounds.shot(unit,"camera");
		particles(ParticleTypes.END_ROD,unit.getEyePosition().add(facing),5);
	}

	public boolean firstStrike() { return hidden; }
	public void reveal() { if (hidden) end(); }

	public void onKill(LivingEntity m) {
		if (!action.equals("nue_ultimate") || !victims.remove(m.getUUID())) return;
		int extra = Math.min(ticks("nue.g.extension_per_kill_seconds",1)*20,
				ticks("nue.g.extension_max_seconds",12)*20-extension);
		extension += extra;
		duration += extra;
		if (rank >= 2) unit.heal((float)(unit.getMaxHealth()*tune("nue.g.kill_heal_fraction",.05)));
	}

	private void release(Mob m) {
		var speed = m.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) speed.removeModifier(slowId);
	}

	private void abyss() {
		double radius = tune("nue.g.radius",10);
		slowed.removeIf(m -> {
			if (valid(m) && m.position().distanceToSqr(origin) <= radius*radius) return false;
			release(m);
			return true;
		});
		if (age % 5 == 0) particles(ParticleTypes.ELECTRIC_SPARK,origin.add(0,.4,0),8);
		for (var m : contacts) {
			if (m.position().distanceToSqr(origin) > radius*radius || !valid(m)) continue;
			var speed = m.getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed != null && slowed.add(m))
				speed.addOrUpdateTransientModifier(new AttributeModifier(slowId,tune("nue.g.enemy_speed_fraction",.3)-1,
						AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			var pull = origin.subtract(m.position()).multiply(1,0,1);
			if (pull.lengthSqr() >= .25) m.setDeltaMovement(m.getDeltaMovement().add(
					pull.normalize().scale(tune("nue.g.pull_strength",.1))));
			if (age % NueKit.PULSE_TICKS == 0) {
				victims.add(m.getUUID());
				unit.strike(m,damage(tune("nue.g.damage_per_second",800)));
			}
		}
		if (age < duration) return;
		if (rank >= 3) {
			victims.clear();
			float amount = damage(tune("nue.g.explosion_base",2000) + tune("nue.g.explosion_per_stat",35)*sum("pow","agi"));
			for (var m : slowed) if (unit.strike(m,amount)) {
				Vec3 away = m.position().subtract(origin).multiply(1,0,1).normalize().scale(tune("nue.g.explosion_knockback",1.2));
				m.push(away.x,tune("nue.g.explosion_lift",.5),away.z);
			}
			particles(ParticleTypes.EXPLOSION,origin,4);
		}
		end();
	}

	private void speed(String key, double amount) {
		var speed = unit.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed == null) return;
		var id = G2xmc.id("ai/" + key);
		if (amount == 0) speed.removeModifier(id);
		else speed.addOrUpdateTransientModifier(new AttributeModifier(id,amount,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	private void pulse() {
		boolean last = age >= duration;
		float amount = damage(TenKit.openSkyDamage(sum("str","int"),last));
		for (var m : contacts) if (within(m,tune("ten.q.radius",6))) unit.strike(m, amount, DamageKind.RANGED);
		WeaponSounds.shot(unit,"revolve");
		particles(ParticleTypes.CLOUD,unit.getEyePosition(),8);
		if (last) {
			recovery = ticks("ten.q.finish_ticks",10);
			end();
		}
	}

	private void empower() {
		duration = TenKit.durationTicks(rank,sum("str","int"));
		speed("ten",tune("ten.g.movement_speed_bonus",.4));
		stamina = staminaCap;
		if (rank < 3) return;
		for (int i=0;i<ticks("ten.g.stone_count",4);i++) {
			boolean hit = false;
			for (var m : contacts) if (within(m,tune("ten.g.stone_radius",3)))
				hit |= unit.strike(m, damage(tune("ten.g.stone_damage",1000)), DamageKind.MELEE);
			if (hit) duration += ticks("ten.g.stone_hit_extension_ticks",40);
		}
	}

	private void revolvers(LivingEntity focus) {
		if (age >= duration) { end(); return; }
		var gun = GameplayData.weapon("revolve").mc();
		if (age < TenKit.introTicks() || age % Math.max(1,gun.fireRateTicks()) != 0
				|| !valid(focus) || !within(focus,gun.range()) || !Hitscan.clearShot(unit,focus)) return;
		WeaponSounds.shot(unit,"revolve");
		if (unit.strike(focus,StatMath.scale(gun.damage(),channel(StatChannel.GUN_DAMAGE_PERCENT)), DamageKind.RANGED) && rank >= 2)
			unit.heal((float)tune("ten.g.hit_heal",2));
	}

	private void laser() {
		if (!valid(target) || !within(target,tune("yuk.laser.range",40)) || !Hitscan.clearShot(unit,target)) {
			recovery = ticks("yuk.laser.recovery_ticks",8);
			end();
			return;
		}
		if (age < windup || (age-windup)%ticks("yuk.laser.interval_ticks",4) != 0) return;
		if (age > windup) {
			if (stamina < cost()) {
				recovery = ticks("yuk.laser.recovery_ticks",8);
				end();
				return;
			}
			stamina -= cost();
		}
		if (age == windup) WeaponSounds.Skill.EXO.play(unit);
		beam(target,false);
	}

	private void cannon(LivingEntity focus) {
		if (age >= duration) { end(); return; }
		if (rank >= 2 && age%ticks("yuk.ultimate.rank2_tick_step",40)==0) {
			if (unit.position().distanceToSqr(origin)<.04)
				reduce((int)Math.round(tune("yuk.ultimate.rank2_cd_per_stat_seconds",.03)*sum("vit","pow")*20));
			origin = unit.position();
		}
		int period = unit.weapon() == null ? 4 : GameplayData.weapon(unit.weapon().model()).mc().fireRateTicks();
		if (rank >= 2) period = Math.max(1,(int)Math.round(period/(1+tune("yuk.ultimate.rank2_fire_rate",.25))));
		if (age % Math.max(1,period) != 0 || !valid(focus) || !within(focus,tune("yuk.ultimate.range",100))
				|| !Hitscan.clearShot(unit,focus)) return;
		WeaponSounds.Skill.EXO.play(unit);
		beam(focus,true);
	}

	private void beam(LivingEntity focus, boolean ultimate) {
		Vec3 from = unit.getEyePosition(), aim = aim(focus);
		double width = ultimate ? tune("yuk.ultimate.width",1.5) : tune("yuk.laser.width",2);
		double range = ultimate ? tune("yuk.ultimate.range",100) : tune("yuk.laser.range",40);
		float amount = damage(ultimate ? tune("yuk.ultimate.base_damage",200)
				: tune("yuk.laser.base_damage",300) + tune("yuk.laser.per_stat",3)*sum("vit","pow"));
		for (var m : contacts) if (YukKit.onBeam(from,aim,m,range,width)) {
			if (ultimate && rank >= 3) unit.piercingStrike(m, amount);
			else unit.strike(m, amount, ultimate ? DamageKind.RANGED : DamageKind.MAGIC);
		}
		double distance = Math.min(range,from.distanceTo(focus.getBoundingBox().getCenter()));
		for (double d = 1; d < distance; d+=.75) particles(ParticleTypes.END_ROD,from.add(aim.scale(d)),1);
	}
}
