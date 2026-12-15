package dev.g2xmc.hearing;

import java.lang.reflect.Field;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.InvestigateNoiseGoal;
import dev.g2xmc.entity.NecromorphEnderman;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.noise.HearingMemory;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.world.NecromorphSpawner;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * S6-2 (D101) in a real world: sounds make necromorphs investigate the sound
 * position without granting a target; weak vision confirms after 8 unobstructed
 * ticks; combat loses a target after 20 missing ticks and searches the last
 * confirmed position; non-default server config changes these transitions.
 *
 * <p>GameTest freezes {@code gameTime}, so the controller is ticked manually for
 * deterministic phase assertions and the state machine's own tick counters are
 * used for the search/dwell/return budget. What these tests cannot prove:
 * pathfinding actually reaching the point, real client/rendering, dedicated
 * server/multiplayer feel, or any visual behaviour.
 */
public final class HearingStateGameTest {
	private static final double PARKED_Y = 250.0;

	private static void resetAll() {
		NoiseBus.clear();
		HearingController.clear();
		ServerConfig.reset();
	}

	private static Mob spawnMob(GameTestHelper helper) {
		return spawnBody(helper, G2Entities.NECROMORPH, Variant.MELEE, new BlockPos(3, 2, 3));
	}

	private static Mob spawnEnderman(GameTestHelper helper) {
		return spawnBody(helper, G2Entities.NECROMORPH_ENDERMAN, Variant.STALKER,
				new BlockPos(3, 2, 3));
	}

