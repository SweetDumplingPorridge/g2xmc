package dev.g2xmc.skill;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.combat.AttachmentEffects;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponSwap;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.net.CombatSyncPayload;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 比那名居天子 role kit.
 *
 * <p>All state is per player and server-authoritative. {@link #cast} only
 * executes the Q/G effects; unlock and cooldown checks stay in the caller.
 * {@link #invulnerable} reports only this kit's invulnerability window and never
 * writes {@code setInvulnerable} or vanilla i-frames, so external invulnerability
 * stays independent. Values marked as MC adaptation are tunable through
 * {@link KitTools#tune} with the {@code ten.*} key prefix.
 *
 * <p>Hooks the main controller wires outside this class:
 * <ul>
 *   <li>{@link #onLethal} — before a fatal enemy hit becomes a normal death/downed entry.</li>
 *   <li>{@link #unlimited} — before a revolver shot consumes a magazine round.</li>
 *   <li>{@link #alone} — solo or only downed allies nearby, for refill speed and crit.</li>
 *   <li>{@link #onBulletHit} — after a successful player bullet hit.</li>
 *   <li>{@link #ignoresPain}, {@link #keepsStaminaFull} — pain accrual and stamina drain while G is active.</li>
 *   <li>{@link #blocksAim}, {@link #blocksReload} — shoulder aim and active reload gates.</li>
 *   <li>{@link #blink} — Ten's dodge/step action instead of roll.</li>
 *   <li>Permanent stat hooks: {@link #fleshEfficiencyBonus}, {@link #lootRateMultiplier},
 *       {@link #movementSpreadPenaltyScale}, melee accessors and {@link #critChanceBonus}.</li>
 * </ul>
 */
public final class TenKit {
	private static final String CHARACTER_ID = "ten";
	private static final String REVOLVER_ID = "revolve";

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** Passive lethal trigger cooldown, preserved across {@link #clear}. */

	private static final class State {
		long invulnerableUntil;
		int qSegmentsRemaining;
		long qNextTick;
		long finishUntil;
		long ultimateUntil;
		long introUntil;
		int ultimateRank;
		boolean lethalActive;
		long lethalUntil;
		int refillProgress;
	}

	private TenKit() {
	}

	/** Executes Ten's active ({@code false}) or ultimate ({@code true}) without unlock/CD checks. */
	public static boolean cast(ServerPlayer player, boolean ultimate) {
		if (player == null || !KitTools.is(player, CHARACTER_ID)) {
			return false;
		}
		State state = state(player);
		if (state.lethalActive) {
			return false;
		}
		if (ultimate) {
			return castUltimate(player, state);
		}
		return castActive(player, state);
	}

	/** Advances every timed Ten effect for one player. Called once per server tick. */
	public static void tick(ServerPlayer player) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		State state = STATES.get(id);
		if (!KitTools.is(player, CHARACTER_ID)) {
			if (state != null) {
				removeUltimateModifiers(player);
				STATES.remove(id);
			}
			return;
		}
		if (state == null) {
			state = state(player);
		}
		long now = KitTools.now(player);
		if (state.ultimateUntil > 0 && now >= state.ultimateUntil) {
			endUltimate(player, state);
		}
		if (state.qSegmentsRemaining > 0 && now >= state.qNextTick) {
			int interval = Math.max(1, tuneInt("ten.q.interval_ticks", 24));
			while (state.qSegmentsRemaining > 0 && now >= state.qNextTick) {
				boolean last = state.qSegmentsRemaining == 1;
				pulseOpenSky(player, last);
				if (last) state.finishUntil = now + finishTicks();
				state.qSegmentsRemaining--;
				state.qNextTick += interval;
			}
		}
		if (state.lethalActive && now >= state.lethalUntil) {
			finishLethal(player, state);
		}
		autoRefill(player, state);
	}

	/** Removes all transient Ten effects and attribute modifiers for a player. */
	public static void clear(ServerPlayer player) {
		if (player == null) {
			return;
		}
		STATES.remove(player.getUUID());
		removeUltimateModifiers(player);
	}

	/** Only this kit's invulnerability window; the controller asks before applying damage. */
	public static boolean invulnerable(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		State state = STATES.get(player.getUUID());
		if (state == null) {
			return false;
		}
		return state.lethalActive || KitTools.now(player) < Math.max(state.invulnerableUntil, state.introUntil);
	}

	static int introTicks() {
		return Math.clamp(tuneInt("ten.g.intro_ticks", 16), 1, 100);
	}

	static boolean intro(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && KitTools.now(player) < state.introUntil;
	}

	static int finishTicks() {
		return Math.clamp(tuneInt("ten.q.finish_ticks", 10), 1, 40);
	}

	static boolean finishing(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && state.qSegmentsRemaining == 0 && KitTools.now(player) < state.finishUntil;
	}

	static boolean openSky(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && state.qSegmentsRemaining > 0;
	}

	/** Takes over a fatal enemy attack: auto 开天, then downed if enemies remain or 1% health. */
	public static boolean onLethal(ServerPlayer player) {
		if (player == null || !KitTools.is(player, CHARACTER_ID) || Downed.isDowned(player)
				|| player.isSpectator()) {
			return false;
		}
		long now = KitTools.now(player);
		if (SkillTimers.remaining(player, "ten_lethal") > 0) {
			return false;
		}
		State state = state(player);
		if (state.lethalActive) {
			return false;
		}
		SkillTimers.begin(player, "ten_lethal", Math.max(0, tuneInt("ten.lethal.cooldown_ticks", 600)));
		state.lethalActive = true;
		state.lethalUntil = now + Math.max(1, tuneInt("ten.lethal.duration_ticks", 100));
		float floor = Math.min(player.getMaxHealth(), Math.max(1.0f, player.getHealth()));
		player.setHealth(floor);
		beginOpenSky(player, state, now);
		state.invulnerableUntil = Math.max(state.invulnerableUntil, state.lethalUntil);
		return true;
	}

	/** True while G allows Ten's revolver to fire without consuming magazine rounds. */
	public static boolean unlimited(ServerPlayer player) {
		if (player == null || !KitTools.is(player, CHARACTER_ID) || !ultimateActive(player)) {
			return false;
		}
		if (WeaponSwap.activeSlot(player) != WeaponLoadout.SIDEARM) {
			return false;
		}
		GunState gun = Profiles.get(player).loadout.get(WeaponLoadout.SIDEARM);
		return !gun.isEmpty() && REVOLVER_ID.equals(gun.model());
	}

	/** True when no conscious other player is nearby; a downed ally does not break solitude. */
	public static boolean alone(ServerPlayer player) {
		if (player == null || !KitTools.is(player, CHARACTER_ID)
				|| !(player.level() instanceof ServerLevel level)) {
			return false;
		}
		double radius = Math.max(0.0, tune("ten.alone.radius", 32.0));
		double radiusSqr = radius * radius;
		for (ServerPlayer other : level.players()) {
			if (other == player || !other.isAlive() || other.isSpectator() || Downed.isDowned(other)) {
				continue;
			}
			if (radius > 0.0 && other.distanceToSqr(player) > radiusSqr) {
				continue;
			}
			return false;
		}
		return true;
	}

	/** Called after one of Ten's bullets hit a target; rank II+ G heals per hit. */
	public static void onBulletHit(ServerPlayer player) {
		if (player == null || !KitTools.is(player, CHARACTER_ID) || !ultimateActive(player)) {
			return;
		}
		State state = STATES.get(player.getUUID());
		if (state == null || state.ultimateRank < 2) {
			return;
		}
		double heal = Math.max(0.0, tune("ten.g.hit_heal", 2.0));
		if (heal > 0.0) {
			KitTools.heal(player, heal);
		}
	}

	/** True while G is active; the pain bar must not accrue new deferred damage. */
	public static boolean ignoresPain(ServerPlayer player) {
		return ultimateActive(player);
	}

	/** True while G is active; the stamina pool stays full. */
	public static boolean keepsStaminaFull(ServerPlayer player) {
		return ultimateActive(player);
	}

	/** True while Ten's G buff window is open. */
	public static boolean ultimateActive(ServerPlayer player) {
		if (player == null || !KitTools.is(player, CHARACTER_ID)) {
			return false;
		}
		State state = STATES.get(player.getUUID());
		return state != null && state.ultimateUntil > KitTools.now(player);
	}

	/** Remaining G buff ticks, for HUD/tests. */
	public static long ultimateRemainingTicks(ServerPlayer player) {
		if (player == null || !KitTools.is(player, CHARACTER_ID)) {
			return 0L;
		}
		State state = STATES.get(player.getUUID());
		if (state == null) {
			return 0L;
		}
		return Math.max(0L, state.ultimateUntil - KitTools.now(player));
	}

	/** All Ten weapons refuse shoulder aim. */
	public static boolean blocksAim(ServerPlayer player) {
		return player != null && KitTools.is(player, CHARACTER_ID);
	}

	/** Ten's dual revolver refuses active reload; other weapons still reload normally. */
	public static boolean blocksReload(ServerPlayer player) {
		return blocksReload(player, WeaponSwap.activeSlot(player));
	}

	/** Slot-aware active reload gate; only the revolver in the sidearm slot is refused. */
	public static boolean blocksReload(ServerPlayer player, int slot) {
		if (player == null || !KitTools.is(player, CHARACTER_ID) || slot != WeaponLoadout.SIDEARM) {
			return false;
		}
		GunState gun = Profiles.get(player).loadout.get(slot);
		return !gun.isEmpty() && REVOLVER_ID.equals(gun.model());
	}

	/** Ten's step: spends stamina, moves by a clipped distance and grants at most 8 ticks invulnerability. */
	public static boolean blink(ServerPlayer player) {
		if (player == null || !KitTools.is(player, CHARACTER_ID)
				|| !(player.level() instanceof ServerLevel level)
				|| !ActionGate.canActWhileNotStunned(player)
				|| !SkillExecutor.mayTravel(player.isPassenger(), player.isSleeping())) {
			return false;
		}
		Vec3 look = player.getLookAngle();
		Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
		if (horizontal.lengthSqr() < 1.0E-4) {
			Vec3 facing = Vec3.directionFromRotation(0.0f, player.getYRot());
			horizontal = new Vec3(facing.x, 0.0, facing.z);
		}
		if (horizontal.lengthSqr() < 1.0E-8) {
			return false;
		}
		double distance = Math.max(0.5, tune("ten.blink.distance", 4.0));
		int steps = Math.max(1, (int) Math.ceil(distance / 0.25));
		Vec3 step = horizontal.normalize().scale(distance / steps);
		Vec3 destination = player.position();
		AABB box = player.getBoundingBox();
		for (int i = 0; i < steps; i++) {
			AABB next = box.move(step);
			if (!level.getWorldBorder().isWithinBounds(next)
					|| !level.hasChunksAt((int) Math.floor(next.minX), (int) Math.floor(next.minZ),
							(int) Math.floor(next.maxX), (int) Math.floor(next.maxZ))) {
				break;
			}
			Vec3 clipped = Entity.collideBoundingBox(player, step, box, level,
					level.getEntityCollisions(player, box.expandTowards(step)));
			if (clipped.subtract(step).lengthSqr() > 1.0E-12 || !level.noCollision(player, next)) {
				break;
			}
			destination = destination.add(step);
			box = next;
		}
		if (destination.distanceToSqr(player.position()) < 1.0E-8) {
			return false;
		}
		if (!KitTools.spend(player, Math.max(0.0, tune("ten.blink.stamina_cost", 200.0)))) {
			return false;
		}
		player.teleportTo(destination.x, destination.y, destination.z);
		State state = state(player);
		int invulnerable = (int) Math.max(0.0, Math.min(8.0,
				Math.round(tune("ten.blink.invulnerable_ticks", 8.0))));
		state.invulnerableUntil = Math.max(state.invulnerableUntil, KitTools.now(player) + invulnerable);
		level.sendParticles(ParticleTypes.CLOUD, destination.x, destination.y + 0.5, destination.z,
				16, 0.3, 0.2, 0.3, 0.02);
		level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
				SoundSource.PLAYERS, 0.7f, 1.6f);
		return true;
	}

	/** Additive flesh efficiency bonus for Ten (+40% by default). */
	public static double fleshEfficiencyBonus(ServerPlayer player) {
		return isTen(player) ? tune("ten.passive.flesh_efficiency_bonus", 0.4) : 0.0;
	}

	/** Multiplier on item drop rolls for Ten (+25% by default). */
	public static double lootRateMultiplier(ServerPlayer player) {
		return isTen(player) ? Math.max(0.0, 1.0 + tune("ten.passive.loot_rate_bonus", 0.25)) : 1.0;
	}

	/** Scale on the moving-aim spread penalty: Ten halves it. */
	public static double movementSpreadPenaltyScale(ServerPlayer player) {
		return isTen(player) ? Math.max(0.0, tune("ten.passive.movement_spread_scale", 0.5)) : 1.0;
	}

	/** Crit chance bonus when Ten is alone or only downed allies are nearby. */
	public static double critChanceBonus(ServerPlayer player) {
		return isTen(player) && alone(player) ? Math.max(0.0, tune("ten.passive.alone_crit_bonus", 0.10)) : 0.0;
	}

	public static double meleeReachMultiplier(ServerPlayer player) {
		return isTen(player) ? Math.max(0.1, tune("ten.melee.reach_multiplier", 1.5)) : 1.0;
	}

	public static double meleeDamageMultiplier(ServerPlayer player) {
		return isTen(player) ? Math.max(0.0, tune("ten.melee.damage_multiplier", 1.0)) : 1.0;
	}

	public static double meleeCooldownMultiplier(ServerPlayer player) {
		return isTen(player) ? Math.max(0.05, tune("ten.melee.cooldown_multiplier", 0.5)) : 1.0;
	}

	public static double meleeKnockback(ServerPlayer player) {
		return isTen(player) ? Math.max(0.0, tune("ten.melee.knockback", 0.3)) : 0.0;
	}

	private static boolean castActive(ServerPlayer player, State state) {
		long now = KitTools.now(player);
		if (state.qSegmentsRemaining > 0) {
			return false;
		}
		beginOpenSky(player, state, now);
		return true;
	}

	private static void beginOpenSky(ServerPlayer player, State state, long now) {
		int segments = Math.max(1, (int) Math.round(tune("ten.q.segments", 3.0)));
		int interval = Math.max(1, tuneInt("ten.q.interval_ticks", 24));
		pulseOpenSky(player, segments == 1);
		state.qSegmentsRemaining = segments - 1;
		state.qNextTick = now + interval;
		state.finishUntil = segments == 1 ? now + finishTicks() : 0;
		long invulnerableUntil = now + (long) (segments - 1) * interval + 1L;
		state.invulnerableUntil = Math.max(state.invulnerableUntil, invulnerableUntil);
	}

	private static void pulseOpenSky(ServerPlayer player, boolean finalPulse) {
		double base = tune("ten.q.base_damage", 150.0);
		double perPoint = tune("ten.q.per_stat", 1.5);
		double raw = base + perPoint * (KitTools.stat(player, "str") + KitTools.stat(player, "int"));
		if (finalPulse) {
			raw *= tune("ten.q.final_multiplier", 3.0);
		}
		float amount = KitTools.damage(player, Math.max(0.0, raw), false);
		double radius = Math.max(0.0, tune("ten.q.radius", 6.0));
		List<LivingEntity> targets = KitTools.enemies(player, player.position(), radius);
		for (LivingEntity target : targets) {
			KitTools.hit(player, target, amount, DamageKind.RANGED);
		}
		if (player.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 1.0, player.getZ(),
					16, radius * 0.3, 0.3, radius * 0.3, 0.02);
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
					SoundSource.PLAYERS, 0.8f, finalPulse ? 0.8f : 1.2f);
		}
	}

	private static boolean castUltimate(ServerPlayer player, State state) {
		long now = KitTools.now(player);
		if (state.ultimateUntil > now) {
			return false;
		}
		int rank = Math.max(1, Math.min(3, KitTools.rank(player)));
		int baseTicks = Math.max(1, (int) Math.round(tune("ten.g.base_seconds", 20.0) * 20.0));
		long duration = baseTicks;
		if (rank >= 2) {
			double bonusSeconds = tune("ten.g.rank2_base_seconds", 5.0)
					+ tune("ten.g.rank2_per_stat_seconds", 0.04)
							* (KitTools.stat(player, "str") + KitTools.stat(player, "int"));
			duration += Math.max(0L, Math.round(Math.max(0.0, bonusSeconds) * 20.0));
		}
		state.ultimateUntil = now + duration;
		state.introUntil = now + Math.min(duration, introTicks());
		state.ultimateRank = rank;
		applyUltimateModifiers(player);
		dev.g2xmc.combat.CombatResources.restoreStamina(player, dev.g2xmc.combat.CombatResources.staminaMax(player));
		if (rank >= 3) {
			int stones = Math.max(0, tuneInt("ten.g.stone_count", 4));
			float stoneDamage = KitTools.damage(player, Math.max(0.0, tune("ten.g.stone_damage", 1000.0)), true);
			double radius = Math.max(0.0, tune("ten.g.stone_radius", 3.0));
			long extension = Math.max(0, tuneInt("ten.g.stone_hit_extension_ticks", 40));
			for (int i = 0; i < stones; i++) {
				boolean hitAny = false;
				for (LivingEntity target : KitTools.enemies(player, player.position(), radius)) {
					if (KitTools.hit(player, target, stoneDamage, DamageKind.MELEE)) {
						hitAny = true;
					}
				}
				if (hitAny) {
					state.ultimateUntil += extension;
				}
			}
		}
		return true;
	}

	private static void applyUltimateModifiers(ServerPlayer player) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(G2xmc.id("ten/g/movement_speed"),
					tune("ten.g.movement_speed_bonus", 0.4), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		AttributeInstance damage = player.getAttribute(Attributes.ATTACK_DAMAGE);
		if (damage != null) {
			damage.addOrUpdateTransientModifier(new AttributeModifier(G2xmc.id("ten/g/melee_damage"),
					tune("ten.g.melee_damage_bonus", 1.0), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void removeUltimateModifiers(ServerPlayer player) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.removeModifier(G2xmc.id("ten/g/movement_speed"));
		}
		AttributeInstance damage = player.getAttribute(Attributes.ATTACK_DAMAGE);
		if (damage != null) {
			damage.removeModifier(G2xmc.id("ten/g/melee_damage"));
		}
	}

	private static void endUltimate(ServerPlayer player, State state) {
		state.ultimateUntil = 0L;
		state.introUntil = 0L;
		state.ultimateRank = 0;
		removeUltimateModifiers(player);
	}

	private static void finishLethal(ServerPlayer player, State state) {
		state.lethalActive = false;
		state.qSegmentsRemaining = 0;
		state.finishUntil = 0;
		state.qNextTick = 0L;
		if (!player.isAlive()) {
			return;
		}
		double radius = Math.max(0.0, tune("ten.lethal.enemy_radius", 6.0));
		if (!KitTools.enemies(player, player.position(), radius).isEmpty()) {
			Downed.enter(player);
			return;
		}
		double fraction = Math.max(0.0, tune("ten.lethal.survive_health_fraction", 0.01));
		float health = (float) Math.min(player.getMaxHealth(), Math.max(0.01, player.getMaxHealth() * fraction));
		player.setHealth(health);
	}

	private static void autoRefill(ServerPlayer player, State state) {
		if (!CombatState.isActive(player.getUUID())) {
			state.refillProgress = 0;
			return;
		}
		PlayerProfile profile = Profiles.get(player);
		GunState current = profile.loadout.get(WeaponLoadout.SIDEARM);
		if (current.isEmpty() || !REVOLVER_ID.equals(current.model())) {
			state.refillProgress = 0;
			return;
		}
		WeaponDefinition def = current.definition();
		if (def == null) {
			state.refillProgress = 0;
			return;
		}
		GunState gun = current;
		AttachmentEffects effects = AttachmentEffects.resolve(def.id(), WeaponAttachments.of(gun));
		int capacity = effects.magazineCapacity(player, def.mc().magazine());
		int rounds = gun.magazine();
		if (rounds >= capacity) {
			state.refillProgress = 0;
			return;
		}
		int interval = alone(player) ? tuneInt("ten.refill.alone_ticks", 10) : tuneInt("ten.refill.ticks", 20);
		state.refillProgress++;
		if (state.refillProgress < Math.max(1, interval)) {
			return;
		}
		state.refillProgress = 0;
		gun.setMagazine(Math.min(capacity, rounds + 1));
		if (dev.g2xmc.combat.WeaponSwap.activeSlot(player) == WeaponLoadout.SIDEARM) {
			dev.g2xmc.combat.WeaponSounds.reload(player, gun.model());
		}
		CombatSyncPayload.send(player);
	}

	private static boolean isTen(ServerPlayer player) {
		return player != null && KitTools.is(player, CHARACTER_ID);
	}

	private static State state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), key -> new State());
	}

	private static double tune(String key, double fallback) {
		double value = KitTools.tune(key, fallback);
		return Double.isFinite(value) ? value : fallback;
	}

	private static int tuneInt(String key, int fallback) {
		double value = KitTools.tune(key, fallback);
		if (!Double.isFinite(value)) {
			return fallback;
		}
		return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, Math.round(value)));
	}
}
