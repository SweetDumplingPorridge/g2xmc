package dev.g2xmc.skill;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.combat.AttachmentEffects;
import dev.g2xmc.combat.CombatRoll;
import dev.g2xmc.net.CombatSyncPayload;
import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.combat.HandheldAim;
import dev.g2xmc.combat.Hitscan;
import dev.g2xmc.combat.WeaponSwap;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side kit for 射命丸文 (aya).
 *
 * <p>The controller owns unlock/cooldown writes and calls the hooks in this
 * class. Every transient value is kept per player in {@link State}; no vanilla
 * invulnerability or foreign attribute modifier is touched. The world state is
 * only mutated on the logical server through {@link KitTools}.
 */
public final class AyaKit {
	private static final String BREAK_SPEED_PATH = "kit/aya/break_speed";

	private enum QPhase {
		NONE,
		WINDUP,
		DASH,
		RECOVERY
	}

	private static final class State {
		double qDirX;
		double qDirZ;
		double qStepDistance;
		double qRadius;
		double qRetreat;
		double qHopHeight;
		double qOriginX;
		double qOriginY;
		double qOriginZ;
		int qRemainingSegments;
		int qWindupTicks;
		int qWindupStep;
		int qRecoveryRemaining;
		QPhase qPhase = QPhase.NONE;
		boolean qAirDash;
		boolean qAirLandingPending;
		boolean qLandingRoll;
		boolean grounded;
		boolean climbing;
		long qLastTime;
		long activeInvulnUntil;
		long passiveInvulnUntil;
		long breakSpeedUntil;
		long gChargeEnd;
		long gEnd;
		long photoNextAt;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private AyaKit() {
	}

