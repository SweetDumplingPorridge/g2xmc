package dev.g2xmc.combat;

import dev.g2xmc.G2xmc;
import dev.g2xmc.net.AimPayload;
import dev.g2xmc.player.Profiles;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A transient, server-only attachment. No persisted aim and no reference from the armory. */
public final class WeaponAimState {
	private static final AttachmentType<WeaponAimState> KEY = AttachmentRegistry.<WeaponAimState>builder()
			.buildAndRegister(G2xmc.id("handheld_aim"));

	private final Level level;
	private final String character;
	private UUID gun;
	private String model;
	private int slot, ergonomics, shoulder;
	private long tick = Long.MIN_VALUE, lastEnd = Long.MIN_VALUE;
	private HandheldAim.Axes axes;
	private boolean nextLeft;
	private UUID revolvers;
	private AimPayload snapshot;
	private int sequence;

	public static void init() {} // Register before play starts.

	private WeaponAimState(ServerPlayer player) {
		level = player.level();
		character = Profiles.get(player).active;
	}

	public static void clear(ServerPlayer player) {
		player.removeAttached(KEY);
	}

	private static WeaponAimState current(ServerPlayer player) {
		var state = player.getAttached(KEY);
		if (state == null || state.level != player.level() || !state.character.equals(Profiles.get(player).active)) {
			state = new WeaponAimState(player);
			player.setAttached(KEY, state);
		}
		return state;
	}

	static void shoulder(ServerPlayer player, int slot, int side) {
		if (side < -127 || side > 127 || slot < 0 || slot > WeaponLoadout.SIDEARM
				|| !CombatState.isActive(player.getUUID()) || WeaponSwap.activeSlot(player) != slot) return;
		current(player).shoulder = side;
	}

	/** Vanilla also runs network tasks between tickServer() calls. Those requests belong to
	 * the next interval, whose budget they share with its upcoming END_SERVER_TICK. */
	public static void endTick(ServerPlayer player) {
		tick(player);
		var state = player.getAttached(KEY);
		if (state != null) state.lastEnd = player.level().getServer().getTickCount();
	}

	public static void tick(ServerPlayer player) {
		int slot = WeaponSwap.activeSlot(player);
		if (slot < 0 || slot > WeaponLoadout.SIDEARM) return;
		var gun = WeaponSlots.loadout(player).get(slot);
		if (gun != null && !gun.isEmpty()) advanceOnce(player, gun, slot, current(player).shoulder);
	}

	static HandheldAim.Muzzle advanceOnce(ServerPlayer player, GunState held, int slot, int side) {
		var s = current(player);
		boolean low = player.hasAttached(Downed.WINDOW);
		s.shoulder = Math.clamp(side, -127, 127);
		int e = HandheldAim.ergonomics(held.model(), held.attachments(), ShootingPassives.ignoresSuppressorPenalties(player));
		boolean changed = !held.id().equals(s.gun) || slot != s.slot || e != s.ergonomics;
		s.gun = held.id();
		s.slot = slot;
		s.model = held.model();
		s.ergonomics = e;
		if (s.dual() && !s.gun.equals(s.revolvers)) {
			s.revolvers = s.gun;
			s.nextLeft = true;
		}
		long now = s.level.getServer().getTickCount();
		if (now == s.lastEnd) now++;
		if (s.tick != now) {
			s.tick = now;
			s.axes = HandheldAim.advance(s.axes, player.getEyePosition(), player.getYRot(), low, s.model,
					Hitscan.aimPoint(player, s.shoulder), e);
		}
		if (changed || s.snapshot == null || s.axes.right().distanceToSqr(s.snapshot.axes().right()) > 1e-9
				|| s.dual() && s.axes.left().distanceToSqr(s.snapshot.axes().left()) > 1e-9) s.sync(player, null);
		return s.axes.muzzle(player.getEyePosition(), player.getYRot(), low, s.model, s.dual() && s.nextLeft);
	}

	private boolean dual() { return "revolve".equals(model); }

	static void fired(ServerPlayer player, Vec3 point) {
		var s = player.getAttached(KEY);
		if (s == null || s.axes == null) return;
		if (s.dual()) s.nextLeft = !s.nextLeft;
		s.sync(player, point);
	}

	private void sync(ServerPlayer player, Vec3 shot) {
		snapshot = new AimPayload(player.getId(), tick, ++sequence, slot, gun, model, ergonomics, axes, dual() && nextLeft, shot);
		snapshot.broadcast(player);
	}

	public static void track(ServerPlayer target, ServerPlayer viewer) {
		var s = target.getAttached(KEY);
		if (s != null && s.snapshot != null && s.slot == WeaponSwap.activeSlot(target)) {
			new AimPayload(target.getId(), s.tick, s.sequence, s.slot, s.gun, s.model, s.ergonomics, s.axes,
					s.dual() && s.nextLeft, null).send(viewer);
		}
	}
}
