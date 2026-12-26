package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Per-player active roll/slide state, protection window and low-posture hold. */
final class SlideState {
	enum Kind {
		ROLL,
		SLIDE
	}

	private static final class State {
		final ServerPlayer player;
		Kind kind;
		Vec3 direction;
		double peakSpeed;
		int totalTicks;
		long startTick;
		long endTick;
		long protectUntil;
		boolean airborne;
		boolean prone;

		State(ServerPlayer player) {
			this.player = player;
		}
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private SlideState() {
	}

	static boolean busy(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && (state.kind != null || state.prone);
	}

	static void begin(ServerPlayer player, boolean slide, Vec3 direction, double speed,
			long now, int protectTicks) {
		State previous = STATES.remove(player.getUUID());
		if (previous != null) {
			SlidePose.release(previous.player);
		}
		State state = new State(player);
		state.kind = slide ? Kind.SLIDE : Kind.ROLL;
		state.direction = direction;
		state.peakSpeed = speed;
		state.totalTicks = SlideMotion.actionTicks(player, slide);
		state.startTick = now;
		state.endTick = now + state.totalTicks;
		state.protectUntil = now + Math.max(0, protectTicks);
		STATES.put(player.getUUID(), state);
		if (slide) {
			SlidePose.enterLowPose(player);
		}
	}

	static long protectionRemaining(UUID id, long gameTime) {
		State state = STATES.get(id);
		return state == null ? 0 : Math.max(0L, state.protectUntil - gameTime);
	}

	static boolean protectedAt(UUID id, long gameTime) {
		State state = STATES.get(id);
		return state != null && gameTime < state.protectUntil;
	}

	static boolean holdsLowPose(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && (state.kind == Kind.SLIDE || state.prone);
	}

	static boolean sliding(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && state.kind == Kind.SLIDE;
	}

	static boolean prone(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state != null && state.prone;
	}

	static void tick(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		if (state == null) {
			return;
		}
		if (!CombatState.isActive(player.getUUID()) || !player.isAlive() || player.isSpectator()) {
			clear(player.getUUID());
			return;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		long now = level.getGameTime();
		if (state.kind != null) {
			advance(player, state, now);
		}
		if (state.prone && SlidePose.canRelease(player)) {
			state.prone = false;
			SlidePose.release(player);
		}
		if (state.kind == null && !state.prone) {
			if (now >= state.protectUntil) {
				SlidePose.release(player);
				STATES.remove(player.getUUID());
			}
		}
		if (holdsLowPose(player)) {
			SlidePose.enforce(player);
		}
	}

	private static void advance(ServerPlayer player, State state, long now) {
		boolean grounded = SlideMotion.grounded(player);
		if (!grounded) {
			// Off a ledge the client keeps the take-off velocity and gravity.
			// Never inject a horizontal brake, another impulse, or extra i-frames.
			if (state.kind == Kind.ROLL) {
				if (now >= state.endTick) finish(player, state);
			} else {
				state.airborne = true;
			}
			return;
		}
		if (state.airborne) {
			state.airborne = false;
			SlideMotion.stopHorizontal(player);
			finish(player, state);
			return;
		}
		if (SlideMotion.wallAhead(player, state.direction)) {
			SlideMotion.stopHorizontal(player);
			finish(player, state);
			return;
		}
		if (now >= state.endTick) {
			SlideMotion.stopHorizontal(player);
			finish(player, state);
			return;
		}
		int elapsed = (int) Math.max(0L, Math.min(state.totalTicks - 1L, now - state.startTick));
		SlideMotion.moveAlong(player, state.direction,
				SlideMotion.curveSpeed(elapsed, state.totalTicks, state.peakSpeed));
		if (SlideMotion.onIce(player)) {
			SlideMotion.capHorizontal(player, state.peakSpeed);
		}
	}

	private static void finish(ServerPlayer player, State state) {
		if (player.level().getGameTime() < state.endTick) {
			dev.g2xmc.net.MotionCuePayload.send(player, dev.g2xmc.net.MotionCuePayload.STOP, 0);
		}
		boolean wasSlide = state.kind == Kind.SLIDE;
		state.kind = null;
		if (!wasSlide) {
			return;
		}
		if (SlidePose.canRelease(player)) {
			SlidePose.release(player);
		} else {
			state.prone = true;
			SlidePose.enterLowPose(player);
		}
	}

	static void clear(UUID id) {
		State state = STATES.remove(id);
		if (state != null) {
			SlidePose.release(state.player);
		}
	}

	static void clearAll() {
		for (State state : STATES.values()) {
			SlidePose.release(state.player);
		}
		STATES.clear();
	}
}