	private static Mob spawnBody(GameTestHelper helper, EntityType<? extends Mob> type,
			Variant variant, BlockPos pos) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(Difficulty.NORMAL, true);
		Mob mob = NecromorphSpawner.spawnBody(level, helper.absolutePos(pos),
				type, variant, false, false);
		if (mob == null || !mob.isAlive()) {
			throw new AssertionError("the shipped spawn path must produce a living necromorph");
		}
		return mob;
	}

	private static void face(Mob mob, Vec3 target) {
		double dx = target.x - mob.getX();
		double dz = target.z - mob.getZ();
		float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		mob.setYRot(yaw);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
	}

	private static void dropPlayers(ServerPlayer... players) {
		for (ServerPlayer player : players) {
			player.disconnect();
			player.level().getServer().getPlayerList().remove(player);
		}
	}

	private static void parkForeignPlayers(ServerLevel level, ServerPlayer... keep) {
		for (ServerPlayer other : level.players()) {
			boolean mine = false;
			for (ServerPlayer kept : keep) {
				mine |= other == kept;
			}
			if (!mine) {
				other.setPos(other.getX(), PARKED_Y, other.getZ());
			}
		}
	}

	private static ServerPlayer survivalPlayer(GameTestHelper helper) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), "hearing-state-player"), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
				cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	private static HearingState state(GameTestHelper helper, Mob mob) {
		HearingState state = HearingController.state(mob);
		helper.assertTrue(state != null, "the body must have a tracked alert state");
		return state;
	}

	// ---- sound never grants a target -------------------------------------

	/**
	 * A quiet sound starts SUSPICIOUS at the sound position, a loud sound starts
	 * SEARCHING at the new source, and neither grants a player target even though
	 * an attackable player is inside the noise radius but outside the 6-block
	 * weak-vision range.
	 */
	@GameTest(maxTicks = 60)
	public void soundInvestigatesWithoutGrantingATarget(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer player = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, player);
			Vec3 mobPos = mob.position();
			player.setPos(mobPos.x + 8.0, mobPos.y, mobPos.z);
			helper.assertTrue(player.distanceToSqr(mob) > 36.0,
					"precondition: the player must be outside the 6-block weak vision range");
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"precondition: the body starts with no target");

			Vec3 quietNoise = mobPos.add(2.0, 0.0, 0.0);
			NoiseBus.emit(level, quietNoise, NoiseKind.FIRE, 0.4);
			HearingState quietState = state(helper, mob);
			helper.assertTrue(quietState.state() == AlertState.SUSPICIOUS,
					"loudness 0.4 must start SUSPICIOUS, was " + quietState.state());
			helper.assertTrue(quietNoise.equals(quietState.investigatePoint()),
					"the investigation point must be the quiet sound position");
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"a quiet sound must not grant a target, targeted " + mob.getTargetUnchecked());

			Vec3 loudNoise = mobPos.add(-4.0, 0.0, 0.0);
			NoiseBus.emit(level, loudNoise, NoiseKind.FIRE, 1.0);
			HearingState loudState = state(helper, mob);
			helper.assertTrue(loudState.state() == AlertState.SEARCHING,
					"loudness 1.0 must go to SEARCHING, was " + loudState.state());
			helper.assertTrue(loudNoise.equals(loudState.investigatePoint()),
					"the search must investigate the latest sound position");
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"a loud sound must not grant a target either, targeted "
							+ mob.getTargetUnchecked());

			for (int i = 0; i < 3; i++) {
				HearingController.tick(level.getServer());
			}
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"the out-of-vision player must still not become a target, targeted "
							+ mob.getTargetUnchecked());
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(player);
			resetAll();
		}
	}

	/**
	 * The hearing box decides, not the distance: the same 13-block vertical
	 * offset that S6-1 used is inside the 20-block distance but outside the
	 * {@code 2r x r x 2r} box vertical half-height (10). The body must not hear or
	 * react and must keep no target.
	 */
	@GameTest(maxTicks = 60)
	public void aBodyOutsideTheBoxDoesNotReact(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		try {
			parkForeignPlayers(level);
			Vec3 body = mob.position();
			Vec3 blast = body.add(0.0, 13.0, 0.0);
			helper.assertTrue(body.distanceTo(blast) < 20.0,
					"precondition: the distance must be inside the 20-block radius so only the box excludes it");
			AABB box = AABB.ofSize(blast, 20.0 * 2, 20.0, 20.0 * 2);
			helper.assertTrue(!mob.getBoundingBox().intersects(box),
					"precondition: the body's bounding box must be outside the hearing box " + box
							+ ", was " + mob.getBoundingBox());

			NoiseBus.emit(level, blast, NoiseKind.EXPLOSION, NoiseEvent.EXPLOSION_BASE_LOUDNESS);
			helper.assertTrue(NoiseBus.lastRadius() == 20.0,
					"precondition: the fixture noise must resolve to the 20-block radius");
			helper.assertTrue(NoiseControllerState.isUntouched(mob),
					"a body outside the 2r x r x 2r box must not react, state was "
							+ HearingController.state(mob));
			helper.assertTrue(NoiseBus.lastHeard(mob).isEmpty(),
					"a body outside the box must not remember the noise");
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"a body outside the box must keep a null target");
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			resetAll();
		}
	}

	/** Small named helper to keep the outside-box assertion readable. */
	private static final class NoiseControllerState {
		static boolean isUntouched(Mob mob) {
			HearingState state = HearingController.state(mob);
			return state == null || state.state() == AlertState.CALM;
		}
	}

	/**
	 * Replaying the same hearing memory/sequence must not count twice; two
	 * distinct low-level sequences within the same 60-tick window must upgrade the
	 * body to SEARCHING and move the investigation point to the newest source.
	 */
	@GameTest(maxTicks = 60)
	public void sameSequenceIsConsumedOnceAndTwoDistinctSequencesUpgrade(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		try {
			parkForeignPlayers(level);
			Vec3 first = mob.position();
			NoiseBus.emit(level, first, NoiseKind.FIRE, 0.4);
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.SUSPICIOUS,
					"precondition: one quiet clue starts SUSPICIOUS");
			HearingMemory heard = NoiseBus.lastHeard(mob).orElseThrow();
			boolean replayed = HearingController.onHeard(mob, heard,
					HearingController.currentTick()).accepted();
			helper.assertTrue(!replayed,
					"the same sequence replayed must be refused by the state machine");
			helper.assertTrue(state.state() == AlertState.SUSPICIOUS,
					"a replayed sequence must not upgrade the state, was " + state.state());
			helper.assertTrue(state.recentClueCount() == 1,
					"a replayed sequence must not count a second clue, counted "
							+ state.recentClueCount());

			Vec3 second = mob.position().add(1.0, 0.0, 0.0);
			NoiseBus.emit(level, second, NoiseKind.FIRE, 0.4);
			helper.assertTrue(state.state() == AlertState.SEARCHING,
					"two distinct quiet sequences in the window must upgrade to SEARCHING, was "
							+ state.state());
			helper.assertTrue(second.equals(state.investigatePoint()),
					"the upgrade must investigate the newest sound position, was "
							+ state.investigatePoint());
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"the upgrade must not grant a target");
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			resetAll();
		}
	}

	// ---- non-default config ------------------------------------------------

	/**
	 * A non-default server config really changes the transitions: the searching
	 * threshold is raised to 1.5 (so loudness 1.0 stays SUSPICIOUS), the low
	 * threshold is raised to 0.5, and the shortened walk/return timeouts fire at
	 * 5 ticks instead of 160.
	 */
	@GameTest(maxTicks = 80)
	public void nonDefaultConfigChangesThresholdsAndTimeouts(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		try {
			parkForeignPlayers(level);
			NoiseBus.clear();
			ServerConfig.apply(ServerConfig.parse("""
					{
					  "hearing": {
					    "loudness": {"suspicious": 0.5, "searching": 1.5},
					    "repeat": {"count": 10, "windowTicks": 60},
					    "search": {"walkTicks": 5, "dwellTicks": 2},
					    "return": {"ticks": 5}
					  }
					}
					"""));
			Vec3 body = mob.position();
			NoiseBus.emit(level, body.add(1.0, 0.0, 0.0), NoiseKind.FIRE, 0.4);
			helper.assertTrue(HearingController.state(mob) == null,
					"0.4 is below the configured 0.5 suspicious threshold, no state expected");
			NoiseBus.emit(level, body.add(1.0, 0.0, 0.0), NoiseKind.FIRE, 1.0);
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.SUSPICIOUS,
					"under the configured searching=1.5, loudness 1.0 must stay SUSPICIOUS, was "
							+ state.state());

			Vec3 farPoint = body.add(10.0, 0.0, 0.0);
			NoiseBus.emit(level, farPoint, NoiseKind.FIRE, 1.0);
			helper.assertTrue(state.state() == AlertState.SUSPICIOUS,
					"precondition: still SUSPICIOUS at the far point");
			for (int i = 0; i < 4; i++) {
				HearingController.tick(level.getServer());
				helper.assertTrue(state.state() == AlertState.SUSPICIOUS,
						"the shortened walk must not time out before tick 5, failed at "
								+ (i + 1));
			}
			HearingController.tick(level.getServer());
			helper.assertTrue(state.state() == AlertState.RETURN,
					"the configured walkTicks=5 must time out to RETURN on tick 5, was "
							+ state.state());

			Vec3 away = body.add(-10.0, 0.0, -10.0);
			mob.setPos(away.x, away.y, away.z);
			for (int i = 0; i < 4; i++) {
				HearingController.tick(level.getServer());
				helper.assertTrue(state.state() == AlertState.RETURN,
						"the configured return.ticks=5 must not finish before tick 5, failed at "
								+ (i + 1));
			}
			HearingController.tick(level.getServer());
			helper.assertTrue(state.state() == AlertState.CALM,
					"the configured return timeout must calm on tick 5, was " + state.state());
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			resetAll();
		}
	}

	// ---- search / dwell / return / timeout ---------------------------------

	/** Arrival dwells for the configured 100 ticks, then returns and calms at the anchor. */
	@GameTest(maxTicks = 140)
	public void searchArrivalDwellsThenReturnsAndCalms(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		try {
			parkForeignPlayers(level);
			NoiseBus.emit(level, mob.position(), NoiseKind.FIRE, 0.4);
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.SUSPICIOUS,
					"precondition: a quiet sound starts SUSPICIOUS");

			HearingController.tick(level.getServer());
			helper.assertTrue(state.phase() == HearingState.Phase.DWELL,
					"standing on the investigation point must enter DWELL, was " + state.phase());
			for (int i = 0; i < 99; i++) {
				HearingController.tick(level.getServer());
			}
			helper.assertTrue(state.state() == AlertState.SUSPICIOUS
							&& state.phase() == HearingState.Phase.DWELL,
					"the body must stay dwelling before the 100 dwell ticks elapse, was "
							+ state.state() + "/" + state.phase());
			HearingController.tick(level.getServer());
			helper.assertTrue(state.state() == AlertState.RETURN,
					"after 100 dwell ticks with no clue the state must return, was "
							+ state.state());
			HearingController.tick(level.getServer());
			helper.assertTrue(state.state() == AlertState.CALM,
					"arriving at the anchor on the return tick must calm, was " + state.state());
			helper.assertTrue(state.investigatePoint() == null && state.anchor() == null,
					"CALM must clear the investigation point and anchor");
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"the search must never set a target");
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			resetAll();
		}
	}

	/**
	 * An investigation point in the air is unreachable: the walk times out at the
	 * default 160 ticks to RETURN, and a body stuck away from its anchor times the
	 * return out at 160 ticks back to CALM.
	 */
	@GameTest(maxTicks = 80)
	public void anUnreachableSearchTimesOutAndTheReturnTimesOut(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		try {
			parkForeignPlayers(level);
			Vec3 anchor = mob.position();
			Vec3 unreachable = anchor.add(0.0, 8.0, 0.0);
			NoiseBus.emit(level, unreachable, NoiseKind.EXPLOSION, NoiseEvent.EXPLOSION_BASE_LOUDNESS);
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.SEARCHING,
					"precondition: the explosion must start SEARCHING");
			for (int i = 0; i < 159; i++) {
				HearingController.tick(level.getServer());
			}
			helper.assertTrue(state.state() == AlertState.SEARCHING,
					"the walk must still be running at tick 159, was " + state.state());
			HearingController.tick(level.getServer());
			helper.assertTrue(state.state() == AlertState.RETURN,
					"the unreachable walk must time out at walkTicks=160, was " + state.state());

			Vec3 away = anchor.add(20.0, 0.0, 20.0);
			mob.setPos(away.x, away.y, away.z);
			for (int i = 0; i < 159; i++) {
				HearingController.tick(level.getServer());
			}
			helper.assertTrue(state.state() == AlertState.RETURN,
					"the return must still be running at tick 159, was " + state.state());
			HearingController.tick(level.getServer());
			helper.assertTrue(state.state() == AlertState.CALM,
					"the return timeout must calm at return.ticks=160, was " + state.state());
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			resetAll();
		}
	}

	// ---- weak vision and hearing priority ----------------------------------

	/**
	 * Weak vision needs 8 consecutive unobstructed ticks; a new valid sound resets
	 * that progress under the default HEARING_FIRST and puts the body on the
	 * sound, and only after another full 8 ticks does vision confirm and set the
	 * target. This is the GameTest half of the hearing-vs-vision conflict; the
	 * VISION_FIRST branch is pinned by the unit test.
	 */
	@GameTest(maxTicks = 80)
	public void hearingFirstResetsVisionProgressAndWinsTheConflict(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer player = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, player);
			Vec3 mobPos = mob.position();
			player.setPos(mobPos.x + 2.0, mobPos.y, mobPos.z);
			face(mob, player.position());
			helper.assertTrue(mob.hasLineOfSight(player),
					"precondition: the fixture player must be unobstructed");
			helper.assertTrue(HearingController.inFieldOfView(mob.getYRot(), mob.position(),
					player.position(), 70.0),
					"precondition: the fixture player must be inside the 70-degree FOV");

			for (int i = 0; i < 7; i++) {
				HearingController.tick(level.getServer());
			}
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.CALM,
					"7 visible ticks must not confirm, state was " + state.state());
			helper.assertTrue(state.visionProgress() == 7,
					"precondition: 7 consecutive visible ticks are on the counter, was "
							+ state.visionProgress());
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"weak vision must not set a target before confirmation");

			Vec3 noise = mobPos.add(-3.0, 0.0, 0.0);
			NoiseBus.emit(level, noise, NoiseKind.FIRE, 0.4);
			helper.assertTrue(state.state() == AlertState.SUSPICIOUS,
					"the new sound must take priority over the almost-confirmed sighting, was "
							+ state.state());
			helper.assertTrue(state.visionProgress() == 0,
					"HEARING_FIRST must reset vision confirmation progress, was "
							+ state.visionProgress());
			helper.assertTrue(noise.equals(state.investigatePoint()),
					"the investigation point must be the new sound position");
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"hearing priority must not grant a target");

			for (int i = 0; i < 7; i++) {
				HearingController.tick(level.getServer());
			}
			helper.assertTrue(state.state() != AlertState.COMBAT,
					"after 7 post-reset visible ticks the sighting must still not confirm, was "
							+ state.state());
			helper.assertTrue(state.visionProgress() == 7,
					"the restarted confirmation must be at 7, was " + state.visionProgress());
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"no target may be set before the 8th consecutive visible tick");

			HearingController.tick(level.getServer());
			helper.assertTrue(state.state() == AlertState.COMBAT,
					"the 8th consecutive visible tick must confirm COMBAT, was " + state.state());
			helper.assertTrue(mob.getTargetUnchecked() == player,
					"COMBAT must set the confirmed player as the target, was "
							+ mob.getTargetUnchecked());
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(player);
			resetAll();
		}
	}

	/** A downed player is never confirmed by weak vision, even in range and in FOV. */
	@GameTest(maxTicks = 60)
	public void aDownedPlayerIsNeverConfirmedByWeakVision(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer player = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, player);
			Vec3 mobPos = mob.position();
			player.setPos(mobPos.x + 2.0, mobPos.y, mobPos.z);
			face(mob, player.position());
			helper.assertTrue(mob.hasLineOfSight(player), "precondition: unobstructed");
			dev.g2xmc.combat.Downed.enter(player);
			helper.assertTrue(dev.g2xmc.combat.Downed.isDowned(player),
					"precondition: the player must be downed");
			helper.assertTrue(!mob.canAttack(player),
					"precondition: the shared predicate must refuse a downed player");
			for (int i = 0; i < 12; i++) {
				HearingController.tick(level.getServer());
			}
			HearingState state = HearingController.state(mob);
			helper.assertTrue(state == null || state.state() == AlertState.CALM,
					"a downed player must never confirm COMBAT, state was "
							+ (state == null ? "none" : state.state()));
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"a downed player must never be set as a target");
			NoiseBus.clear();
			helper.succeed();
		} finally {
			dev.g2xmc.combat.Downed.clear(player.getUUID());
			dev.g2xmc.combat.Downed.unrestrict(player);
			mob.discard();
			dropPlayers(player);
			resetAll();
		}
	}

	// ---- combat target loss and new sounds ---------------------------------

	/**
	 * Losing sight is tolerated for 20 ticks; the 20th missing tick drops the
	 * target and moves to SEARCHING at the last confirmed position, not at the
	 * player's unseen current position, and no further target is set.
	 */
	@GameTest(maxTicks = 80)
	public void combatLosesTargetAfterGraceAndSearchesLastConfirmedPosition(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer player = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, player);
			Vec3 mobPos = mob.position();
			player.setPos(mobPos.x + 2.0, mobPos.y, mobPos.z);
			face(mob, player.position());
			helper.assertTrue(mob.hasLineOfSight(player), "precondition: unobstructed");
			for (int i = 0; i < 8; i++) {
				HearingController.tick(level.getServer());
			}
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.COMBAT
							&& mob.getTargetUnchecked() == player,
					"precondition: weak vision must confirm COMBAT and set the target");
			Vec3 lastConfirmed = state.lastConfirmedTargetPos();
			helper.assertTrue(lastConfirmed != null,
					"precondition: the confirmed position must be remembered");

			// Break line of sight (beyond the 128-block LOS cap); the player is still
			// alive and attackable, so this exercises the loss grace rather than a dead
			// target.
			player.setPos(player.getX(), mob.getY() + 200.0, player.getZ());
			helper.assertTrue(!mob.hasLineOfSight(player),
					"precondition: the moved player must be out of line of sight");
			for (int i = 0; i < 19; i++) {
				HearingController.tick(level.getServer());
				helper.assertTrue(state.state() == AlertState.COMBAT,
						"combat must hold through the loss grace, dropped at tick " + (i + 1));
				helper.assertTrue(mob.getTargetUnchecked() == player,
						"the target must still be kept inside the grace at tick " + (i + 1));
			}
			helper.assertTrue(state.targetLostTicks() == 19,
					"precondition: 19 missing ticks counted, was " + state.targetLostTicks());

			HearingController.tick(level.getServer());
			helper.assertTrue(state.state() == AlertState.SEARCHING,
					"the 20th missing tick must move to SEARCHING, was " + state.state());
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"after the grace the target must be dropped, was "
							+ mob.getTargetUnchecked());
			helper.assertTrue(lastConfirmed.equals(state.investigatePoint()),
					"the search must go to the last confirmed position, was "
							+ state.investigatePoint());

			for (int i = 0; i < 5; i++) {
				HearingController.tick(level.getServer());
			}
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"an unseen player must not be tracked again while searching");
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(player);
			resetAll();
		}
	}

	/**
	 * Every necromorph body type registers the investigation goal, so the state
	 * machine can move all five body types, not just the base zombie.
	 */
	@GameTest(maxTicks = 40)
	public void everyBodyTypeRegistersTheInvestigationGoal(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		List<EntityType<? extends Mob>> types = List.of(
				G2Entities.NECROMORPH,
				G2Entities.NECROMORPH_SKELETON,
				G2Entities.NECROMORPH_SPIDER,
				G2Entities.NECROMORPH_CREEPER,
				G2Entities.NECROMORPH_ENDERMAN);
		for (int i = 0; i < types.size(); i++) {
			Mob mob = NecromorphSpawner.spawnBody(level,
					helper.absolutePos(new BlockPos(2, 2, 2 + i)), types.get(i), Variant.MELEE,
					false, false);
			try {
				helper.assertTrue(mob instanceof dev.g2xmc.entity.NecromorphMob,
						"precondition: body type " + i + " must be a NecromorphMob");
				boolean hasGoal = mob.getGoalSelector().getAvailableGoals().stream()
						.anyMatch(wrapped -> wrapped.getGoal() instanceof InvestigateNoiseGoal);
				helper.assertTrue(hasGoal,
						"body type " + i + " must register InvestigateNoiseGoal, goals were "
								+ mob.getGoalSelector().getAvailableGoals());
			} finally {
				if (mob != null) {
					mob.discard();
				}
			}
		}
		helper.succeed();
	}

	/**
	 * During a chase a single quiet clue does not interrupt; an alert-upgrading
	 * loud sound during the line-of-sight loss grace takes priority, drops the old
	 * target and investigates the new source.
	 */
	@GameTest(maxTicks = 80)
	public void combatQuietIsIgnoredAndLoudTakesPriority(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer player = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, player);
			Vec3 mobPos = mob.position();
			player.setPos(mobPos.x + 2.0, mobPos.y, mobPos.z);
			face(mob, player.position());
			helper.assertTrue(mob.hasLineOfSight(player), "precondition: unobstructed");
			for (int i = 0; i < 8; i++) {
				HearingController.tick(level.getServer());
			}
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.COMBAT
							&& mob.getTargetUnchecked() == player,
					"precondition: weak vision confirmed COMBAT");
			UUID targetId = state.targetId();

			NoiseBus.emit(level, mobPos.add(2.0, 0.0, 0.0), NoiseKind.FIRE, 0.3);
			helper.assertTrue(state.state() == AlertState.COMBAT,
					"a single quiet clue must not interrupt the chase, was " + state.state());
			helper.assertTrue(mob.getTargetUnchecked() == player,
					"the chase target must remain after a quiet clue");
			helper.assertTrue(targetId.equals(state.targetId()),
					"the tracked target id must not move on a quiet clue");

			// Enter the 20-tick loss grace, then a loud sound arrives inside it.
			player.setPos(player.getX(), mob.getY() + 200.0, player.getZ());
			helper.assertTrue(!mob.hasLineOfSight(player),
					"precondition: the player must be out of line of sight");
			for (int i = 0; i < 5; i++) {
				HearingController.tick(level.getServer());
				helper.assertTrue(state.state() == AlertState.COMBAT,
						"the loss grace must still be holding at tick " + (i + 1));
			}
			Vec3 loudNoise = mobPos.add(-5.0, 0.0, 0.0);
			NoiseBus.emit(level, loudNoise, NoiseKind.FIRE, 1.0);
			helper.assertTrue(state.state() == AlertState.SEARCHING,
					"a loud upgrading sound during the loss grace must take priority, was "
							+ state.state());
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"the old chase target must be dropped when investigating the loud source");
			helper.assertTrue(loudNoise.equals(state.investigatePoint()),
					"the new sound source must become the investigation point");
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(player);
			resetAll();
		}
	}

	// ---- P2-1: what the target selector keeps and drops ---------------------

	/**
	 * Reads the protected {@code Mob#targetSelector} (26.2 has no public getter; only
	 * {@code getGoalSelector()} is exposed for tests). Read-only introspection used to
	 * pin which vanilla target goals survive S6-2.
	 */
	private static List<Goal> targetGoals(Mob mob) {
		try {
			Field field = Mob.class.getDeclaredField("targetSelector");
			field.setAccessible(true);
			GoalSelector selector = (GoalSelector) field.get(mob);
			return selector.getAvailableGoals().stream().map(WrappedGoal::getGoal).toList();
		} catch (ReflectiveOperationException failure) {
			throw new AssertionError("cannot inspect the target selector of " + mob, failure);
		}
	}

	private static String goalNames(List<Goal> goals) {
		return goals.stream().map(goal -> goal.getClass().getSimpleName()).toList().toString();
	}

	/**
	 * S6-2 removes only the wide-area automatic target goals. Every body keeps
	 * {@code HurtByTargetGoal} (retaliation), the enderman keeps its stare-to-anger
	 * {@code EndermanLookForPlayerGoal}, and no body keeps a plain
	 * {@code NearestAttackableTargetGoal} (including the spider's darkness-gated
	 * subclass).
	 */
	@GameTest(maxTicks = 40)
	public void wideAutoTargetGoalIsRemovedButReactionGoalsStay(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		List<EntityType<? extends Mob>> types = List.of(
				G2Entities.NECROMORPH,
				G2Entities.NECROMORPH_SKELETON,
				G2Entities.NECROMORPH_SPIDER,
				G2Entities.NECROMORPH_CREEPER,
				G2Entities.NECROMORPH_ENDERMAN);
		for (int i = 0; i < types.size(); i++) {
			Mob mob = NecromorphSpawner.spawnBody(level,
					helper.absolutePos(new BlockPos(2, 2, 2 + i)), types.get(i), Variant.MELEE,
					false, false);
			try {
				helper.assertTrue(mob instanceof NecromorphMob,
						"precondition: body type " + i + " must be a NecromorphMob");
				List<Goal> goals = targetGoals(mob);
				helper.assertTrue(goals.stream().anyMatch(goal -> goal instanceof HurtByTargetGoal),
						"body type " + i + " must keep HurtByTargetGoal so it retaliates, has "
								+ goalNames(goals));
				helper.assertTrue(goals.stream().noneMatch(goal ->
								goal instanceof NearestAttackableTargetGoal<?>
										&& !"EndermanLookForPlayerGoal".equals(goal.getClass().getSimpleName())),
						"body type " + i + " must not keep a wide-area auto-target goal, has "
								+ goalNames(goals));
				boolean isEnderman = mob instanceof NecromorphEnderman;
				boolean hasLookAnger = goals.stream().anyMatch(goal ->
						"EndermanLookForPlayerGoal".equals(goal.getClass().getSimpleName()));
				if (isEnderman) {
					helper.assertTrue(hasLookAnger,
							"the enderman must keep its stare-to-anger goal, has " + goalNames(goals));
				} else {
					helper.assertTrue(!hasLookAnger,
							"only the enderman registers EndermanLookForPlayerGoal, has "
									+ goalNames(goals));
				}
			} finally {
				if (mob != null) {
					mob.discard();
				}
			}
		}
		helper.succeed();
	}

	/**
	 * Behavioral counterpart: a player standing 5 blocks in front of a necromorph
	 * (in line of sight, inside the old 36-block auto-target range) does not become
	 * a target just because the body is ticked. Only weak vision (6 blocks, 8 ticks)
	 * or a reaction goal may set one.
	 */
	@GameTest(maxTicks = 60)
	public void removedAutoTargetGoalDoesNotLockOntoAPlayerInSight(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer player = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, player);
			Vec3 mobPos = mob.position();
			player.setPos(mobPos.x + 3.0, mobPos.y, mobPos.z);
			face(mob, player.position());
			helper.assertTrue(mob.hasLineOfSight(player),
					"precondition: the player must be in line of sight");
			for (int i = 0; i < 200; i++) {
				mob.tick();
			}
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"a wide-area auto-target goal must not lock onto a player in sight, targeted "
							+ mob.getTargetUnchecked());
			helper.assertTrue(HearingController.state(mob) == null,
					"ticking the mob alone must not create a hearing state");
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(player);
			resetAll();
		}
	}

	/**
	 * Retaliation still works and is not undone by the hearing controller: a hit
	 * from behind (outside the 70-degree weak vision) makes the mob target its
	 * attacker through the retained {@code HurtByTargetGoal}, and ticking the
	 * controller leaves that target alone while the state stays CALM.
	 */
	@GameTest(maxTicks = 60)
	public void hurtByTargetRetaliatesAndTheHearingControllerLeavesItAlone(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer player = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, player);
			Vec3 mobPos = mob.position();
			player.setPos(mobPos.x - 1.0, mobPos.y, mobPos.z);
			face(mob, mobPos.add(2.0, 0.0, 0.0));
			helper.assertTrue(!HearingController.inFieldOfView(mob.getYRot(), mob.position(),
					player.position(), 70.0),
					"precondition: the attacker must be outside the 70-degree weak vision");
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"precondition: the body starts with no target");

			// Entity.tickCount is advanced by ServerLevel, not by Entity#tick; bump it so
			// HurtByTargetGoal's timestamp differs from its initial 0.
			mob.tickCount = 1;
			float healthBefore = mob.getHealth();
			boolean hurt = mob.hurtServer(level, level.damageSources().playerAttack(player), 2.0f);
			helper.assertTrue(hurt, "precondition: the hit must land on the body");
			helper.assertTrue(mob.getHealth() < healthBefore,
					"precondition: the hit must reduce the body's health");
			helper.assertTrue(mob.getLastHurtByMob() == player,
					"precondition: the body must remember the attacker");

			for (int i = 0; i < 5; i++) {
				mob.tick();
			}
			helper.assertTrue(mob.getTargetUnchecked() == player,
					"HurtByTargetGoal must set the attacker as the target, was "
							+ mob.getTargetUnchecked());

			for (int i = 0; i < 5; i++) {
				HearingController.tick(level.getServer());
			}
			helper.assertTrue(mob.getTargetUnchecked() == player,
					"the hearing controller must not clear the retaliation target, was "
							+ mob.getTargetUnchecked());
			HearingState state = HearingController.state(mob);
			helper.assertTrue(state == null || state.state() == AlertState.CALM,
					"the unseeing body stays CALM while it retaliates, was "
							+ (state == null ? "untracked" : state.state()));
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(player);
			resetAll();
		}
	}

	// ---- P2 follow-up (D101 rev3): existing retaliation target vs sound priority ----

	/**
	 * Arms a real vanilla retaliation target: the attacker stands outside weak
	 * vision behind the mob, one hit lands, and the retained
	 * {@code HurtByTargetGoal} sets the live target through real mob ticks. The
	 * existing silent control remains
	 * {@link #hurtByTargetRetaliatesAndTheHearingControllerLeavesItAlone}.
	 */
	private static void armRetaliation(GameTestHelper helper, ServerLevel level, Mob mob,
			ServerPlayer attacker) {
		Vec3 mobPos = mob.position();
		attacker.setPos(mobPos.x - 1.0, mobPos.y, mobPos.z);
		face(mob, mobPos.add(2.0, 0.0, 0.0));
		helper.assertTrue(!HearingController.inFieldOfView(mob.getYRot(), mob.position(),
				attacker.position(), 70.0),
				"precondition: the attacker must be outside the 70-degree weak vision");
		helper.assertTrue(mob.getTargetUnchecked() == null,
				"precondition: the body starts with no target");
		mob.tickCount = 1;
		float healthBefore = mob.getHealth();
		boolean hurt = mob.hurtServer(level, level.damageSources().playerAttack(attacker), 2.0f);
		helper.assertTrue(hurt, "precondition: the hit must land on the body");
		helper.assertTrue(mob.getHealth() < healthBefore,
				"precondition: the hit must reduce the body's health");
		helper.assertTrue(mob.getLastHurtByMob() == attacker,
				"precondition: the body must remember the attacker");
		for (int i = 0; i < 5; i++) {
			mob.tick();
		}
		helper.assertTrue(mob.getTargetUnchecked() == attacker,
				"HurtByTargetGoal must set the attacker as the real target, was "
						+ mob.getTargetUnchecked());
	}

	private static WrappedGoal investigateGoal(Mob mob) {
		for (WrappedGoal wrapped : mob.getGoalSelector().getAvailableGoals()) {
			if (wrapped.getGoal() instanceof InvestigateNoiseGoal) {
				return wrapped;
			}
		}
		throw new AssertionError("InvestigateNoiseGoal must be registered");
	}

	/**
	 * Ticks the real {@code GoalSelector}/navigation until the investigation goal
	 * is running and has computed a path to the sound source's block column (the
	 * ground pathfinder adjusts the target down to the walkable surface, so the
	 * column and a one-block vertical tolerance identify the source).
	 */
	private static void assertGoalNavigatesTo(GameTestHelper helper, Mob mob, WrappedGoal investigate,
			Vec3 noisePos, String description) {
		BlockPos expected = BlockPos.containing(noisePos);
		for (int i = 0; i < 60 && !(investigate.isRunning()
				&& navTargetMatches(mob.getNavigation().getTargetPos(), expected)); i++) {
			mob.tick();
		}
		helper.assertTrue(investigate.isRunning(),
				description + ": InvestigateNoiseGoal must actually be running");
		BlockPos navTarget = mob.getNavigation().getTargetPos();
		helper.assertTrue(navTargetMatches(navTarget, expected),
				description + ": the investigation goal must navigate to the sound source " + expected
						+ ", was " + navTarget);
	}

	private static boolean navTargetMatches(BlockPos navTarget, BlockPos expected) {
		return navTarget != null
				&& navTarget.getX() == expected.getX()
				&& navTarget.getZ() == expected.getZ()
				&& Math.abs(navTarget.getY() - expected.getY()) <= 1;
	}

	/**
	 * P2 follow-up: an existing vanilla retaliation target counts as a chase; an
	 * upgrading loud sound from a different direction takes priority — the target
	 * is cleared (and cannot be re-asserted by the running retaliation goal), the
	 * state enters SEARCHING at the sound, and the real
	 * {@code GoalSelector}/navigation actually sends {@code InvestigateNoiseGoal}
	 * to that source.
	 */
	@GameTest(maxTicks = 80)
	public void retaliationTargetYieldsToALoudSoundAndInvestigatesTheSource(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer attacker = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, attacker);
			armRetaliation(helper, level, mob, attacker);
			HearingState calm = HearingController.state(mob);
			helper.assertTrue(calm == null || calm.state() == AlertState.CALM,
					"precondition: the retaliating body is CALM while silent, was "
							+ (calm == null ? "untracked" : calm.state()));
			Vec3 mobPos = mob.position();
			Vec3 noisePos = mobPos.add(0.0, 0.0, 3.0);
			helper.assertTrue(noisePos.distanceTo(attacker.position()) > 3.0,
					"precondition: the sound must come from a different direction than the attacker");

			NoiseBus.emit(level, noisePos, NoiseKind.FIRE, 1.0);
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.SEARCHING,
					"a loud sound during an existing chase must enter SEARCHING, was "
							+ state.state());
			helper.assertTrue(noisePos.equals(state.investigatePoint()),
					"the investigation point must be the sound source, was "
							+ state.investigatePoint());
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"the upgrading sound must clear the existing retaliation target, targeted "
							+ mob.getTargetUnchecked());

			WrappedGoal investigate = investigateGoal(mob);
			assertGoalNavigatesTo(helper, mob, investigate, noisePos,
					"the loud sound took priority over the retaliation chase");
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"the old retaliation target must stay cleared while walking to the sound, targeted "
							+ mob.getTargetUnchecked());
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(attacker);
			resetAll();
		}
	}

	/**
	 * P2 follow-up: a single quiet clue against an existing retaliation target
	 * must not interrupt the chase — the target stays, no fake search state or
	 * investigation point is created (explicit choice: the state remains CALM),
	 * but the sequence and clue are recorded once for the repeat window.
	 */
	@GameTest(maxTicks = 80)
	public void retaliationTargetIgnoresASingleQuietClue(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer attacker = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, attacker);
			armRetaliation(helper, level, mob, attacker);
			Vec3 mobPos = mob.position();
			Vec3 quietPos = mobPos.add(0.0, 0.0, 3.0);
			NoiseBus.emit(level, quietPos, NoiseKind.FIRE, 0.4);
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.CALM,
					"a quiet clue during an existing chase must keep CALM instead of faking a search, was "
							+ state.state());
			helper.assertTrue(state.investigatePoint() == null,
					"a quiet clue must not set an investigation point while the chase is held, was "
							+ state.investigatePoint());
			helper.assertTrue(state.recentClueCount() == 1,
					"the quiet clue must still be remembered for the repeat window, counted "
							+ state.recentClueCount());
			helper.assertTrue(mob.getTargetUnchecked() == attacker,
					"a single quiet clue must not clear the retaliation target, targeted "
							+ mob.getTargetUnchecked());

			HearingMemory heard = NoiseBus.lastHeard(mob).orElseThrow();
			boolean replayed = HearingController.onHeard(mob, heard,
					HearingController.currentTick()).accepted();
			helper.assertTrue(!replayed,
					"the same sequence replayed must be refused by the state machine");
			helper.assertTrue(state.state() == AlertState.CALM
							&& state.recentClueCount() == 1,
					"replaying the sequence must not count again, state was "
							+ state.state() + " with " + state.recentClueCount() + " clues");
			helper.assertTrue(mob.getTargetUnchecked() == attacker,
					"replaying the sequence must keep the retaliation target");

			WrappedGoal investigate = investigateGoal(mob);
			for (int i = 0; i < 4; i++) {
				mob.tick();
			}
			helper.assertTrue(!investigate.isRunning(),
					"InvestigateNoiseGoal must not run while the old chase target is kept");
			helper.assertTrue(mob.getTargetUnchecked() == attacker,
					"the retaliation target must survive ticking the mob");
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(attacker);
			resetAll();
		}
	}

	/**
	 * P2 follow-up: two distinct low-threshold sequences inside the repeat window
	 * upgrade an existing retaliation chase to SEARCHING toward the newest source,
	 * clearing the target and sending the real investigation goal to that source;
	 * the same sequence never counts twice.
	 */
	@GameTest(maxTicks = 80)
	public void retaliationTargetUpgradesOnASecondQuietSequenceInTheWindow(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer attacker = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, attacker);
			armRetaliation(helper, level, mob, attacker);
			Vec3 mobPos = mob.position();
			Vec3 firstPos = mobPos.add(0.0, 0.0, 3.0);
			Vec3 secondPos = mobPos.add(0.0, 0.0, -3.0);

			NoiseBus.emit(level, firstPos, NoiseKind.FIRE, 0.4);
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.CALM
							&& state.recentClueCount() == 1,
					"precondition: the first quiet clue keeps CALM and waits in the window, was "
							+ state.state() + "/" + state.recentClueCount());
			helper.assertTrue(mob.getTargetUnchecked() == attacker,
					"precondition: the first quiet clue keeps the retaliation target");

			NoiseBus.emit(level, secondPos, NoiseKind.FIRE, 0.4);
			helper.assertTrue(state.state() == AlertState.SEARCHING,
					"a second distinct quiet sequence in the window must upgrade to SEARCHING, was "
							+ state.state());
			helper.assertTrue(secondPos.equals(state.investigatePoint()),
					"the upgrade must investigate the newest sound source, was "
							+ state.investigatePoint());
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"the repeat upgrade must clear the retaliation target, targeted "
							+ mob.getTargetUnchecked());
			helper.assertTrue(state.recentClueCount() == 0,
					"crossing the repeat threshold must reset the clue window, counted "
							+ state.recentClueCount());

			WrappedGoal investigate = investigateGoal(mob);
			assertGoalNavigatesTo(helper, mob, investigate, secondPos,
					"the repeat upgrade cleared the retaliation target");
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(attacker);
			resetAll();
		}
	}

	/**
	 * Weak vision covers attackable non-player living entities: a villager 2 blocks
	 * in front is confirmed as COMBAT after 8 ticks, the COMBAT loop resolves it by
	 * UUID inside the level (not through the player list), and it stays the target.
	 */
	@GameTest(maxTicks = 60)
	public void weakVisionConfirmsANonPlayerLivingEntityAndKeepsItInCombat(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer anchor = survivalPlayer(helper);
		Villager villager = null;
		try {
			parkForeignPlayers(level, anchor);
			// The discovery scan is anchored on players: keep a survival player 7 blocks
			// behind the mob (outside the 6-block weak vision range and the 70-degree FOV)
			// so the mob is scanned without competing as a candidate.
			Vec3 mobPos = mob.position();
			anchor.setPos(mobPos.x - 7.0, mobPos.y, mobPos.z);
			villager = helper.spawn(EntityTypes.VILLAGER, new BlockPos(6, 2, 3));
			villager.setNoAi(true);
			helper.assertTrue(villager.isAlive() && !(villager instanceof NecromorphMob),
					"precondition: the villager must be a living non-necromorph");
			helper.assertTrue(mob.canAttack(villager),
					"precondition: the shared attack predicate must allow a villager");
			face(mob, villager.position());
			helper.assertTrue(mob.hasLineOfSight(villager),
					"precondition: the villager must be unobstructed");
			for (int i = 0; i < 8; i++) {
				HearingController.tick(level.getServer());
			}
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.COMBAT,
					"weak vision must confirm a non-player target after 8 ticks, was "
							+ state.state());
			helper.assertTrue(mob.getTargetUnchecked() == villager,
					"COMBAT must set the confirmed villager as the target, was "
							+ mob.getTargetUnchecked());
			helper.assertTrue(villager.getUUID().equals(state.targetId()),
					"the state must record the villager UUID");

			for (int i = 0; i < 3; i++) {
				HearingController.tick(level.getServer());
			}
			helper.assertTrue(state.state() == AlertState.COMBAT,
					"a visible non-player target must keep COMBAT, was " + state.state());
			helper.assertTrue(mob.getTargetUnchecked() == villager,
					"COMBAT must resolve the non-player target by UUID in the level, was "
							+ mob.getTargetUnchecked());
			helper.assertTrue(state.targetLostTicks() == 0,
					"a visible non-player target must not advance the loss timer, was "
							+ state.targetLostTicks());
			helper.succeed();
		} finally {
			if (villager != null) {
				villager.discard();
			}
			mob.discard();
			dropPlayers(anchor);
			resetAll();
		}
	}

	// ---- P2-A (D101 rev2): DWELL holds MOVE against a lower-priority wander ----

	/**
	 * Deterministic lower-priority {@code MOVE} goal. It can always use and would
	 * start on the first goal-selector tick if {@code MOVE} were free, so it makes
	 * the DWELL takeover failure reproducible without depending on the random roll
	 * inside {@code WaterAvoidingRandomStrollGoal}.
	 */
	private static final class TakeoverStrollGoal extends Goal {
		private final Mob mob;
		private final Vec3 destination;
		private boolean started;
		private boolean ticking;

		TakeoverStrollGoal(Mob mob, Vec3 destination) {
			this.mob = mob;
			this.destination = destination;
			this.setFlags(EnumSet.of(Goal.Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return true;
		}

		@Override
		public void start() {
			started = true;
			mob.getNavigation().moveTo(destination.x, destination.y, destination.z, 1.0);
		}

		@Override
		public void tick() {
			ticking = true;
		}
	}

	/**
	 * P2-A: during DWELL the body must not hand MOVE to a lower-priority wander
	 * goal. Uses real {@code GoalSelector}/entity ticks ({@code mob.tick()}) rather
	 * than only manual controller calls: while DWELL lasts, the investigation goal
	 * stays running, the deterministic takeover goal and the real
	 * {@code WaterAvoidingRandomStrollGoal} never start, and the body stays near
	 * the investigation point; after RETURN begins, the body navigates back toward
	 * the anchor.
	 */
	@GameTest(maxTicks = 120)
	public void dwellHoldsMoveAgainstLowerPriorityWanderAndReturnMovesAgain(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		try {
			parkForeignPlayers(level);
			Vec3 anchor = mob.position();
			Vec3 noisePoint = anchor.add(4.0, 0.0, 0.0);
			NoiseBus.emit(level, noisePoint, NoiseKind.FIRE, 0.4);
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.SUSPICIOUS
							&& state.phase() == HearingState.Phase.WALK,
					"precondition: a quiet sound starts a SUSPICIOUS walk, was "
							+ state.state() + "/" + state.phase());
			helper.assertTrue(noisePoint.equals(state.investigatePoint()),
					"precondition: the investigation point must be the sound position");
			helper.assertTrue(anchor.equals(state.anchor()),
					"precondition: the anchor must be the position where the sound was heard");

			// Stand on the investigation point and advance the controller once: arrival
			// (3D distance <= 2) enters DWELL. The default dwell is 100 ticks.
			mob.setPos(noisePoint.x, mob.getY(), noisePoint.z);
			HearingController.tick(level.getServer());
			helper.assertTrue(state.state() == AlertState.SUSPICIOUS
							&& state.phase() == HearingState.Phase.DWELL,
					"precondition: arriving on the investigation point enters DWELL, was "
							+ state.state() + "/" + state.phase());

			Vec3 wanderTarget = noisePoint.add(-12.0, 0.0, 0.0);
			TakeoverStrollGoal takeover = new TakeoverStrollGoal(mob, wanderTarget);
			mob.getGoalSelector().addGoal(7, takeover);
			WrappedGoal investigate = null;
			WrappedGoal randomStroll = null;
			for (WrappedGoal wrapped : mob.getGoalSelector().getAvailableGoals()) {
				if (wrapped.getGoal() instanceof InvestigateNoiseGoal) {
					investigate = wrapped;
				}
				if (wrapped.getGoal() instanceof WaterAvoidingRandomStrollGoal) {
					randomStroll = wrapped;
				}
			}
			helper.assertTrue(investigate != null,
					"precondition: InvestigateNoiseGoal must be registered");
			helper.assertTrue(randomStroll != null,
					"precondition: the vanilla random stroll goal must be registered");

			Vec3 dwellStart = mob.position();
			for (int i = 0; i < 20; i++) {
				HearingController.tick(level.getServer());
				mob.tick();
				helper.assertTrue(state.phase() == HearingState.Phase.DWELL,
						"precondition: DWELL must still hold during the loop, failed at tick "
								+ (i + 1) + " with " + state.phase());
			}
			helper.assertTrue(investigate.isRunning(),
					"InvestigateNoiseGoal must keep running during DWELL so MOVE stays locked");
			helper.assertTrue(!takeover.started && !takeover.ticking,
					"a deterministic lower-priority MOVE goal must not start while DWELL holds MOVE");
			helper.assertTrue(!randomStroll.isRunning(),
					"WaterAvoidingRandomStrollGoal must not run while DWELL holds MOVE");
			double horizontalDrift = Math.hypot(mob.getX() - dwellStart.x,
					mob.getZ() - dwellStart.z);
			helper.assertTrue(horizontalDrift <= 0.5,
					"the body must stay near the investigation point during DWELL, horizontal drift "
							+ horizontalDrift);
			double horizontalOffPoint = Math.hypot(mob.getX() - noisePoint.x,
					mob.getZ() - noisePoint.z);
			helper.assertTrue(horizontalOffPoint <= 0.5,
					"the body must remain on its investigation point during DWELL, horizontal offset "
							+ horizontalOffPoint);

			// Let the dwell budget elapse through the controller: the state enters RETURN
			// and exposes the anchor as the navigation point.
			for (int i = 0; i < 100 && state.state() != AlertState.RETURN; i++) {
				HearingController.tick(level.getServer());
			}
			helper.assertTrue(state.state() == AlertState.RETURN
							&& state.phase() == HearingState.Phase.RETURN
							&& anchor.equals(state.navigationPoint()),
					"the elapsed dwell must enter RETURN toward the anchor, was "
							+ state.state() + "/" + state.phase() + "/" + state.navigationPoint());

			double distanceBeforeReturn = mob.position().distanceTo(anchor);
			for (int i = 0; i < 60
					&& mob.position().distanceTo(anchor) >= distanceBeforeReturn - 0.5; i++) {
				HearingController.tick(level.getServer());
				mob.tick();
			}
			helper.assertTrue(mob.position().distanceTo(anchor) < distanceBeforeReturn - 0.5,
					"RETURN must navigate back toward the anchor, distance "
							+ distanceBeforeReturn + " -> " + mob.position().distanceTo(anchor));
			helper.assertTrue(!takeover.started && !takeover.ticking,
					"the lower-priority wander goal must not replace the return either");
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			resetAll();
		}
	}

	// ---- P2-B (D101 rev2): confirmTicks=1 same-tick hearing/vision arbitration ----

	/**
	 * P2-B contrast (HEARING_FIRST): with the legal
	 * {@code hearing.vision.confirmTicks=1}, a visible target and a valid sound in
	 * the same server tick must keep the investigation (SUSPICIOUS at the sound
	 * point) and must not set a live target or enter COMBAT.
	 */
	@GameTest(maxTicks = 60)
	public void confirmTicksOneHearingFirstKeepsTheSoundThisTick(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer player = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, player);
			ServerConfig.apply(ServerConfig.parse("""
					{
					  "hearing": {
					    "priority": "HEARING_FIRST",
					    "vision": {"confirmTicks": 1}
					  }
					}
					"""));
			helper.assertTrue(HearingController.machine().config().visionConfirmTicks() == 1,
					"precondition: the test config must set vision.confirmTicks=1");
			helper.assertTrue(
					HearingController.machine().config().priority() == HearingPriority.HEARING_FIRST,
					"precondition: the test config must use HEARING_FIRST");
			Vec3 mobPos = mob.position();
			player.setPos(mobPos.x + 2.0, mobPos.y, mobPos.z);
			face(mob, player.position());
			helper.assertTrue(mob.hasLineOfSight(player),
					"precondition: the fixture player must be unobstructed");
			helper.assertTrue(HearingController.inFieldOfView(mob.getYRot(), mob.position(),
					player.position(), 70.0),
					"precondition: the fixture player must be inside the 70-degree FOV");

			long tick = HearingController.currentTick();
			Vec3 noise = mobPos.add(-3.0, 0.0, 0.0);
			NoiseBus.emit(level, noise, NoiseKind.FIRE, 0.4);
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.SUSPICIOUS
							&& noise.equals(state.investigatePoint()),
					"precondition: a quiet sound starts SUSPICIOUS at the sound position, was "
							+ state.state() + "/" + state.investigatePoint());
			helper.assertTrue(state.lastAcceptedHearingTick() == tick,
					"the accepted sound tick must be the controller arbitration tick, was "
							+ state.lastAcceptedHearingTick() + " vs " + tick);

			// Same arbitration tick: controller step observes the visible player with
			// confirmTicks=1, but HEARING_FIRST owns this tick.
			HearingController.tick(level.getServer());
			helper.assertTrue(state.state() == AlertState.SUSPICIOUS,
					"HEARING_FIRST must keep SUSPICIOUS on the accepted sound tick with "
							+ "confirmTicks=1, was " + state.state());
			helper.assertTrue(noise.equals(state.investigatePoint()),
					"the sound investigation point must survive the same-tick sighting, was "
							+ state.investigatePoint());
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"HEARING_FIRST must not set a live target on the accepted sound tick, targeted "
							+ mob.getTargetUnchecked());

			// The next controller tick with no new sound lets the sighting confirm.
			HearingController.tick(level.getServer());
			helper.assertTrue(state.state() == AlertState.COMBAT,
					"the next tick without a new sound must confirm COMBAT, was "
							+ state.state());
			helper.assertTrue(mob.getTargetUnchecked() == player,
					"the next tick must set the confirmed visible player as the live target, was "
							+ mob.getTargetUnchecked());
			helper.assertTrue(state.investigatePoint() == null,
					"the later COMBAT confirmation clears the investigation point, was "
							+ state.investigatePoint());
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(player);
			resetAll();
		}
	}

	/**
	 * P2-B contrast (VISION_FIRST): the same legal
	 * {@code vision.confirmTicks=1}, visible target and same-tick sound under
	 * {@code VISION_FIRST} let vision win the configured priority: COMBAT, live
	 * target set to the visible player, investigation point cleared.
	 */
	@GameTest(maxTicks = 60)
	public void confirmTicksOneVisionFirstConfirmsTheSameTick(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer player = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, player);
			ServerConfig.apply(ServerConfig.parse("""
					{
					  "hearing": {
					    "priority": "VISION_FIRST",
					    "vision": {"confirmTicks": 1}
					  }
					}
					"""));
			helper.assertTrue(HearingController.machine().config().visionConfirmTicks() == 1,
					"precondition: the test config must set vision.confirmTicks=1");
			helper.assertTrue(
					HearingController.machine().config().priority() == HearingPriority.VISION_FIRST,
					"precondition: the test config must use VISION_FIRST");
			Vec3 mobPos = mob.position();
			player.setPos(mobPos.x + 2.0, mobPos.y, mobPos.z);
			face(mob, player.position());
			helper.assertTrue(mob.hasLineOfSight(player),
					"precondition: the fixture player must be unobstructed");
			helper.assertTrue(HearingController.inFieldOfView(mob.getYRot(), mob.position(),
					player.position(), 70.0),
					"precondition: the fixture player must be inside the 70-degree FOV");

			Vec3 noise = mobPos.add(-3.0, 0.0, 0.0);
			NoiseBus.emit(level, noise, NoiseKind.FIRE, 0.4);
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.SUSPICIOUS
							&& noise.equals(state.investigatePoint()),
					"precondition: the sound records SUSPICIOUS at its position, was "
							+ state.state() + "/" + state.investigatePoint());

			HearingController.tick(level.getServer());
			helper.assertTrue(state.state() == AlertState.COMBAT,
					"VISION_FIRST must let same-tick vision confirm COMBAT with confirmTicks=1, was "
							+ state.state());
			helper.assertTrue(mob.getTargetUnchecked() == player,
					"VISION_FIRST must set the visible player as the live target, targeted "
							+ mob.getTargetUnchecked());
			helper.assertTrue(player.getUUID().equals(state.targetId()),
					"the state must record the confirmed player as the target id, was "
							+ state.targetId());
			helper.assertTrue(state.investigatePoint() == null,
					"COMBAT must clear the sound investigation point under VISION_FIRST, was "
							+ state.investigatePoint());
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(player);
			resetAll();
		}
	}

	// ---- P2-2: COMBAT actually attacks -------------------------------------

	/**
	 * After weak vision confirms COMBAT, the real vanilla {@code MeleeAttackGoal}
	 * runs and damages the confirmed target.
	 *
	 * <p>The target is a villager, not the fixture {@code ServerPlayer}: in 26.2
	 * {@code ServerPlayer#isInvulnerableTo} returns true while the connection has
	 * not loaded a client ({@code ServerPlayer.java:1265}), so a placed test
	 * player can never take damage. A villager is a real attackable living entity
	 * (the same kind the removed vanilla goals used to pick), so it proves the
	 * vanilla attack actually executes rather than only that a target field is
	 * set. The survival player stands 7 blocks behind the mob as the discovery
	 * anchor and stays outside weak vision range and FOV.
	 *
	 * <p>The GameTest body is synchronous, so the test ticks the mob itself and
	 * lifts the shared game time over {@code MeleeAttackGoal}'s 20-tick
	 * acquisition throttle for the duration of those ticks, restoring it after.
	 */
	@GameTest(maxTicks = 80)
	public void confirmedCombatTargetIsActuallyAttacked(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnMob(helper);
		ServerPlayer anchor = survivalPlayer(helper);
		Villager target = null;
		try {
			parkForeignPlayers(level, anchor);
			Vec3 mobPos = mob.position();
			anchor.setPos(mobPos.x - 7.0, mobPos.y, mobPos.z);
			target = helper.spawn(EntityTypes.VILLAGER, new BlockPos(4, 2, 3));
			target.setNoAi(true);
			face(mob, target.position());
			helper.assertTrue(mob.hasLineOfSight(target), "precondition: unobstructed");
			helper.assertTrue(mob.isWithinMeleeAttackRange(target),
					"precondition: the fixture target must be inside melee reach");
			helper.assertTrue(mob.canAttack(target),
					"precondition: the body must be allowed to attack the target");
			for (int i = 0; i < 8; i++) {
				HearingController.tick(level.getServer());
			}
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.COMBAT
							&& mob.getTargetUnchecked() == target,
					"precondition: weak vision must confirm COMBAT and set the target");

			float healthBefore = target.getHealth();
			long originalGameTime = level.getLevelData().getGameTime();
			ServerLevelData data = (ServerLevelData) level.getLevelData();
			data.setGameTime(Math.max(originalGameTime, 1000L));
			try {
				for (int i = 0; i < 20 && target.getHealth() == healthBefore; i++) {
					mob.tick();
				}
			} finally {
				data.setGameTime(originalGameTime);
			}
			helper.assertTrue(target.getHealth() < healthBefore,
					"the vanilla melee attack goal must actually damage the confirmed target, "
							+ "target health stayed at " + target.getHealth());
			NoiseBus.clear();
			helper.succeed();
		} finally {
			if (target != null) {
				target.discard();
			}
			mob.discard();
			dropPlayers(anchor);
			resetAll();
		}
	}

	// ---- P2-A (D101 rev4): enderman look-for-player goal vs SEARCHING ----------

	/**
	 * P2-A: the enderman keeps {@code EndermanLookForPlayerGoal}, whose 26.2
	 * {@code canUse()} ({@code EnderMan.java:496-499}) has no timestamp guard and
	 * re-enters {@code Mob#setTarget} about every 5 ticks while the player is
	 * angry ({@code EnderMan.java:545-548} → {@code NearestAttackableTargetGoal#start}).
	 * A real retaliation target acquired through {@code HurtByTargetGoal} must
	 * yield to an upgrading loud sound, and 25 real mob ticks (well past the ~3-6
	 * tick re-acquisition window) must leave the target null while the enderman
	 * stays {@code SEARCHING} and its {@code InvestigateNoiseGoal} keeps running.
	 */
	@GameTest(maxTicks = 140)
	public void endermanRetaliationTargetYieldsToALoudSoundAndStaysCleared(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnEnderman(helper);
		ServerPlayer attacker = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, attacker);
			armRetaliation(helper, level, mob, attacker);
			helper.assertTrue(((NecromorphEnderman) mob).isAngryAt(attacker, level),
					"precondition: the enderman must still be angry at the attacker so "
							+ "EndermanLookForPlayerGoal keeps retrying");
			Vec3 mobPos = mob.position();
			Vec3 noisePos = mobPos.add(0.0, 0.0, 3.0);
			helper.assertTrue(noisePos.distanceTo(attacker.position()) > 3.0,
					"precondition: the sound must come from a different direction than the attacker");

			NoiseBus.emit(level, noisePos, NoiseKind.FIRE, 1.0);
			HearingState state = state(helper, mob);
			helper.assertTrue(state.state() == AlertState.SEARCHING,
					"a loud sound during the enderman chase must enter SEARCHING, was "
							+ state.state());
			helper.assertTrue(noisePos.equals(state.investigatePoint()),
					"the investigation point must be the sound source, was "
							+ state.investigatePoint());
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"the upgrading sound must clear the enderman target, targeted "
							+ mob.getTargetUnchecked());

			WrappedGoal investigate = investigateGoal(mob);
			assertGoalNavigatesTo(helper, mob, investigate, noisePos,
					"the loud sound took priority over the enderman chase");

			for (int i = 0; i < 25; i++) {
				HearingController.tick(level.getServer());
				mob.tick();
				helper.assertTrue(mob.getTargetUnchecked() == null,
						"EndermanLookForPlayerGoal must not re-acquire a target while SEARCHING, targeted "
								+ mob.getTargetUnchecked() + " at tick " + (i + 1));
				helper.assertTrue(state.state() == AlertState.SEARCHING,
						"the state must stay SEARCHING while investigating, was "
								+ state.state() + " at tick " + (i + 1));
				helper.assertTrue(investigate.isRunning(),
						"InvestigateNoiseGoal must keep running so the enderman does not walk to the old target, at tick "
								+ (i + 1));
			}
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"the enderman target must remain null after the whole look-for-player window");
			helper.assertTrue(((NecromorphEnderman) mob).isAngryAt(attacker, level),
					"precondition: the attacker must still be anger-inducing after the window "
							+ "so the vanilla goal really retried");
			BlockPos navTarget = mob.getNavigation().getTargetPos();
			helper.assertTrue(navTarget == null
							|| navTargetMatches(navTarget, BlockPos.containing(noisePos)),
					"if still navigating, the goal must target the sound source column, was "
							+ navTarget);
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(attacker);
			resetAll();
		}
	}

	/**
	 * P2-A control: the enderman's stare-to-anger goal is neither deleted nor
	 * muted in {@code CALM} without any sound. With the player 3 blocks in front
	 * and looking at the enderman's eyes, the real
	 * {@code EndermanLookForPlayerGoal} still sets that player as the target.
	 */
	@GameTest(maxTicks = 60)
	public void calmEndermanStareStillAcquiresATarget(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		Mob mob = spawnEnderman(helper);
		ServerPlayer player = survivalPlayer(helper);
		try {
			parkForeignPlayers(level, player);
			Vec3 mobPos = mob.position();
			player.setPos(mobPos.x + 3.0, mobPos.y, mobPos.z);
			player.lookAt(EntityAnchorArgument.Anchor.EYES, mob.getEyePosition());
			helper.assertTrue(player.hasLineOfSight(mob),
					"precondition: the staring player must have line of sight to the enderman");
			helper.assertTrue(mob.getTargetUnchecked() == null,
					"precondition: the enderman starts with no target");
			for (int i = 0; i < 20 && mob.getTargetUnchecked() == null; i++) {
				mob.tick();
			}
			helper.assertTrue(mob.getTargetUnchecked() == player,
					"in CALM with no sound, EndermanLookForPlayerGoal must still acquire the staring player, targeted "
							+ mob.getTargetUnchecked());
			HearingState state = HearingController.state(mob);
			helper.assertTrue(state == null || state.state() == AlertState.CALM,
					"the stare-only acquisition must stay CALM/untracked, was "
							+ (state == null ? "untracked" : state.state()));
			NoiseBus.clear();
			helper.succeed();
		} finally {
			mob.discard();
			dropPlayers(player);
			resetAll();
		}
	}

	/**
	 * P2-A / P3 #3: while {@code SEARCHING}, a hit triggers the retained
	 * {@code HurtByTargetGoal}, but every body's {@code setTarget} entry refuses
	 * the non-vision-confirmed target. Chosen policy: suppress the retaliation
	 * target (do not switch to {@code COMBAT}); each of the five bodies keeps
	 * target null and stays {@code SEARCHING}, so "SEARCHING with a live target"
	 * cannot occur.
	 */
	@GameTest(maxTicks = 100)
	public void searchingBodySuppressesARetaliationTargetForEveryBodyType(GameTestHelper helper) {
		resetAll();
		ServerLevel level = helper.getLevel();
		List<EntityType<? extends Mob>> types = List.of(
				G2Entities.NECROMORPH,
				G2Entities.NECROMORPH_SKELETON,
				G2Entities.NECROMORPH_SPIDER,
				G2Entities.NECROMORPH_CREEPER,
				G2Entities.NECROMORPH_ENDERMAN);
		for (int i = 0; i < types.size(); i++) {
			Mob mob = null;
			ServerPlayer attacker = null;
			try {
				mob = spawnBody(helper, types.get(i), Variant.MELEE, new BlockPos(3, 2, 3));
				attacker = survivalPlayer(helper);
				parkForeignPlayers(level, attacker);
				Vec3 mobPos = mob.position();
				Vec3 noisePos = mobPos.add(0.0, 0.0, 3.0);
				NoiseBus.emit(level, noisePos, NoiseKind.FIRE, 1.0);
				HearingState state = state(helper, mob);
				helper.assertTrue(state.state() == AlertState.SEARCHING,
						"precondition: body type " + i + " must be SEARCHING, was "
								+ state.state());
				helper.assertTrue(noisePos.equals(state.investigatePoint()),
						"precondition: body type " + i + " must investigate the sound source");

				attacker.setPos(mobPos.x - 1.0, mobPos.y, mobPos.z);
				face(mob, mobPos.add(2.0, 0.0, 0.0));
				helper.assertTrue(!HearingController.inFieldOfView(mob.getYRot(),
						mob.position(), attacker.position(), 70.0),
						"precondition: the attacker must be outside the 70-degree weak vision for body type " + i);
				mob.tickCount = 1;
				float healthBefore = mob.getHealth();
				boolean hurt = mob.hurtServer(level, level.damageSources().playerAttack(attacker), 2.0f);
				helper.assertTrue(hurt, "precondition: the hit must land on body type " + i);
				helper.assertTrue(mob.getHealth() < healthBefore,
						"precondition: the hit must reduce body type " + i + "'s health");
				helper.assertTrue(mob.getLastHurtByMob() == attacker,
						"precondition: body type " + i + " must remember the attacker");

				for (int tick = 0; tick < 12; tick++) {
					HearingController.tick(level.getServer());
					mob.tick();
					helper.assertTrue(mob.getTargetUnchecked() == null,
							"body type " + i + " must refuse the retaliation target while SEARCHING, targeted "
									+ mob.getTargetUnchecked() + " at tick " + (tick + 1));
					helper.assertTrue(state.state() == AlertState.SEARCHING,
							"body type " + i + " must stay SEARCHING (chosen policy: suppress, not switch to COMBAT), was "
									+ state.state() + " at tick " + (tick + 1));
				}
				NoiseBus.clear();
			} finally {
				if (mob != null) {
					mob.discard();
				}
				if (attacker != null) {
					dropPlayers(attacker);
				}
				resetAll();
			}
		}
		helper.succeed();
	}
}
