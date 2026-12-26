package dev.g2xmc.client;

import dev.g2xmc.net.MotionCuePayload;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import net.minecraft.world.phys.Vec3;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Snapshot combat cues on the client timeline, independently of render FPS. */
public final class MotionView {
	private static final Map<Integer, MotionView> VIEWS = new HashMap<>();
	private String weapon = "";
	record Vine(Vec3 center, long start, int ticks) {}
	private final List<Vine> garden = new ArrayList<>(3);

	static List<Vine> vines(int id, long now) {
		var view = VIEWS.get(id);
		if (view == null || view.garden.isEmpty()) return List.of();
		view.garden.removeIf(v -> now < v.start || now >= v.start + v.ticks);
		return view.garden;
	}
	private Pulse fire, reload, roll, slide, intro, melee, sight;
	private String strike = "";
	private boolean emptyReload, leftShot, aimed;
	private float sightFrom;
	private boolean casting, spinning;
	private long spinStart;
	private String scene = "";
	private int sceneTicks;
	private float dashYaw;

	private record Pulse(long start, int ticks) {
		float progress(double now) {
			return (float) Math.clamp((now - start) / ticks, 0, 1);
		}
	}

	public record Frame(String weapon, float kick, float reload, float roll, float slide,
			boolean spinning, float spin, float dashYaw, float intro, float aim, float rack,
			float reloadProgress, String strike, float swing, boolean leftShot, String scene, float age, int sceneTicks) {
		public boolean photo() { return MotionCuePayload.PHOTO_POSE.equals(scene); }
		public boolean finishing() { return MotionCuePayload.TEN_FINISH.equals(scene); }
		public boolean boosted() { return MotionCuePayload.TEN_BOOST.equals(scene); }
		public boolean sweep() { return MotionCuePayload.TEN_SWEEP.equals(scene); }
		public boolean suit() { return MotionCuePayload.EXO.equals(scene); }
		public boolean laser() { return anchored(scene); }
		public float turn() { return age * 42; }
		public float power() {
			float phase = Math.clamp(age / Math.max(1, sceneTicks), 0f, 1f);
			return switch (scene) {
				case MotionCuePayload.CHARGE -> phase;
				case MotionCuePayload.RECOVER -> 1 - phase;
				default -> 1;
			};
		}
		public float rightKick() { return leftShot && weapon.equals("revolve") ? 0 : kick; }
		public float leftKick() { return leftShot ? kick : 0; }
		public boolean paired() { return suit() || sweep() || finishing() || weapon.equals("revolve") || strike.equals(MotionCuePayload.GUN_KATA); }
		public String heldModel() {
			if (suit()) return "exosuit";
			if (sweep() || finishing()) return "revolve";
			if (laser() || photo()) return "";
			return switch (strike) {
				case MotionCuePayload.SWORD, MotionCuePayload.TRIDENT, MotionCuePayload.MELEE -> strike;
				case MotionCuePayload.GUN_KATA -> "revolve";
				default -> weapon;
			};
		}
	}

	private static boolean anchored(String scene) {
		return MotionCuePayload.CHARGE.equals(scene) || MotionCuePayload.BEAM.equals(scene)
				|| MotionCuePayload.RECOVER.equals(scene);
	}

	public static boolean rooted() {
		var player = Minecraft.getInstance().player;
		var view = player == null ? null : VIEWS.get(player.getId());
		return view != null && ClientCombat.isActive() && anchored(view.scene);
	}

	public static boolean skillCamera() {
		var player = Minecraft.getInstance().player;
		if (player == null || !ClientCombat.isActive() || !player.isAlive() || player.isSpectator()) return false;
		var view = VIEWS.get(player.getId());
		return view != null && view.casting;
	}

