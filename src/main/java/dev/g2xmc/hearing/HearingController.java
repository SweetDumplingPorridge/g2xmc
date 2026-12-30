package dev.g2xmc.hearing;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.entity.FieldCompanion;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.equipment.GearAwareness;
import dev.g2xmc.noise.HearingMemory;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side owner of the per-mob alert states and the tick controller
 * (S6-2, {@code DECISIONS D101}).
 *
 * <p>State lives in a {@link WeakHashMap} keyed by the mob, so a removed body
 * can be collected and {@link #clear()} / {@code ServerState.reset} end the
 * lifetime at server stop. All methods run on the logical server thread only.
 *
 * <p><b>Who is stepped each tick.</b> The controller never scans every entity in
 * the world: it advances (1) mobs that already have a tracked state and (2) mobs
 * inside a box around a living player sized to the configured weak-vision range
 * (the only way a CALM mob can start a vision confirmation). A state far from
 * every player still advances through its own tracked entry. The scan does not
 * copy the table or allocate a per-tick bookkeeping set, and a mob that only
 * enters {@code CALM} (with nothing left to remember) is dropped from the table.
 *
 * <p><b>Sound never grants a target.</b> {@link #onHeard} updates the state
 * machine with the resolved sound position; only weak-vision confirmation (or
 * an existing COMBAT target) is allowed to call {@code Mob#setTarget}. Weak
 * vision accepts any attackable {@link LivingEntity} (players, villagers,
 * iron golems, turtles, endermites), excluding other necromorphs, creative /
 * spectator / downed players. The hearing box is evaluated in {@code NoiseBus};
 * this class only receives the bodies that were in it.
 */
public final class HearingController {
	/** Per-body state; weak keys so unloaded/removed bodies do not pin entries. */
	private static final Map<Mob, HearingState> STATES = new WeakHashMap<>();

	/**
	 * Logical arbitration tick (S6-2 D101 rev2). It advances once per controller
	 * tick instead of reading {@code MinecraftServer#getTickCount()}, because a
	 * GameTest level freezes the server tick counter while the controller's tick
	 * loop still advances: sound acceptance and vision observation must share the
	 * same explicit tick number in tests as well as in production. Production
	 * ticks run once per server tick (END_SERVER_TICK), so the cadence and the
	 * repeat-window arithmetic are unchanged.
	 */
	private static long tickClock;

	private static HearingStateMachine machine = new HearingStateMachine(
			ServerConfig.DEFAULTS.hearing());

	private HearingController() {
	}

	/**
	 * Registers the logical-server damage hook that gives retaliation priority
	 * over search/return (S6-3, {@code DECISIONS D102}).
	 *
	 * <p>26.2 Fabric API {@code ServerLivingEntityEvents.AFTER_DAMAGE} is fired
	 * from {@code LivingEntity#hurtServer} after damage is applied (or blocked),
	 * and is server-side only; no Mixin is needed. Its {@code damageTaken} is the
	 * damage actually taken before armour, so a fully blocked or zero-damage hit
	 * has {@code damageTaken <= 0} and is ignored. The event is not fired when
	 * the hit kills the entity (the body is dead and cannot retaliate anyway).
	 */
	public static void init() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register(HearingController::afterDamage);
	}

	/**
	 * Damage entry point (S6-3, D102). A living necromorph hit by a valid living
	 * attacker escalates to {@code COMBAT} toward the attacker, ahead of
	 * {@code SUSPICIOUS}/{@code SEARCHING}/{@code RETURN}. Anything without a
	 * living attacker (fall, fire, ownerless explosion) or with an invalid one
	 * (downed/creative/spectator player, another necromorph, another dimension,
	 * dead entity) leaves the state untouched.
	 *
	 * <p>Package-private so a GameTest can drive the zero-damage guard directly;
	 * real hits go through {@link ServerLivingEntityEvents#AFTER_DAMAGE}.
	 */
	static void afterDamage(LivingEntity entity, DamageSource source, float baseDamageTaken,
			float damageTaken, boolean blocked) {
		if (damageTaken <= 0.0f) {
			return;
		}
		if (!(entity instanceof Mob mob) || !(entity instanceof NecromorphMob)) {
			return;
		}
		if (!(mob.level() instanceof ServerLevel) || !mob.isAlive() || mob.isRemoved()) {
			return;
		}
		if (!(source.getEntity() instanceof LivingEntity attacker)) {
			return;
		}
		if (!validTarget(mob, attacker)) {
			return;
		}
		retaliate(mob, attacker);
	}

	/**
	 * Makes {@code mob} retaliate against {@code attacker} (S6-3, D102).
	 *
	 * <p>The state is moved to {@code COMBAT} first so the body's
	 * {@code setTarget} entry ({@code Necromorphs.blocksTargetAcquisition})
	 * allows the attacker; {@code SUSPICIOUS}/{@code SEARCHING}/{@code RETURN}
	 * still refuse non-hit external targets. A second attacker in {
	 * {@code COMBAT} replaces the target, updates the last confirmed position and
	 * resets the loss timer.
	 */
	public static void retaliate(Mob mob, LivingEntity attacker) {
		Objects.requireNonNull(mob, "mob");
		Objects.requireNonNull(attacker, "attacker");
		if (attacker instanceof FieldCompanion unit && !engaged(mob, unit.leader())) return;
		HearingState state = STATES.computeIfAbsent(mob, ignored -> new HearingState());
		machine.onAttacked(state, attacker.getUUID(), attacker.position(), mob.position());
		mob.setTarget(attacker);
		if (attacker instanceof ServerPlayer p) FieldCompanion.alert(p, mob);
	}

	/** The hearing machine only admits a companion after detecting its owner.
	 * The raw target avoids re-entering Mob.canAttack during target selection. */
	public static boolean engaged(Mob mob, ServerPlayer owner) {
		if (owner == null || owner.level() != mob.level() || owner.isInvisible()
				|| dev.g2xmc.skill.NueKit.hidden(owner) || dev.g2xmc.combat.Downed.isDowned(owner)) return false;
		var state = STATES.get(mob);
		if (state == null || state.state() != AlertState.COMBAT || state.targetId() == null) return false;
		var current = mob.getTargetUnchecked();
		if (current != owner && !(current instanceof FieldCompanion unit && unit.leader() == owner)) return false;
		if (owner.getUUID().equals(state.targetId())) return true;
		var ally = FieldCompanion.active(owner);
		return ally != null && !ally.downed() && ally.getUUID().equals(state.targetId());
	}

	/**
	 * The logical arbitration tick currently in force. A sound accepted through
	 * {@link #onHeard} and a vision observation made by the following controller
	 * tick share this value until {@link #tick} finishes and advances the clock.
	 */
	public static long currentTick() {
		return tickClock;
	}

	/** The state machine currently in force (config-dependent). */
	public static HearingStateMachine machine() {
		return machine;
	}

	/** Installs a machine built from {@code hearing}; called when config changes. */
	public static void reconfigure(ServerConfig.Hearing hearing) {
		machine = new HearingStateMachine(Objects.requireNonNull(hearing, "hearing config"));
	}

	/** The state tracked for {@code mob}, or {@code null} when it has none. */
	public static HearingState state(Mob mob) {
		return mob == null ? null : STATES.get(mob);
	}

	/**
	 * Feeds one heard sound to {@code mob}'s state machine. Called by
	 * {@code NoiseBus.emit} for every body inside the hearing box.
	 *
	 * <p>Any existing target — including a vanilla retaliation target set while
	 * the state is {@code CALM} — counts as an existing chase. When the state
	 * machine explicitly reports {@link HearingStateMachine.HeardResult#UPGRADED},
	 * the sound takes priority: the target (and any running vanilla target goal
	 * that would re-assert it) is cleared and the body investigates the sound
	 * source. A quiet clue that did not upgrade leaves the target untouched but
	 * is still stored with its sequence for the repeat window.
	 *
	 * @return the state machine's explicit outcome for this sound
	 */
	public static HearingStateMachine.HeardResult onHeard(Mob mob, HearingMemory memory, long now) {
		Objects.requireNonNull(mob, "mob");
		Objects.requireNonNull(memory, "hearing memory");
		HearingState existing = STATES.get(mob);
		HearingState state = existing != null ? existing : new HearingState();
		boolean hasTarget = mob.getTargetUnchecked() != null;
		HearingStateMachine.HeardResult result = machine.onHeard(state, memory, mob.position(), now,
				hasTarget);
		if (existing == null && !isDroppableCalm(state)) {
			// A quiet clue during an existing chase keeps CALM (no fake search) but
			// must stay tracked so the next distinct sequence can upgrade the window.
			STATES.put(mob, state);
		}
		if (result.upgraded()) {
			// The sound took priority over any existing chase (COMBAT target or a
			// vanilla retaliation target): drop it so the investigation goal can run.
			Necromorphs.clearTargetForHearing(mob);
		}
		return result;
	}

	/**
	 * Advances every tracked body and discovers bodies near players for weak
	 * vision. Registered on {@code ServerTickEvents.END_SERVER_TICK}; tests may
	 * call it directly for deterministic multi-tick assertions.
	 */
	public static void tick(MinecraftServer server) {
		if (server == null) {
			return;
		}
		long now = tickClock;
		// Advance tracked states first. Iterate the weak table directly (no per-tick
		// copy of the key set) and remove dead bodies through the iterator.
		Iterator<Map.Entry<Mob, HearingState>> tracked = STATES.entrySet().iterator();
		while (tracked.hasNext()) {
			Map.Entry<Mob, HearingState> entry = tracked.next();
			Mob mob = entry.getKey();
			HearingState state = entry.getValue();
			if (mob.isRemoved() || !mob.isAlive()) {
				tracked.remove();
				continue;
			}
			if (mob.level().isClientSide()) {
				continue;
			}
			step(mob, state, now);
		}

		double range = machine.config().visionRange();
		if (range > 0.0) {
			double inflate = range + 2.0;
			for (ServerLevel level : server.getAllLevels()) {
				for (ServerPlayer player : level.players()) {
					if (!player.isAlive()) {
						continue;
					}
					AABB area = player.getBoundingBox().inflate(inflate);
					for (Mob mob : level.getEntitiesOfClass(Mob.class, area,
							candidate -> candidate.isAlive() && !candidate.isRemoved()
									&& candidate instanceof NecromorphMob)) {
						// Tracked bodies were already stepped above; skip them without a
						// per-tick "stepped" set.
						if (STATES.containsKey(mob)) {
							continue;
						}
						discover(mob, level, now);
					}
				}
			}
		}

		// Drop CALM states that no longer carry anything: a pristine entry created by
		// the scan, or a body that has returned to CALM. The same-sequence guard stays
		// in HearingStateMachine for the alert episode it belongs to, and the table is
		// weak-keyed so unloaded bodies are reclaimed as well.
		Iterator<Map.Entry<Mob, HearingState>> cleanup = STATES.entrySet().iterator();
		while (cleanup.hasNext()) {
			Map.Entry<Mob, HearingState> entry = cleanup.next();
			Mob mob = entry.getKey();
			if (mob.isRemoved() || !mob.isAlive() || isDroppableCalm(entry.getValue())) {
				cleanup.remove();
			}
		}
		// The next controller tick is a new arbitration tick; sounds that arrive
		// before it will share this advanced value with that tick's vision step.
		tickClock++;
	}

	/**
	 * First sighting of a mob that had no tracked state: runs one weak-vision
	 * observation and stores a state only when there is something to remember
	 * (progress started or COMBAT confirmed). A body with nothing visible allocates
	 * nothing and stays untracked.
	 */
	private static void discover(Mob mob, ServerLevel level, long now) {
		LivingEntity candidate = weakVisibleTarget(mob, level, machine.config());
		if (candidate == null) {
			return;
		}
		HearingState state = new HearingState();
		HearingStateMachine.VisionResult vision = machine.observeVision(state,
				candidate.getUUID(), candidate.position(), true, mob.position(), now);
		STATES.put(mob, state);
		if (vision == HearingStateMachine.VisionResult.CONFIRMED) {
			mob.setTarget(candidate);
			if (candidate instanceof ServerPlayer p) FieldCompanion.alert(p, mob);
		}
	}

	private static boolean isDroppableCalm(HearingState state) {
		return state.state() == AlertState.CALM
				&& state.visionProgress() == 0
				&& state.recentClueCount() == 0
				&& state.targetId() == null
				&& state.targetLostTicks() == 0
				&& state.phase() == HearingState.Phase.NONE;
	}

	private static void step(Mob mob, HearingState state, long now) {
		if (!(mob.level() instanceof ServerLevel level)) {
			return;
		}
		ServerConfig.Hearing config = machine.config();

		if (state.state() == AlertState.COMBAT) {
			LivingEntity target = state.targetId() == null ? null
					: livingEntity(level, state.targetId());
			boolean valid = validTarget(mob, target);
			boolean visible = valid && mob.hasLineOfSight(target);
			HearingStateMachine.CombatResult result = machine.observeCombatTarget(state, valid,
					visible, valid ? target.position() : null);
			if (result == HearingStateMachine.CombatResult.LOST) {
				mob.setTarget(null);
			} else if (valid) {
				if (visible && now % 10 == 0) {
					if (target instanceof ServerPlayer p) FieldCompanion.alert(p, mob);
					else if (target instanceof FieldCompanion unit && unit.leader() != null) FieldCompanion.alert(unit.leader(), mob);
				}
				if (mob.getTargetUnchecked() != target) {
					mob.setTarget(target);
				}
			} else if (mob.getTargetUnchecked() != null) {
				// A dead/downed/removed target is never kept; the grace timer still counts
				// toward the move to the last confirmed position.
				mob.setTarget(null);
			}
			return;
		}

		Vec3 currentPos = mob.position();
		LivingEntity candidate = weakVisibleTarget(mob, level, config);
		HearingStateMachine.VisionResult vision = machine.observeVision(state,
				candidate == null ? null : candidate.getUUID(),
				candidate == null ? null : candidate.position(), candidate != null, currentPos,
				now);
		if (vision == HearingStateMachine.VisionResult.CONFIRMED && candidate != null) {
			mob.setTarget(candidate);
			if (candidate instanceof ServerPlayer p) FieldCompanion.alert(p, mob);
			return;
		}
		machine.tickInvestigation(state, currentPos);
	}

	/** Resolves a COMBAT target id inside this level; a player or any other living entity. */
	private static LivingEntity livingEntity(ServerLevel level, UUID id) {
		Entity entity = level.getEntity(id);
		return entity instanceof LivingEntity living ? living : null;
	}

	/**
	 * The nearest attackable living entity passing weak vision: distance,
	 * horizontal FOV total angle, line of sight, alive, in the same dimension and
	 * attackable. Players are additionally excluded when creative or spectator
	 * (and downed through {@link dev.g2xmc.entity.Necromorphs#canAttack}); other
	 * necromorphs are never candidates. Villagers, iron golems, turtles and
	 * endermites are ordinary candidates, so removing vanilla auto-target goals
	 * does not make them permanently invisible.
	 */
	private static LivingEntity weakVisibleTarget(Mob mob, ServerLevel level,
			ServerConfig.Hearing config) {
		double range = config.visionRange();
		if (!(range > 0.0)) {
			return null;
		}
		double fov = config.visionFovDegrees();
		AABB area = mob.getBoundingBox().inflate(range);
		List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, area,
				candidate -> candidate != mob && !(candidate instanceof NecromorphMob)
						&& validTarget(mob, candidate));
		LivingEntity best = null;
		double bestSq = Double.MAX_VALUE;
		for (LivingEntity candidate : candidates) {
			double distanceSq = candidate.distanceToSqr(mob);
			double effectiveRange = range * GearAwareness.visionFactor(candidate);
			if (distanceSq > effectiveRange * effectiveRange) {
				continue;
			}
			if (!inFieldOfView(mob.getYRot(), mob.position(), candidate.position(), fov)) {
				continue;
			}
			if (!mob.hasLineOfSight(candidate)) {
				continue;
			}
			if (distanceSq < bestSq || (distanceSq == bestSq && best != null
					&& candidate.getUUID().compareTo(best.getUUID()) < 0)) {
				bestSq = distanceSq;
				best = candidate;
			}
		}
		return best;
	}

	/** Dropping the vanilla target alone is undone on the next combat tick. */
	public static void disengage(Mob mob) {
		STATES.remove(mob);
		dev.g2xmc.entity.Necromorphs.clearTargetForHearing(mob);
	}

	private static boolean validTarget(Mob mob, LivingEntity target) {
		if (target == null || target == mob || !target.isAlive() || target.isRemoved()
				|| target.isSpectator()) {
			return false;
		}
		if (target instanceof Player player && (player.isCreative() || player.isSpectator())) {
			return false;
		}
		if (target instanceof NecromorphMob) {
			return false;
		}
		return target.level() == mob.level() && mob.canAttack(target);
	}

	/**
	 * Horizontal field-of-view test. {@code fovDegrees} is the total angle (70
	 * means 35 degrees to either side of the mob's yaw); 360 sees every direction.
	 * Pure so unit tests can pin the geometry without a world.
	 */
	public static boolean inFieldOfView(double mobYRot, Vec3 mobPos, Vec3 targetPos, double fovDegrees) {
		if (fovDegrees >= 360.0) {
			return true;
		}
		double dx = targetPos.x - mobPos.x;
		double dz = targetPos.z - mobPos.z;
		if (dx * dx + dz * dz < 1.0E-9) {
			return true;
		}
		double targetYaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
		double delta = Mth.wrapDegrees(targetYaw - mobYRot);
		return Math.abs(delta) <= fovDegrees / 2.0;
	}

	/**
	 * Drops every tracked state.
	 *
	 * @return how many entries were dropped (a WeakHashMap's size is what is
	 *         currently tracked; the shutdown log only reports it honestly)
	 */
	public static int clear() {
		int dropped = STATES.size();
		STATES.clear();
		tickClock = 0L;
		return dropped;
	}
}
