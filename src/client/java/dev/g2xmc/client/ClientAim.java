package dev.g2xmc.client;

import dev.g2xmc.combat.Downed;
import dev.g2xmc.combat.HandheldAim;
import dev.g2xmc.combat.Hitscan;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.net.AimPayload;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Owner prediction runs after vanilla movement. Renderers only interpolate two completed poses. */
public final class ClientAim {
	private static final Map<Integer, ClientAim> ACTORS = new HashMap<>();
	private HandheldAim.Axes previous, current;
	private AimPayload confirmed, trigger;
	private int changed = -1, predicted = -1;
	private String character = "";
	private HandheldAim.Axes correction;
	private Frame cached;
	private String cachedModel;
	private float partial;
	private int cachedTick;

	private ClientAim() {}

	public record Frame(HandheldAim.Muzzle right, HandheldAim.Muzzle left, boolean nextLeft, Hitscan.Preview hit) {
		public HandheldAim.Muzzle next() { return nextLeft ? left : right; }
	}

	public static HandheldAim.ScreenPoint project(Camera camera, Vec3 point, float width, float height) {
		Vec3 d = point.subtract(camera.position());
		return HandheldAim.project(-d.dot(new Vec3(camera.leftVector())), -d.dot(new Vec3(camera.upVector())),
				d.dot(new Vec3(camera.forwardVector())), width, height, camera.getFov());
	}

	static void forget(int id) { ACTORS.remove(id); }
	static void clear() { ACTORS.clear(); }

	static void accept(Minecraft client, AimPayload p) {
		if (client.level == null || !(client.level.getEntity(p.actor()) instanceof Player player)) return;
		boolean local = player == client.player;
		var s = ACTORS.computeIfAbsent(p.actor(), id -> new ClientAim());
		var last = s.confirmed;
		if (!p.newerThan(last)) return;
		s.confirmed = p;
		if (p.shot()) {
			s.trigger = p;
			if (local && Boolean.getBoolean("g2xmc.testField")) FieldClientTest.shot(p);
		}
		s.cached = null;
		if (!local || s.current == null || last == null) {
			s.set(p.axes(), player.tickCount);
			s.correction = null;
		} else {
			// A late echo of our previous pose must not pull a turning gun back each frame.
			s.correction = p.axes();
		}
	}

	static AimPayload consumeShot(int id) {
		var s = ACTORS.get(id);
		if (s == null) return null;
		var shot = s.trigger;
		s.trigger = null;
		return shot;
	}

	private void set(HandheldAim.Axes next, int tick) {
		previous = current == null ? next : current;
		current = next;
		changed = tick;
		cached = null;
	}

	static void predict(Player player, int slot, int side) {
		var visual = ClientCombat.weaponVisual(slot);
		if (visual == null || !GameplayData.weapons().containsKey(visual.getPath())) return;
		String model = visual.getPath();
		var s = ACTORS.computeIfAbsent(player.getId(), id -> new ClientAim());
		if (!s.character.isEmpty() && !s.character.equals(ClientProfile.active())) {
			s.current = s.previous = s.correction = null;
			s.confirmed = null;
			s.trigger = null;
		}
		s.character = ClientProfile.active();
		if (s.predicted == player.tickCount) return;
		s.predicted = player.tickCount;
		boolean synced = s.confirmed != null && s.confirmed.slot() == slot && s.confirmed.model().equals(model);
		int e = synced ? s.confirmed.ergonomics() : GameplayData.weapon(model).mc().ergonomics();
		Vec3 goal = Hitscan.aimPoint(player, side);
		boolean low = player.hasAttached(Downed.WINDOW);
		Vec3 eye = player.getEyePosition();
		float yaw = player.getYRot();
		s.set(HandheldAim.advance(s.current, eye, yaw, low, model, goal, e,
				synced ? s.correction : null), player.tickCount);
		s.correction = null;
	}

	static Frame frame(int id, String weapon, float t) {
		var s = ACTORS.get(id);
		var client = Minecraft.getInstance();
		if (s == null || s.current == null || client.level == null
				|| !(client.level.getEntity(id) instanceof Player p)) return null;
		String model = "light_pistol_open".equals(weapon) ? "light_pistol" : weapon;
		if (!GameplayData.weapons().containsKey(model)) return null;
		if (s.cached != null && s.partial == t && s.cachedTick == p.tickCount && model.equals(s.cachedModel)) return s.cached;
		s.cachedModel = model;
		s.partial = t;
		s.cachedTick = p.tickCount;
		var axes = s.current;
		if (p.tickCount == s.changed) {
			axes = new HandheldAim.Axes(s.previous.right().lerp(axes.right(), t).normalize(),
					s.previous.left().lerp(axes.left(), t).normalize());
		}
		var eye = p.getEyePosition(t);
		boolean low = p.hasAttached(Downed.WINDOW);
		boolean dual = "revolve".equals(model);
		boolean left = dual && (s.confirmed == null || !model.equals(s.confirmed.model()) || s.confirmed.nextLeft());
		var r = axes.muzzle(eye, p.getYRot(t), low, model, false);
		var l = dual ? axes.muzzle(eye, p.getYRot(t), low, model, true) : r;
		var hit = p == client.player ? Hitscan.preview(p, left ? l : r) : null;
		return s.cached = new Frame(r, l, left, hit);
	}
}
