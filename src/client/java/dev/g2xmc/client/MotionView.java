package dev.g2xmc.client;

import dev.g2xmc.net.MotionCuePayload;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Snapshot combat cues on the client timeline, independently of render FPS. */
public final class MotionView {
	private static final Map<Integer, MotionView> VIEWS = new HashMap<>();
	private String weapon = "";
	private Pulse fire, reload, roll, slide, intro;
	private boolean casting, spinning;
	private long spinStart;
	private float dashYaw;

	private record Pulse(long start, int ticks) {
		float progress(double now) {
			return (float) Math.clamp((now - start) / ticks, 0, 1);
		}
	}

	public record Frame(String weapon, float kick, float reload, float roll, float slide,
			boolean spinning, float spin, float dashYaw, float intro) {}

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
		if (!view.weapon.equals(cue.weapon())) view.fire = view.reload = null;
		view.weapon = cue.weapon();
		long now = level.getGameTime();
		Pulse action = new Pulse(now, Math.max(1, cue.ticks()));
		switch (cue.action()) {
			case MotionCuePayload.FIRE, MotionCuePayload.HIGH_SPEED_PHOTO -> {
				view.reload = null;
				view.fire = new Pulse(now, 5);
				boolean ultimate = MotionCuePayload.HIGH_SPEED_PHOTO.equals(cue.action());
				if ((ultimate || "camera".equals(view.weapon)) && level.getEntity(cue.entityId()) instanceof Player player) {
					CameraFlash.fire(player, ultimate);
				}
			}
			case MotionCuePayload.CAST, MotionCuePayload.WIND, MotionCuePayload.TEN_INTRO, MotionCuePayload.CAST_END -> {
				view.casting = !cue.action().equals(MotionCuePayload.CAST_END);
				view.spinning = cue.action().equals(MotionCuePayload.WIND);
				view.spinStart = now;
				view.dashYaw = cue.yaw();
				view.intro = cue.action().equals(MotionCuePayload.TEN_INTRO) ? action : null;
			}
			case MotionCuePayload.STOP -> view.roll = view.slide = null;
			case MotionCuePayload.RELOAD -> view.reload = action;
			case MotionCuePayload.ROLL -> { view.roll = action; view.slide = null; }
			case MotionCuePayload.SLIDE -> { view.slide = action; view.roll = null; }
		}
	}

	private static float progress(Pulse pulse, double time) {
		return pulse == null ? 1 : pulse.progress(time);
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
		}
		if (view == null) return null;
		double time = client.level.getGameTime() + (double) partial;
		float kick = 1 - progress(view.fire, time);
		float reload = (float) Math.sin(Math.PI * progress(view.reload, time));
		float slide = progress(view.slide, time);
		return new Frame(view.weapon, kick * kick, reload, progress(view.roll, time),
				Math.min(1, Math.min(slide, 1 - slide) * 6), view.spinning,
				view.spinning ? (float) ((time - view.spinStart) * 120) : 0,
				view.dashYaw, progress(view.intro, time));
	}

	public static void forget(int id) { VIEWS.remove(id); }
	public static void clear() { VIEWS.clear(); }
}