	private static State state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), key -> new State());
	}

	private static double tune(String key, double fallback) {
		return KitTools.tune("aya." + key, fallback);
	}

	private static int ticks(String key, double fallback) {
		return (int) Math.max(0.0, Math.round(tune(key, fallback)));
	}

	private static int rank(ServerPlayer player) {
		return Math.max(0, Math.min(3, KitTools.rank(player)));
	}

	private static ServerLevel serverLevel(ServerPlayer player) {
		return player.level() instanceof ServerLevel level ? level : null;
	}

	// ---- actions ----------------------------------------------------------

	public static boolean cast(ServerPlayer player, boolean ultimate) {
		if (!KitTools.is(player, "aya")) {
			return false;
		}
		return ultimate ? castUltimate(player) : castOpenRoad(player);
	}

	private static boolean castOpenRoad(ServerPlayer player) {
		ServerLevel level = serverLevel(player);
		if (level == null) {
			return false;
		}
		State state = state(player);
		if (state.qPhase != QPhase.NONE || state.qAirLandingPending) {
			return false;
		}
		if (!KitTools.spend(player, tune("q.stamina", 300.0))) {
			return false;
		}
		long now = KitTools.now(player);
		Vec3 direction = horizontalLook(player);
		int segments = Math.max(1, ticks("q.segments", 6.0));
		double distance = Math.max(0.0, tune("q.distance", 12.0));
		int recoveryTicks = ticks("q.recovery_ticks", 6.0);
		state.qDirX = direction.x;
		state.qDirZ = direction.z;
		state.qStepDistance = distance / segments;
		state.qRadius = Math.max(0.0, tune("q.radius", 2.5));
		state.qRetreat = Math.max(0.0, tune("q.retreat", 2.0));
		state.qHopHeight = Math.max(0.0, tune("q.hop_height", 0.35));
		state.qRemainingSegments = segments;
		state.qRecoveryRemaining = recoveryTicks;
		state.qLastTime = now;
		boolean onGround = grounded(player);
		state.qAirDash = !onGround;
		if (onGround) {
			int windup = Math.max(1, ticks("q.windup_ticks", 16.0));
			state.qWindupTicks = windup;
			state.qWindupStep = 0;
			state.qOriginX = player.getX();
			state.qOriginY = player.getY();
			state.qOriginZ = player.getZ();
			state.qPhase = QPhase.WINDUP;
			state.activeInvulnUntil = Math.max(state.activeInvulnUntil,
					now + windup + segments + recoveryTicks + 1L);
		} else {
			state.qPhase = QPhase.DASH;
			state.qAirLandingPending = true;
			player.resetFallDistance();
			state.activeInvulnUntil = Math.max(state.activeInvulnUntil,
					now + segments + recoveryTicks + 1L);
		}
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
				SoundSource.PLAYERS, 0.9f, 1.3f);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK,
				player.getX() + direction.x * 1.5, player.getY() + 1.0,
				player.getZ() + direction.z * 1.5, 8, 0.4, 0.3, 0.4, 0.0);
		return true;
	}

	private static boolean castUltimate(ServerPlayer player) {
		ServerLevel level = serverLevel(player);
		if (level == null) {
			return false;
		}
		long now = KitTools.now(player);
		State state = state(player);
		if (state.gEnd > now) {
			return false;
		}
		int charge = Math.max(0, ticks("g.charge", 30.0));
		state.gChargeEnd = charge > 0 ? now + charge : 0;
		state.gEnd = now + charge + ultimateDurationTicks(rank(player));
		state.activeInvulnUntil = Math.max(state.activeInvulnUntil, state.gEnd);
		state.photoNextAt = 0L;
		if (charge > 0) dev.g2xmc.combat.WeaponSounds.Skill.SPELL_CHARGE.play(player);
		else dev.g2xmc.combat.WeaponSounds.Skill.ULTRA.play(player);
		level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.2, player.getZ(),
				12, 0.35, 0.35, 0.35, 0.02);
		return true;
	}

	static int ultimateDurationTicks(int rank) {
		int duration = ticks("g.base_duration", 80.0);
		if (rank >= 2) {
			duration += ticks("g.rank2_duration", 40.0);
		}
		if (rank >= 3) {
			duration += ticks("g.rank3_duration", 40.0);
		}
		return Math.max(1, duration);
	}

	static double windOriginalDamage(ServerPlayer player) {
		return windOriginalDamage(KitTools.stat(player, "dex") + KitTools.stat(player, "agi"));
	}

	static double windOriginalDamage(int stats) {
		double base = tune("q.damage_base", 450.0);
		double perStat = tune("q.damage_per_stat", 7.5);
		return Math.max(0.0, base + perStat * stats);
	}

	/** Fall damage may run before the end-of-tick landing check. Consume the cue once. */
	public static boolean finishAirLanding(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		if (state == null || !state.qAirLandingPending || !KitTools.is(player, "aya")) return false;
		state.qAirLandingPending = false;
		state.qPhase = QPhase.NONE;
		state.qRemainingSegments = 0;
		state.qLandingRoll = CombatRoll.land(player, true);
		return state.qLandingRoll;
	}

	// ---- per-tick state ---------------------------------------------------

	public static void tick(ServerPlayer player) {
		if (!KitTools.is(player, "aya")) {
			clear(player);
			return;
		}
		long now = KitTools.now(player);
		State state = state(player);
		boolean climbing = player.onClimbable() && player.getDeltaMovement().y > 0.02;
		boolean jumped = state.grounded && !player.onGround() && !climbing && player.getDeltaMovement().y > 0.1;
		if (jumped || (climbing && !state.climbing)) KitTools.spend(player, jumpClimbCost(player, 0));
		state.grounded = player.onGround();
		state.climbing = climbing;
		if (state.breakSpeedUntil > 0L && now >= state.breakSpeedUntil) {
			state.breakSpeedUntil = 0L;
			removeModifier(player, BREAK_SPEED_PATH);
		}
		if (state.qLandingRoll && !CombatRoll.rolling(player)) state.qLandingRoll = false;
		if (state.qAirLandingPending && grounded(player)) finishAirLanding(player);
		if (state.qPhase == QPhase.WINDUP && now > state.qLastTime) {
			state.qLastTime = now;
			state.qWindupStep++;
			stepWindup(player, state);
			if (state.qWindupStep >= state.qWindupTicks) {
				state.qPhase = QPhase.DASH;
			}
		} else if (state.qPhase == QPhase.DASH && now > state.qLastTime) {
			state.qLastTime = now;
			stepOpenRoad(player, state);
			if (state.qRemainingSegments > 0) {
				state.qRemainingSegments--;
			}
			if (state.qRemainingSegments <= 0) {
				beginRecovery(state);
			}
		} else if (state.qPhase == QPhase.RECOVERY && now > state.qLastTime) {
			state.qLastTime = now;
			if (state.qRecoveryRemaining > 0) {
				state.qRecoveryRemaining--;
			}
			if (state.qRecoveryRemaining <= 0) {
				state.qPhase = QPhase.NONE;
			}
		}
		if (state.activeInvulnUntil > 0L && now >= state.activeInvulnUntil) {
			state.activeInvulnUntil = 0L;
		}
		if (state.passiveInvulnUntil > 0L && now >= state.passiveInvulnUntil) {
			state.passiveInvulnUntil = 0L;
		}
		openSpellCard(player, state, now);
		if (state.gEnd > 0L && now >= state.gEnd) {
			state.gEnd = 0L;
			state.gChargeEnd = 0L;
		}
	}

	public static void clear(ServerPlayer player) {
		STATES.remove(player.getUUID());
		removeModifier(player, BREAK_SPEED_PATH);
	}

	public static boolean invulnerable(ServerPlayer player) {
		if (!KitTools.is(player, "aya")) {
			return false;
		}
		State state = STATES.get(player.getUUID());
		if (state == null) {
			return false;
		}
		long now = KitTools.now(player);
		return state.activeInvulnUntil > now || state.passiveInvulnUntil > now;
	}

	static boolean showingSkill(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && (state.qPhase != QPhase.NONE || state.qAirLandingPending
				|| state.qLandingRoll || state.gEnd > KitTools.now(player));
	}

	static boolean spinning(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && state.qPhase == QPhase.DASH;
	}

	static float dashYaw(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return (float) Math.toDegrees(Math.atan2(-state.qDirX, state.qDirZ));
	}

	public static boolean actionLocked(ServerPlayer player) {
		if (!KitTools.is(player, "aya")) {
			return false;
		}
		State state = STATES.get(player.getUUID());
		return state != null && (state.qPhase == QPhase.WINDUP || state.qPhase == QPhase.RECOVERY);
	}

	// ---- camera and ultimate photo ---------------------------------------

	public static boolean photographing(ServerPlayer player) {
		if (!KitTools.is(player, "aya")) {
			return false;
		}
		State state = STATES.get(player.getUUID());
		if (state == null) {
			return false;
		}
		long now = KitTools.now(player);
		return state.gEnd > 0L && now < state.gEnd;
	}

	// A shot can arrive on the boundary before the normal player tick. Consume the
	// same transition in either order, even when the player never presses fire.
	private static void openSpellCard(ServerPlayer player, State state, long now) {
		if (state.gChargeEnd == 0 || now < state.gChargeEnd || now >= state.gEnd) return;
		state.gChargeEnd = 0;
		dev.g2xmc.combat.WeaponSounds.Skill.ULTRA.play(player);
	}

	public static boolean camera(ServerPlayer player) {
		return camera(player, false);
	}

	public static boolean camera(ServerPlayer player, boolean doubleExposure) {
		return camera(player, doubleExposure, 0);
	}

	public static boolean camera(ServerPlayer player, boolean doubleExposure, int shoulder) {
		return camera(player, doubleExposure, shoulder, null);
	}

	public static boolean camera(ServerPlayer player, boolean doubleExposure, int shoulder, HandheldAim.Muzzle lens) {
		if (!KitTools.is(player, "aya")) {
			return false;
		}
		long now = KitTools.now(player);
		State state = state(player);
		boolean inUltimate = state.gEnd > 0L && now < state.gEnd;
		if (inUltimate) {
			if (now < state.gChargeEnd) return false;
			openSpellCard(player, state, now);
		} else if (state.gEnd > 0L) {
			state.gEnd = 0L;
			state.gChargeEnd = 0L;
		}
		if (now < state.photoNextAt) {
			return false;
		}
		int rank = rank(player);
		if (inUltimate) lens = null;
		Vec3 axis = lens == null ? Hitscan.shotDirection(player, shoulder) : lens.forward();
		int kills = photo(player, inUltimate, rank, doubleExposure, axis, lens);
		state.photoNextAt = now + Math.max(1, ticks("camera.interval", 3.0));
		if (!inUltimate) {
			int reduction = killCooldownReductionTicks(kills, false, rank);
			if (reduction > 0) {
				KitTools.reduce(player, reduction);
			}
		}
		return true;
	}

	static int killCooldownReductionTicks(int kills, boolean ultimate, int rank) {
		if (ultimate || rank < 2 || kills <= 0) {
			return 0;
		}
		long perKill = Math.max(0L, Math.round(tune("camera.kill_reduction_ticks", 200.0)));
		return (int) Math.min(Integer.MAX_VALUE, perKill * kills);
	}

	static double cameraOriginalDamage(ServerPlayer player, int rank) {
		return cameraOriginalDamage(KitTools.stat(player, "dex") + KitTools.stat(player, "agi"),rank);
	}

	static double cameraOriginalDamage(int stats, int rank) {
		double base = tune("camera.damage", 400.0);
		if (rank >= 3) {
			base += tune("g.rank3_per_stat", 4.0) * stats;
		}
		return Math.max(0.0, base);
	}

	public static double cameraRange(boolean ultimate) {
		double base = ultimate ? Math.max(0.0, tune("camera.range", 25.0))
				: dev.g2xmc.data.GameplayData.weapon("camera").mc().range();
		return dev.g2xmc.data.GameplayData.rangeModel().effectiveRange(base);
	}

	public static double cameraMinCos() {
		double baseCos = Math.max(-1.0, Math.min(1.0, tune("camera.front_cos", 0.5)));
		double angleScale = Math.max(0.0, Math.min(1.0, tune("camera.front_angle_scale", 0.6)));
		return Math.cos(Math.toRadians(Math.toDegrees(Math.acos(baseCos)) * angleScale));
	}

	private static int photo(ServerPlayer player, boolean ultimate, int rank, boolean doubleExposure, Vec3 look, HandheldAim.Muzzle lens) {
		ServerLevel level = serverLevel(player);
		if (level == null) {
			return 0;
		}
		var camera = dev.g2xmc.data.GameplayData.weapon("camera");
		double range = cameraRange(ultimate);
		double minCos = cameraMinCos();
		double raw = cameraOriginalDamage(player, rank);
		if (!ultimate) raw += camera.original().gunDamage() - tune("camera.damage", 400.0);
		float amount = ultimate ? KitTools.damage(player, raw, true) : KitTools.passiveDamage(player, raw);
		if (!ultimate && doubleExposure) amount *= 1.6f;
		Vec3 origin = lens == null ? player.getEyePosition() : lens.tip();
		boolean covered = lens != null && !Hitscan.clearLens(player, lens);
		List<LivingEntity> targets = lens == null ? KitTools.enemies(player, player.position(), range)
				: covered ? List.of() : level.getEntitiesOfClass(LivingEntity.class,
						new net.minecraft.world.phys.AABB(origin, origin).inflate(range),
						e -> KitTools.canHit(player, e) && e.getEyePosition().distanceToSqr(origin) <= range * range);
		int kills = 0;
		for (LivingEntity target : targets) {
			if (target == player || !target.isAlive()) {
				continue;
			}
			boolean touching = lens != null && (target.getBoundingBox().contains(origin)
					|| target.getBoundingBox().clip(lens.pivot(), origin).isPresent());
			if (!touching && (look.dot(target.getEyePosition().subtract(origin).normalize()) < minCos
					|| lens != null && !Hitscan.clear(player, origin, target.getEyePosition()))) {
				continue;
			}
			if (!KitTools.hit(player, target, amount, DamageKind.MAGIC)) {
				continue;
			}
			if (!ultimate) dev.g2xmc.talent.TalentActions.pointBlank(player, target, player.distanceTo(target));
			// Attribution is decided by this photo's own damage event, not by
			// whatever state the player is in later when something settles.
			if (target.isDeadOrDying() || target.getHealth() <= 0.0f) {
				kills++;
				awardResearch(player);
			}
		}
		Vec3 at = origin.add(look.scale(2));
		if (lens != null && (covered || !Hitscan.clear(player, origin, at))) at = covered ? lens.eye() : origin;
		flash(player, level, at);
		return kills;
	}

	private static void awardResearch(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		if (profile.tech < Long.MAX_VALUE) {
			profile.tech += 1L;
		}
	}

	private static void flash(ServerPlayer player, ServerLevel level, Vec3 at) {
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z,
				16, 0.35, 0.35, 0.35, 0.02);
		dev.g2xmc.combat.WeaponSounds.shot(player, "camera");
		KitTools.noise(player, dev.g2xmc.data.GameplayData.weapon("camera").mc().noise());
	}

	// ---- passive triggers -------------------------------------------------

	public static void onRoll(ServerPlayer player) {
		if (!KitTools.is(player, "aya")) {
			return;
		}
		int slot = WeaponSwap.activeSlot(player);
		if (slot < 0 || slot == WeaponLoadout.MELEE) {
			return;
		}
		PlayerProfile profile = Profiles.get(player);
		GunState current = profile.loadout.get(slot);
		if (current.isEmpty()) {
			return;
		}
		GunState gun = current;
		WeaponDefinition def = gun.definition();
		if (def == null) {
			return;
		}
		AttachmentEffects effects = AttachmentEffects.resolve(def.id(), WeaponAttachments.of(gun));
		int capacity = effects.magazineCapacity(player, def.mc().magazine());
		int magazine = Math.max(0, gun.magazine());
		int missing = Math.max(0, capacity - magazine);
		if (missing <= 0) {
			return;
		}
		double fraction = Math.max(0.0, tune("roll.reload_fraction", 0.10));
		int cap = Math.max(0, (int) Math.round(tune("roll.reload_cap", 5.0)));
		int desired = fraction <= 0.0 || cap <= 0 ? 0
				: Math.max(1, (int) Math.floor(capacity * fraction));
		int rounds = Math.min(missing, Math.min(cap, desired));
		if (rounds <= 0) {
			return;
		}
		if (!WeaponReserve.unlimited(def, slot, gun)) {
			rounds = Math.min(rounds, WeaponReserve.of(gun));
			if (rounds <= 0 || !WeaponReserve.withdraw(def, gun, slot, rounds)) {
				return;
			}
		}
		gun.setMagazine(magazine + rounds);
		CombatSyncPayload.send(player);
	}

	public static void onBreak(ServerPlayer player) {
		if (!KitTools.is(player, "aya")) {
			return;
		}
		long now = KitTools.now(player);
		State state = state(player);
		if (SkillTimers.remaining(player, "aya_break") > 0) {
			return;
		}
		int invulnerableTicks = ticks("break.invuln_ticks", 30.0);
		if (invulnerableTicks > 0) {
			state.passiveInvulnUntil = Math.max(state.passiveInvulnUntil, now + invulnerableTicks);
		}
		int speedTicks = ticks("break.speed_ticks", 30.0);
		double speed = tune("break.speed", 0.30);
		if (speedTicks > 0 && speed > 0.0) {
			state.breakSpeedUntil = Math.max(state.breakSpeedUntil, now + speedTicks);
			applyModifier(player, BREAK_SPEED_PATH, speed);
		}
		SkillTimers.begin(player, "aya_break", ticks("break.cooldown_ticks", 1800.0));
	}

	// ---- passive hooks for the controller --------------------------------

	public static double dodge(ServerPlayer player, double original) {
		return KitTools.is(player, "aya") ? original + tune("dodge", 0.05) : original;
	}

	public static double staminaRegen(ServerPlayer player, double original) {
		if (!KitTools.is(player, "aya") || !nightOpenAir(player)) {
			return original;
		}
		return original * (1.0 + Math.max(0.0, tune("night_stamina_regen", 0.25)));
	}

	public static double fallDamage(ServerPlayer player, double original) {
		if (!KitTools.is(player, "aya")) {
			return original;
		}
		double reduction = Math.max(0.0, Math.min(1.0, tune("fall_reduction", 0.40)));
		return Math.max(0.0, original) * (1.0 - reduction);
	}

	public static double painDelay(ServerPlayer player, double original) {
		return KitTools.is(player, "aya") ? original + tune("pain_delay", -0.20) : original;
	}

	public static int slideTicks(ServerPlayer player, int original) {
		if (!KitTools.is(player, "aya")) {
			return original;
		}
		double multiplier = Math.max(0.0, tune("slide_distance_mult", 1.25));
		return (int) Math.max(1L, Math.round(original * multiplier));
	}

	public static double jumpClimbCost(ServerPlayer player, double original) {
		return KitTools.is(player, "aya") ? Math.max(0.0, tune("jump_climb_stamina", 25.0)) : original;
	}

	public static double meleeReach(ServerPlayer player, double original) {
		return KitTools.is(player, "aya") ? original * Math.max(0.0, tune("melee_reach_mult", 1.5)) : original;
	}

	public static double meleeDamage(ServerPlayer player, double original) {
		return KitTools.is(player, "aya") ? original * Math.max(0.0, tune("melee_damage_mult", 0.75)) : original;
	}

	public static double meleeCooldown(ServerPlayer player, double original) {
		return KitTools.is(player, "aya") ? original * Math.max(0.0, tune("melee_cooldown_mult", 1.0)) : original;
	}

	public static double meleeKnockback(ServerPlayer player, double original) {
		return KitTools.is(player, "aya") ? original * Math.max(0.0, tune("melee_knockback_mult", 1.75)) : original;
	}

	// ---- helpers ----------------------------------------------------------

	private static void applyModifier(ServerPlayer player, String path, double amount) {
		AttributeInstance instance = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (instance == null) {
			return;
		}
		instance.addOrUpdateTransientModifier(new AttributeModifier(G2xmc.id(path), amount,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	private static void removeModifier(ServerPlayer player, String path) {
		AttributeInstance instance = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (instance == null) {
			return;
		}
		Identifier id = G2xmc.id(path);
		instance.removeModifier(id);
	}

	private static Vec3 horizontalLook(ServerPlayer player) {
		Vec3 look = player.getLookAngle();
		Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
		if (horizontal.lengthSqr() < 1.0E-4) {
			Vec3 fallback = Vec3.directionFromRotation(0.0f, player.getYRot());
			horizontal = new Vec3(fallback.x, 0.0, fallback.z);
		}
		return horizontal.lengthSqr() < 1.0E-8 ? new Vec3(0.0, 0.0, 1.0) : horizontal.normalize();
	}

	private static boolean grounded(ServerPlayer player) {
		if (player.isPassenger()) {
			return false;
		}
		if (player.onGround()) {
			return true;
		}
		if (player.getDeltaMovement().y > 0.1 || !(player.level() instanceof ServerLevel level)) {
			return false;
		}
		return !level.noCollision(player, player.getBoundingBox().move(0.0, -0.08, 0.0));
	}

	private static void stepWindup(ServerPlayer player, State state) {
		ServerLevel level = serverLevel(player);
		if (level == null) {
			state.qPhase = QPhase.NONE;
			return;
		}
		double progress = Math.min(1.0,
				(double) state.qWindupStep / Math.max(1, state.qWindupTicks));
		// Reference 31.88 to 32.22: the hop ends at the white ring.
		// Stay planted for the remaining anticipation before the dash at 32.68.
		double hop = Math.min(1.0, progress * 16 / 7);
		double back = state.qRetreat * (1 - (1 - hop) * (1 - hop));
		double lift = state.qHopHeight * Math.sin(Math.PI * hop);
		Vec3 desired = new Vec3(state.qOriginX - state.qDirX * back,
				state.qOriginY + lift, state.qOriginZ - state.qDirZ * back);
		moveTo(player, level, desired);
	}

	private static void moveTo(ServerPlayer player, ServerLevel level, Vec3 desired) {
		Vec3 delta = desired.subtract(player.position());
		if (delta.lengthSqr() < 1.0E-12) {
			return;
		}
		AABB box = player.getBoundingBox();
		Vec3 moved = Entity.collideBoundingBox(player, delta, box, level,
				level.getEntityCollisions(player, box.expandTowards(delta)));
		AABB next = box.move(moved);
		if (!level.getWorldBorder().isWithinBounds(next)
				|| !level.hasChunksAt((int) Math.floor(next.minX), (int) Math.floor(next.minZ),
						(int) Math.floor(next.maxX), (int) Math.floor(next.maxZ))
				|| !level.noCollision(player, next)) {
			return;
		}
		Vec3 destination = player.position().add(moved);
		player.teleportTo(destination.x, destination.y, destination.z);
	}

	private static void beginRecovery(State state) {
		state.qRemainingSegments = 0;
		state.qPhase = state.qRecoveryRemaining > 0 ? QPhase.RECOVERY : QPhase.NONE;
	}

	private static void stepOpenRoad(ServerPlayer player, State state) {
		ServerLevel level = serverLevel(player);
		if (level == null) {
			state.qRemainingSegments = 0;
			return;
		}
		Vec3 direction = new Vec3(state.qDirX, 0.0, state.qDirZ);
		double stepDistance = Math.max(0.0, state.qStepDistance);
		boolean blocked = stepDistance <= 1.0E-9;
		if (!blocked) {
			Vec3 moved = travel(player, level, direction, stepDistance, !state.qAirDash);
			if (moved.lengthSqr() > 1.0E-12) {
				Vec3 destination = player.position().add(moved);
				windTrail(level, player.position(), moved, direction, state.qRemainingSegments);
				player.teleportTo(destination.x, destination.y, destination.z);
			}
			if (moved.lengthSqr() < stepDistance * stepDistance - 1.0E-6) {
				blocked = true;
			}
		}
		float amount = KitTools.damage(player, windOriginalDamage(player), false);
		double knockback = Math.max(0.0, tune("q.knockback", 0.9));
		double knockbackUp = Math.max(0.0, tune("q.knockback_up", 0.45));
		Set<UUID> seen = new HashSet<>();
		for (LivingEntity target : KitTools.enemies(player, player.position(), state.qRadius)) {
			if (target == player || !target.isAlive() || !seen.add(target.getUUID())) {
				continue;
			}
			if (KitTools.hit(player, target, amount, DamageKind.MAGIC)) {
				target.push(direction.x * knockback, knockbackUp, direction.z * knockback);
			}
		}
		if (blocked) {
			state.qRemainingSegments = 0;
		}
	}

	// Two thin spirals follow only the unblocked segment. Vanilla small gusts fade in 12–15 ticks.
	static void windTrail(ServerLevel level, Vec3 start, Vec3 moved, Vec3 axis, int segment) {
		for (int i = 0; i < 3; i++) {
			double fraction = (i + .5) / 3;
			Vec3 center = start.add(moved.scale(fraction)).add(0, .92, 0);
			double phase = (fraction - segment) * Math.PI * 2 / 3;
			double side = Math.cos(phase) * .64;
			for (int sign = -1; sign <= 1; sign += 2) {
				level.sendParticles(ParticleTypes.SMALL_GUST, center.x + sign * axis.z * side,
						center.y + sign * Math.sin(phase) * .64, center.z - sign * axis.x * side,
						5, .13, .14, .13, 0);
			}
		}
	}

	private static Vec3 travel(ServerPlayer player, ServerLevel level, Vec3 direction, double distance,
			boolean requireSupport) {
		if (distance <= 0.0 || direction.lengthSqr() < 1.0E-12) {
			return Vec3.ZERO;
		}
		Vec3 unit = direction.normalize();
		int steps = (int) Math.ceil(distance / 0.25);
		Vec3 moved = Vec3.ZERO;
		for (int i = 0; i < steps; i++) {
			double remaining = distance - moved.length();
			if (remaining <= 1.0E-9) {
				break;
			}
			Vec3 delta = unit.scale(Math.min(0.25, remaining));
			AABB box = player.getBoundingBox().move(moved);
			AABB next = box.move(delta);
			if (!level.getWorldBorder().isWithinBounds(next)
					|| !level.hasChunksAt((int) Math.floor(next.minX), (int) Math.floor(next.minZ),
							(int) Math.floor(next.maxX), (int) Math.floor(next.maxZ))) {
				break;
			}
			Vec3 clipped = Entity.collideBoundingBox(player, delta, box, level,
					level.getEntityCollisions(player, box.expandTowards(delta)));
			if (clipped.lengthSqr() < delta.lengthSqr() - 1.0E-12) {
				break;
			}
			if (!level.noCollision(player, next)
					|| (requireSupport && !hasSupport(level, player, next))) {
				break;
			}
			moved = moved.add(delta);
		}
		return moved;
	}

	private static boolean hasSupport(ServerLevel level, ServerPlayer player, AABB box) {
		return !level.noCollision(player, box.move(0.0, -0.25, 0.0));
	}

	private static boolean nightOpenAir(ServerPlayer player) {
		ServerLevel level = serverLevel(player);
		if (level == null) {
			return false;
		}
		long time = Level.OVERWORLD.equals(level.dimension())
				? Math.floorMod(level.getDefaultClockTime(), 24000L)
				: Math.floorMod(level.getGameTime(), 24000L);
		if (time < 13000L || time > 23000L) {
			return false;
		}
		BlockPos pos = player.blockPosition();
		return level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) <= pos.getY();
	}
}
