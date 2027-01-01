package dev.g2xmc.net;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.combat.WeaponSwap;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Server to client combat motion cue and held-weapon state.
 *
 * <p>The client plays each action timeline separately; this class only decides
 * when the cue or the state snapshot reaches the owner and the players tracking
 * them.
 */
public record MotionCuePayload(int entityId, String weapon, String action, int ticks, boolean active, float yaw, Vec3 center, int impact, boolean linked)
		implements CustomPacketPayload {
	public static final String NONE = "";
	public static final String FIRE = "fire";
	public static final String HIGH_SPEED_PHOTO = "high_speed_photo";
	public static final String RELOAD = "reload";
	public static final String EMPTY_RELOAD = "empty_reload";
	public static final String DRAW = "draw";
	public static final String CLEAVE = "cleave";
	public static final String MELEE = "melee";
	public static final String ELBOW = "elbow";
	public static final String JAB = "jab";
	public static final String PLANT = "plant";
	public static final String RES_ESCAPE = "res_escape";
	public static final String RES_ROCKET = "res_rocket";
	public static final String SWORD = "sword";
	public static final String TRIDENT = "trident";
	public static final String GUN_KATA = "gun_kata";
	public static final String AIM_IN = "aim_in";
	public static final String AIM_OUT = "aim_out";
	public static final String ROLL = "roll";
	public static final String SLIDE = "slide";
	public static final String VAULT = "vault";
	public static final String STOP = "stop";
	public static final String CAST = "cast";
	public static final String WIND = "wind";
	public static final String TEN_INTRO = "ten_intro";
	public static final String TEN_SWEEP = "ten_sweep";
	public static final String TEN_FINISH = "ten_finish";
	public static final String TEN_BOOST = "ten_boost";
	public static final String PHOTO_POSE = "photo_pose";
	public static final String VINES = "vines";
	public static final String WITHER = "wither";
	public static final String CHARGE = "charge";
	public static final String BEAM = "beam";
	public static final String RECOVER = "recover";
	public static final String GUARD = "guard";
	public static final String EXO = "exo";
	public static final String CAST_END = "cast_end";

	private static final int MAX_WEAPON_CHARS = 64;
	private static final int MAX_ACTION_CHARS = 16;
	private static final int MAX_TICKS = 1200;
	private static final Set<String> ACTIONS = Set.of(NONE, DRAW, CLEAVE, FIRE, HIGH_SPEED_PHOTO, RELOAD, EMPTY_RELOAD, MELEE, ELBOW, JAB, PLANT, RES_ESCAPE, RES_ROCKET, SWORD, TRIDENT, GUN_KATA, AIM_IN, AIM_OUT, ROLL, SLIDE, VAULT, STOP, CAST, WIND,
			TEN_INTRO, TEN_SWEEP, TEN_FINISH, TEN_BOOST, PHOTO_POSE, VINES, WITHER, CHARGE, BEAM, RECOVER, EXO, GUARD, CAST_END);

	public static final CustomPacketPayload.Type<MotionCuePayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("motion_cue_v6"));

	private record State(String weapon, boolean active, boolean aiming) {
		MotionCuePayload pose(int id) {
			int ticks = dev.g2xmc.config.ServerConfig.current().combat().aim().raiseTicks();
			return new MotionCuePayload(id, weapon, aiming ? AIM_IN : AIM_OUT, ticks, active);
		}
	}

	private static final Map<UUID, State> LAST_STATE = new HashMap<>();

	private static final Map<UUID, MotionCuePayload> LAST_SKILL = new HashMap<>();

	public MotionCuePayload(int entityId, String weapon, String action, int ticks, boolean active) {
		this(entityId, weapon, action, ticks, active, 0);
	}

	public MotionCuePayload(int entityId, String weapon, String action, int ticks, boolean active, float yaw) {
		this(entityId, weapon, action, ticks, active, yaw, null, 0, false);
	}

	private static int limit(String action) {
		return TEN_BOOST.equals(action) ? 72000 : MAX_TICKS;
	}

	public MotionCuePayload {
		if (VINES.equals(action) != (center != null) || center != null && !Double.isFinite(center.lengthSqr())) {
			throw new IllegalArgumentException("Invalid thicket position");
		}
		if (!Float.isFinite(yaw)) throw new IllegalArgumentException("Skill direction must be finite");
		weapon = weapon == null ? NONE : weapon;
		action = action == null ? NONE : action;
		if (weapon.length() > MAX_WEAPON_CHARS || !ACTIONS.contains(action)) {
			throw new IllegalArgumentException("Invalid motion cue: " + action);
		}
		if (impact < 0 || impact > ticks || ticks < 0 || ticks > limit(action)) {
			throw new IllegalArgumentException("Invalid motion cue ticks: " + ticks);
		}
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, MotionCuePayload> CODEC =
			CustomPacketPayload.codec(
					(payload, buffer) -> {
						buffer.writeVarInt(payload.entityId());
						buffer.writeUtf(payload.weapon(), MAX_WEAPON_CHARS);
						buffer.writeUtf(payload.action(), MAX_ACTION_CHARS);
						buffer.writeVarInt(payload.ticks());
						buffer.writeBoolean(payload.active());
						buffer.writeFloat(payload.yaw());
						buffer.writeVarInt(payload.impact());
						buffer.writeBoolean(payload.linked());
						if (VINES.equals(payload.action())) Vec3.STREAM_CODEC.encode(buffer, payload.center());
					},
					buffer -> {
						int entityId = buffer.readVarInt();
						String weapon = buffer.readUtf(MAX_WEAPON_CHARS);
						String action = buffer.readUtf(MAX_ACTION_CHARS);
						int ticks = buffer.readVarInt();
						boolean active = buffer.readBoolean();
						if (!ACTIONS.contains(action)) {
							throw new DecoderException("g2xmc: unknown motion cue action " + action);
						}
						if (ticks < 0 || ticks > limit(action)) {
							throw new DecoderException("g2xmc: invalid motion cue ticks " + ticks);
						}
						float yaw = buffer.readFloat();
						int impact = buffer.readVarInt();
						boolean linked = buffer.readBoolean();
						return new MotionCuePayload(entityId, weapon, action, ticks, active, yaw,
								VINES.equals(action) ? Vec3.STREAM_CODEC.decode(buffer) : null, impact, linked);
					});

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
		EntityTrackingEvents.START_TRACKING.register(MotionCuePayload::startTracking);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.player));
	}

	/** Sends one action cue to the player and every player currently tracking them. */
	public static void send(ServerPlayer player, String action, int ticks) {
		if (player == null) {
			return;
		}
		if (action.equals(FIRE) || action.equals(RELOAD) || action.equals(EMPTY_RELOAD) || action.equals(VAULT))
			dev.g2xmc.combat.QuickMelee.interrupt(player);
		broadcast(player, of(player, action, ticks));
	}

	/**
	 * Broadcasts the held weapon and combat flag only when either changed. A
	 * player who starts tracking receives the current state through
	 * {@link #init()} instead.
	 */
	public static void sync(ServerPlayer player) {
		if (player == null) {
			return;
		}
		State next = currentState(player);
		State previous = LAST_STATE.put(player.getUUID(), next);
		if (next.equals(previous)) {
			return;
		}
		broadcast(player, next.pose(player.getId()));
	}

	public static void thicket(ServerPlayer player, Vec3 center, int ticks) {
		var state = currentState(player);
		broadcast(player, new MotionCuePayload(player.getId(), state.weapon(), VINES, ticks, state.active(), 0, center, 0, false));
	}

	public static void melee(ServerPlayer player, String action, int ticks, int impact, boolean linked) {
		State state = currentState(player);
		broadcast(player, new MotionCuePayload(player.getId(), state.weapon(), action, ticks,
				state.active(), 0, null, impact, linked));
	}

	public static MotionCuePayload of(ServerPlayer player, String action, int ticks) {
		State state = currentState(player);
		return new MotionCuePayload(player.getId(), state.weapon(), action, ticks, state.active());
	}

	/** Send a transition only once. Reload/roll/fire are independent of skill presentation. */
	public static void skill(ServerPlayer player, String action, int ticks, float yaw) {
		UUID id = player.getUUID();
		if (action.equals(CAST_END)) {
			if (LAST_SKILL.remove(id) == null) return;
		} else {
			var before = LAST_SKILL.get(id);
			if (before != null && action.equals(before.action)) return;
			if (before == null) dev.g2xmc.combat.QuickMelee.interrupt(player);
		}
		State state = currentState(player);
		var cue = new MotionCuePayload(player.getId(), state.weapon(), action, ticks, state.active(), yaw);
		if (!action.equals(CAST_END)) LAST_SKILL.put(id, cue);
		broadcast(player, cue);
	}

	private static void startTracking(Entity entity, ServerPlayer viewer) {
		if (!(entity instanceof ServerPlayer target) || viewer == null
				|| viewer.getUUID().equals(target.getUUID()) || viewer.level() != target.level()) {
			return;
		}
		sendTo(viewer, snapshot(target));
		dev.g2xmc.combat.WeaponAimState.track(target, viewer);
		var skill = LAST_SKILL.get(target.getUUID());
		if (skill != null) sendTo(viewer, skill);
	}

	private static void broadcast(ServerPlayer player, MotionCuePayload payload) {
		sendTo(player, payload);
		if (player.connection == null) return;
		for (ServerPlayer viewer : PlayerLookup.tracking(player)) {
			if (viewer != player) sendTo(viewer, payload);
		}
	}

	private static MotionCuePayload snapshot(ServerPlayer player) {
		State state = LAST_STATE.get(player.getUUID());
		if (state == null) {
			state = currentState(player);
		}
		return state.pose(player.getId());
	}

	private static State currentState(ServerPlayer player) {
		String weapon = NONE;
		int slot = WeaponSwap.activeSlot(player);
		if (slot >= 0 && slot < WeaponLoadout.GUN_SLOTS) {
			GunState gun = WeaponSlots.loadout(player).get(slot);
			if (!gun.isEmpty() && gun.model() != null) {
				weapon = gun.model();
				if (weapon.equals("light_pistol") && gun.magazine() == 0) weapon = "light_pistol_open";
			}
		}
		return new State(weapon, CombatState.isActive(player.getUUID()),
				dev.g2xmc.combat.AimState.isAiming(player, slot));
	}

	private static void forget(ServerPlayer player) {
		if (player == null) {
			return;
		}
		UUID id = player.getUUID();
		LAST_STATE.remove(id);
		LAST_SKILL.remove(id);
	}

	private static void sendTo(ServerPlayer target, MotionCuePayload payload) {
		if (target != null && target.connection != null && ServerPlayNetworking.canSend(target, TYPE)) {
			ServerPlayNetworking.send(target, payload);
		}
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