	public static void accept(MotionCuePayload cue) {
		var level = Minecraft.getInstance().level;
		if (!cue.active() || level == null) {
			VIEWS.remove(cue.entityId());
			return;
		}
		MotionView view = VIEWS.computeIfAbsent(cue.entityId(), id -> new MotionView());
		if (!view.weapon.equals(cue.weapon())) {
			view.fire = view.reload = null;
			view.leftShot = false;
		}
		view.weapon = cue.weapon();
		long now = level.getGameTime();
		Pulse action = new Pulse(now, Math.max(1, cue.ticks()));
		switch (cue.action()) {
			case MotionCuePayload.FIRE, MotionCuePayload.HIGH_SPEED_PHOTO -> {
				view.reload = null;
				view.fire = new Pulse(now, 6);
				view.leftShot = "revolve".equals(view.weapon) && !view.leftShot;
				boolean ultimate = MotionCuePayload.HIGH_SPEED_PHOTO.equals(cue.action());
				if (!MotionCuePayload.EXO.equals(view.scene) && (ultimate || "camera".equals(view.weapon)) && level.getEntity(cue.entityId()) instanceof Player player) {
					CameraFlash.fire(player, ultimate);
				}
			}
			case MotionCuePayload.VINES -> {
				if (view.garden.size() == 3) view.garden.removeFirst();
				view.garden.add(new Vine(cue.center(), now, cue.ticks()));
			}
			case MotionCuePayload.WITHER -> view.garden.clear();
			case MotionCuePayload.CAST, MotionCuePayload.PHOTO_POSE, MotionCuePayload.WIND, MotionCuePayload.TEN_INTRO, MotionCuePayload.CAST_END,
					MotionCuePayload.TEN_SWEEP, MotionCuePayload.TEN_FINISH, MotionCuePayload.TEN_BOOST,
					MotionCuePayload.CHARGE, MotionCuePayload.BEAM,
					MotionCuePayload.RECOVER, MotionCuePayload.EXO -> {
				view.scene = cue.action();
				view.sceneTicks = cue.ticks();
				view.casting = !cue.action().equals(MotionCuePayload.CAST_END)
						&& !cue.action().equals(MotionCuePayload.TEN_BOOST);
				view.spinning = cue.action().equals(MotionCuePayload.WIND);
				view.spinStart = now;
				view.dashYaw = cue.yaw();
				view.intro = cue.action().equals(MotionCuePayload.TEN_INTRO) ? action : null;
			}
			case MotionCuePayload.STOP -> view.roll = view.slide = null;
			case MotionCuePayload.AIM_IN, MotionCuePayload.AIM_OUT -> {
				view.sightFrom = view.aimAt(now);
				view.aimed = MotionCuePayload.AIM_IN.equals(cue.action());
				view.sight = action;
			}
			case MotionCuePayload.RELOAD, MotionCuePayload.EMPTY_RELOAD -> {
				view.emptyReload = MotionCuePayload.EMPTY_RELOAD.equals(cue.action());
				view.reload = action;
			}
			case MotionCuePayload.SWORD, MotionCuePayload.TRIDENT, MotionCuePayload.MELEE, MotionCuePayload.GUN_KATA -> {
				view.melee = action;
				view.strike = cue.action();
			}
			case MotionCuePayload.ROLL -> { view.roll = action; view.slide = null; }
			case MotionCuePayload.SLIDE -> { view.slide = action; view.roll = null; }
		}
	}

	private static float progress(Pulse pulse, double time) {
		return pulse == null ? 1 : pulse.progress(time);
	}

	private float aimAt(double time) {
		float p = progress(sight, time);
		return sightFrom + ((aimed ? 1 : 0) - sightFrom) * p * p * (3 - 2 * p);
	}

	public static Frame frame(int id, float partial) {
		var client = Minecraft.getInstance();
		if (client.level == null) return null;
		var view = VIEWS.get(id);
		if (client.player != null && client.player.getId() == id) {
			if (!ClientCombat.isActive()) return null;
			if (view == null) view = VIEWS.computeIfAbsent(id, key -> new MotionView());
			var weapon = ClientCombat.weaponVisual(ClientCombat.activeSlot());
			view.weapon = weapon == null ? "" : weapon.getPath();
			if ("light_pistol".equals(view.weapon) && ClientCombat.magazines(ClientCombat.activeSlot()) == 0) {
				view.weapon = "light_pistol_open";
			}
		}
		if (view == null) return null;
		double time = client.level.getGameTime() + (double) partial;
		float kick = 1 - progress(view.fire, time);
		float r = progress(view.reload, time);
		float reload = (float) Math.sin(Math.PI * Math.min(1, r / (view.emptyReload ? .83f : 1f)));
		float rack = view.emptyReload ? (float) Math.sin(Math.PI * Math.clamp((r - .76f) / .24f, 0f, 1f)) : 0;
		float swing = progress(view.melee, time);
		float slide = progress(view.slide, time);
		return new Frame(view.weapon, kick * kick, reload, progress(view.roll, time),
				Math.min(1, Math.min(slide, 1 - slide) * 6), view.spinning,
				view.spinning ? (float) ((time - view.spinStart) * 120) : 0,
				view.dashYaw, progress(view.intro, time), view.aimAt(time) * (1 - reload),
				rack, r, swing < 1 ? view.strike : "", swing, view.leftShot,
				view.scene, (float) (time - view.spinStart), view.sceneTicks);
	}

	public static void forget(int id) { VIEWS.remove(id); }
	public static void clear() { VIEWS.clear(); }
}
